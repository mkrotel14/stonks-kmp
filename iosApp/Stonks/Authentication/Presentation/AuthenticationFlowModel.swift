import Foundation
import Observation
import StonksShared

@available(iOS 17.0, *)
@MainActor
@Observable
final class AuthenticationFlowModel {
    private(set) var deployment: Deployment?
    var address = ""
    var fields = Fields()

    var state: AuthenticationPresentationState { reducer.state }
    var emailEnabled: Bool { deployment?.capabilities.emailVerification == true }
    var inviteRequired: Bool { deployment?.capabilities.inviteOnly == true }
    var captchaRequired: Bool { deployment?.capabilities.captcha.enabled == true }

    private var reducer = AuthenticationPresentationReducer()
    @ObservationIgnored private var didStart = false
    @ObservationIgnored private var didHandoff = false
    @ObservationIgnored private var operationID: UInt64 = 0
    @ObservationIgnored private var service: AuthenticationServicing?
    @ObservationIgnored private lazy var deployments = AuthenticationDeploymentService()
    @ObservationIgnored private lazy var authenticationRepository = AuthenticationRepositoryFactory.shared.create(
        sessionStore: AppleSecureSessionStoreFactory.shared.create(),
        clientName: AuthenticationDeploymentService.clientName
    )

    struct Fields {
        var email = ""
        var password = ""
        var invite = ""
        var code = ""
        var username = ""
        var removeSessions = true
        var mfaMethod: AuthenticationMFAMethod?
    }

    func start() {
        guard !didStart else { return }
        didStart = true
        run({ [deployments] in await deployments.loadSaved() }, failureRoute: .serverSelection) { model, _, deployment in
            if let deployment {
                model.select(deployment)
            } else {
                model.reduce(.navigate(.serverSelection))
            }
        }
    }

    func connect(to address: String) {
        guard state.route == .serverSelection, !state.isBusy else { return }
        run({ [deployments] () async -> AuthenticationServiceResult<Deployment> in
            switch await deployments.discover(address: address) {
            case let .failure(error): return .failure(error)
            case let .success(deployment):
                switch await deployments.save(deployment) {
                case let .failure(error): return .failure(error)
                case .success: return .success(deployment)
                }
            }
        }) { model, _, deployment in
            model.select(deployment)
        }
    }

    func changeServer() {
        guard !state.isBusy else { return }
        address = deployment?.endpoints.api ?? address
        deployment = nil
        service = nil
        fields = Fields()
        reduce(.navigate(.serverSelection))
    }

    func navigate(to route: AuthenticationRoute) {
        guard !state.isBusy else { return }
        reduce(.navigate(route))
    }

    func restore() {
        perform({ await $0.restoreSession() }, completion: AuthenticationPresentationEvent.restoreCompleted)
    }

    func claimAuthentication() -> (Deployment, AuthenticationUser)? {
        guard !didHandoff, let deployment, case let .authenticated(user) = state.route else { return nil }
        didHandoff = true
        return (deployment, user)
    }

    func login() {
        let (email, password) = (fields.email, fields.password)
        perform({ await $0.login(email: email, password: password) }, completion: AuthenticationPresentationEvent.loginCompleted)
    }

    func signUp() {
        guard !captchaRequired else { return }
        let (email, password, invite) = (fields.email, fields.password, fields.invite)
        let verify = emailEnabled
        perform({ await $0.signUp(email: email, password: password, invite: invite, captcha: nil) }) { id, _ in
            .operationSucceeded(
                id,
                route: verify ? .verifyEmail : .login,
                message: verify ? "Check your email for the next step." : "Account created. You can now sign in."
            )
        }
    }

    func selectMFAMethod(_ method: AuthenticationMFAMethod?) {
        guard method != fields.mfaMethod else { return }
        fields.mfaMethod = method
        fields.code = ""
        reduce(.clearFeedback)
    }

    func completeMFA() {
        guard case let .mfa(challenge) = state.route, let method = fields.mfaMethod,
              challenge.allowedMethods.contains(method) else { return }
        let code = fields.code
        perform({ await $0.completeMFA(ticket: challenge.ticket, method: method, code: code) },
                completion: AuthenticationPresentationEvent.loginCompleted)
    }

