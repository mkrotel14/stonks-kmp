import Foundation
import StonksShared

@MainActor
protocol AuthenticationServicing: AnyObject {
    func restoreSession() async -> AuthenticationServiceResult<AuthenticationSessionValue?>
    func login(email: String, password: String) async -> AuthenticationServiceResult<AuthenticationLoginValue>
    func signUp(email: String, password: String, invite: String?, captcha: String?) async -> AuthenticationServiceResult<Void>
    func completeMFA(ticket: String, method: AuthenticationMFAMethod, code: String) async -> AuthenticationServiceResult<AuthenticationLoginValue>
    func completeOnboarding(username: String) async -> AuthenticationServiceResult<AuthenticationUser>
    func resendVerification(email: String, captcha: String?) async -> AuthenticationServiceResult<Void>
    func verifyEmail(code: String) async -> AuthenticationServiceResult<Void>
    func requestPasswordReset(email: String, captcha: String?) async -> AuthenticationServiceResult<Void>
    func confirmPasswordReset(token: String, password: String, removeSessions: Bool) async -> AuthenticationServiceResult<Void>
    func logout() async -> AuthenticationServiceResult<Void>
}

@MainActor
final class SharedAuthenticationService: AuthenticationServicing {
    private let deployment: Deployment
    private let restoreSessionUseCase: RestoreSessionUseCase
    private let loginUseCase: LoginUseCase
    private let signUpUseCase: SignUpUseCase
    private let completeMfaUseCase: CompleteMfaUseCase
    private let completeOnboardingUseCase: CompleteOnboardingUseCase
    private let resendVerificationUseCase: ResendVerificationUseCase
    private let verifyEmailUseCase: VerifyEmailUseCase
    private let requestPasswordResetUseCase: RequestPasswordResetUseCase
    private let confirmPasswordResetUseCase: ConfirmPasswordResetUseCase
    private let logoutUseCase: LogoutUseCase

    init(deployment: Deployment, repository: AuthenticationRepository) {
        self.deployment = deployment
        restoreSessionUseCase = RestoreSessionUseCase(repository: repository)
        loginUseCase = LoginUseCase(repository: repository)
        signUpUseCase = SignUpUseCase(repository: repository)
        completeMfaUseCase = CompleteMfaUseCase(repository: repository)
        completeOnboardingUseCase = CompleteOnboardingUseCase(repository: repository)
        resendVerificationUseCase = ResendVerificationUseCase(repository: repository)
        verifyEmailUseCase = VerifyEmailUseCase(repository: repository)
        requestPasswordResetUseCase = RequestPasswordResetUseCase(repository: repository)
        confirmPasswordResetUseCase = ConfirmPasswordResetUseCase(repository: repository)
        logoutUseCase = LogoutUseCase(repository: repository)
    }