    func completeOnboarding() {
        let username = fields.username
        perform({ await $0.completeOnboarding(username: username) }, completion: AuthenticationPresentationEvent.onboardingCompleted)
    }

    func signOutOfOnboarding() {
        perform({ await $0.logout() }) { id, _ in .logoutCompleted(id) }
    }

    func verifyEmail() {
        guard emailEnabled, let code = emailToken else { return }
        perform({ await $0.verifyEmail(code: code) }) { id, _ in
            .operationSucceeded(id, route: .login, message: "Email verified. You can now sign in.")
        }
    }

    func resendVerification() {
        guard emailEnabled, !captchaRequired else { return }
        let email = fields.email
        perform({ await $0.resendVerification(email: email, captcha: nil) }) { id, _ in
            .operationSucceeded(id, route: .verifyEmail, message: "If your account is awaiting verification, check your email for a new code.")
        }
    }

    func requestPasswordReset() {
        guard emailEnabled, !captchaRequired else { return }
        let email = fields.email
        perform({ await $0.requestPasswordReset(email: email, captcha: nil) }) { id, _ in
            .operationSucceeded(id, route: .confirmPasswordReset, message: "If your account is eligible, check your email for a reset token.")
        }
    }

    func confirmPasswordReset() {
        guard emailEnabled, let token = emailToken else { return }
        let (password, removeSessions) = (fields.password, fields.removeSessions)
        perform({ await $0.confirmPasswordReset(token: token, password: password, removeSessions: removeSessions) }) { id, _ in
            .operationSucceeded(id, route: .login, message: "Password changed. Sign in with your new password.")
        }
    }

    var emailToken: String? {
        let input = fields.code.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !input.isEmpty else { return nil }
        guard input.contains("://") else { return input }

        // The backend emails /login/verify/<code> and /login/reset/<token> links.
        // Only extract from this server’s website; never open a pasted link.
        guard let deployment, let server = URLComponents(string: deployment.url),
              let link = URLComponents(string: input), link.scheme?.lowercased() == "https",
              link.host?.lowercased() == server.host?.lowercased(), (link.port ?? 443) == (server.port ?? 443),
              link.user == nil, link.password == nil else { return nil }
        let path = Array(link.path.split(separator: "/").suffix(3))
        let action = state.route == .verifyEmail ? "verify" : "reset"
        guard path.count == 3, path[0] == "login", path[1] == action else { return nil }
        return String(path[2])
    }

    private func select(_ deployment: Deployment) {
        self.deployment = deployment
        service = SharedAuthenticationService(deployment: deployment, repository: authenticationRepository)
        reduce(.navigate(.restoring))
        restore()
    }

    private func perform<Value>(
        _ operation: @escaping @MainActor (AuthenticationServicing) async -> AuthenticationServiceResult<Value>,
        completion: @escaping @MainActor (UInt64, Value) -> AuthenticationPresentationEvent
    ) {
        guard let service else { return }
        run({ await operation(service) }) { model, id, value in model.reduce(completion(id, value)) }
    }

    private func run<Value>(
        _ operation: @escaping @MainActor () async -> AuthenticationServiceResult<Value>,
        failureRoute: AuthenticationRoute? = nil,
        onSuccess: @escaping @MainActor (AuthenticationFlowModel, UInt64, Value) -> Void
    ) {
        guard !state.isBusy else { return }
        operationID += 1
        let id = operationID
        reduce(.operationStarted(id))
        Task { [weak self] in
            let result = await operation()
            guard let self, state.activeOperation == id else { return }
            switch result {
            case let .success(value): onSuccess(self, id, value)
            case let .failure(error): reduce(.operationFailed(id, error, route: failureRoute))
            }
        }
    }

    private func reduce(_ event: AuthenticationPresentationEvent) {
        let previousRoute = state.route
        reducer.reduce(event)
        guard previousRoute != state.route else { return }
        if case .logoutCompleted = event {
            fields = Fields()
        } else if case .authenticated = state.route {
            fields = Fields()
        } else {
            fields = Fields(email: fields.email)
        }
        if case let .mfa(challenge) = state.route {
            fields.mfaMethod = challenge.allowedMethods.first
        }
    }
}