    func restoreSession() async -> AuthenticationServiceResult<AuthenticationSessionValue?> {
        await withCheckedContinuation { continuation in
            restoreSessionUseCase.invoke(deployment: deployment) { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { value in
                    guard let value else { return nil }
                    guard let session = value as? AuthenticationSession, let mapped = Self.session(from: session) else {
                        throw AuthenticationPresentationError.unexpected
                    }
                    return mapped
                })
            }
        }
    }

    func login(email: String, password: String) async -> AuthenticationServiceResult<AuthenticationLoginValue> {
        await withCheckedContinuation { continuation in
            loginUseCase.invoke(deployment: deployment, email: email, password: password) { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { value in
                    guard let outcome = value as? LoginOutcome,
                          let mapped = Self.loginValue(from: outcome) else {
                        throw AuthenticationPresentationError.unexpected
                    }
                    return mapped
                })
            }
        }
    }

    func signUp(email: String, password: String, invite: String?, captcha: String?) async -> AuthenticationServiceResult<Void> {
        await unitResult { completion in
            signUpUseCase.invoke(
                deployment: deployment,
                email: email,
                password: password,
                invite: invite,
                captcha: captcha,
                completionHandler: completion
            )
        }
    }

    func completeMFA(ticket: String, method: AuthenticationMFAMethod, code: String) async -> AuthenticationServiceResult<AuthenticationLoginValue> {
        await withCheckedContinuation { continuation in
            completeMfaUseCase.invoke(
                deployment: deployment,
                ticket: ticket,
                method: Self.sharedMethod(from: method),
                code: code
            ) { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { value in
                    guard let outcome = value as? LoginOutcome,
                          let mapped = Self.loginValue(from: outcome) else {
                        throw AuthenticationPresentationError.unexpected
                    }
                    return mapped
                })
            }
        }
    }

    func completeOnboarding(username: String) async -> AuthenticationServiceResult<AuthenticationUser> {
        await withCheckedContinuation { continuation in
            completeOnboardingUseCase.invoke(deployment: deployment, username: username) { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { value in
                    guard let session = value as? AuthenticationSession.Authenticated else {
                        throw AuthenticationPresentationError.unexpected
                    }
                    return Self.user(from: session.user)
                })
            }
        }
    }

    func resendVerification(email: String, captcha: String?) async -> AuthenticationServiceResult<Void> {
        await unitResult { completion in
            resendVerificationUseCase.invoke(
                deployment: deployment,
                email: email,
                captcha: captcha,
                completionHandler: completion
            )
        }
    }

    func verifyEmail(code: String) async -> AuthenticationServiceResult<Void> {
        await unitResult { completion in
            verifyEmailUseCase.invoke(deployment: deployment, code: code, completionHandler: completion)
        }
    }

    func requestPasswordReset(email: String, captcha: String?) async -> AuthenticationServiceResult<Void> {
        await unitResult { completion in
            requestPasswordResetUseCase.invoke(
                deployment: deployment,
                email: email,
                captcha: captcha,
                completionHandler: completion
            )
        }
    }

    func confirmPasswordReset(token: String, password: String, removeSessions: Bool) async -> AuthenticationServiceResult<Void> {
        await unitResult { completion in
            confirmPasswordResetUseCase.invoke(
                deployment: deployment,
                token: token,
                password: password,
                removeSessions: removeSessions,
                completionHandler: completion
            )
        }
    }

    func logout() async -> AuthenticationServiceResult<Void> {
        await unitResult { completion in
            logoutUseCase.invoke(deployment: deployment, completionHandler: completion)
        }
    }

    private func unitResult(
        _ operation: (@escaping (OperationResult?, Error?) -> Void) -> Void
    ) async -> AuthenticationServiceResult<Void> {
        await withCheckedContinuation { continuation in
            operation { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { _ in () })
            }
        }
    }

    private static func session(from session: AuthenticationSession) -> AuthenticationSessionValue? {
        if let authenticated = session as? AuthenticationSession.Authenticated {
            return .authenticated(user(from: authenticated.user))
        }
        if session is AuthenticationSession.Onboarding {
            return .onboarding
        }
        return nil
    }

    private static func loginValue(from outcome: LoginOutcome) -> AuthenticationLoginValue? {
        if let authenticated = outcome as? LoginOutcome.Authenticated {
            return .authenticated(user(from: authenticated.user))
        }
        if outcome is LoginOutcome.Onboarding {
            return .onboarding
        }
        if let required = outcome as? LoginOutcome.MfaRequired {
            let methods = required.challenge.allowedMethods.compactMap(method(from:))
            guard !methods.isEmpty else { return nil }
            return .mfa(AuthenticationMFAChallenge(
                ticket: required.challenge.ticket,
                allowedMethods: methods
            ))
        }
        return nil
    }

    private static func user(from user: AuthenticatedUser) -> AuthenticationUser {
        AuthenticationUser(id: user.id, username: user.username)
    }

    private static func method(from method: MfaMethod) -> AuthenticationMFAMethod? {
        switch method.name {
        case "PASSWORD": return .password
        case "RECOVERY_CODE": return .recoveryCode
        case "TOTP": return .totp
        default: return nil
        }
    }

    private static func sharedMethod(from method: AuthenticationMFAMethod) -> MfaMethod {
        switch method {
        case .password: return .password
        case .recoveryCode: return .recoveryCode
        case .totp: return .totp
        }
    }
}

func mapSharedAuthenticationResult<Value>(
    _ result: OperationResult?,
    bridgeError: Error?,
    transform: (Any?) throws -> Value
) -> AuthenticationServiceResult<Value> {
    if bridgeError != nil {
        return .failure(.unexpected)
    }
    if let failure = result as? OperationResultFailure {
        return .failure(AuthenticationPresentationError(
            message: failure.error.message,
            retryable: failure.error.retryable
        ))
    }
    guard let success = result as? OperationResultSuccess<AnyObject> else {
        return .failure(.unexpected)
    }
    do {
        return .success(try transform(success.value))
    } catch let error as AuthenticationPresentationError {
        return .failure(error)
    } catch {
        return .failure(.unexpected)
    }
}
