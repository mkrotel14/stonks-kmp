import Foundation

enum AuthenticationRoute: Equatable {
    case restoring
    case serverSelection
    case welcome
    case login
    case signUp
    case mfa(AuthenticationMFAChallenge)
    case onboarding
    case verifyEmail
    case requestPasswordReset
    case confirmPasswordReset
    case authenticated(AuthenticationUser)
}

struct AuthenticationUser: Equatable, Sendable {
    let id: String
    let username: String
}

enum AuthenticationMFAMethod: String, CaseIterable, Hashable, Sendable {
    case password
    case recoveryCode
    case totp

    var title: String {
        switch self {
        case .password: return "Password"
        case .recoveryCode: return "Recovery code"
        case .totp: return "Authenticator code"
        }
    }

    var prompt: String {
        switch self {
        case .password: return "Enter your account password."
        case .recoveryCode: return "Enter one of your recovery codes."
        case .totp: return "Enter the code from your authenticator app."
        }
    }
}

struct AuthenticationMFAChallenge: Equatable, Sendable {
    let ticket: String
    let allowedMethods: [AuthenticationMFAMethod]
}

enum AuthenticationSessionValue: Equatable, Sendable {
    case authenticated(AuthenticationUser)
    case onboarding
}

enum AuthenticationLoginValue: Equatable, Sendable {
    case authenticated(AuthenticationUser)
    case onboarding
    case mfa(AuthenticationMFAChallenge)
}

struct AuthenticationPresentationError: Error, Equatable, Sendable {
    let message: String
    let retryable: Bool

    static let unexpected = AuthenticationPresentationError(
        message: "Something went wrong. Please try again.",
        retryable: true
    )
}

enum AuthenticationServiceResult<Value> {
    case success(Value)
    case failure(AuthenticationPresentationError)
}

struct AuthenticationPresentationState: Equatable {
    var route: AuthenticationRoute = .restoring
    var isBusy = false
    var error: AuthenticationPresentationError?
    var successMessage: String?
    var activeOperation: UInt64?
}

enum AuthenticationPresentationEvent: Equatable {
    case navigate(AuthenticationRoute)
    case operationStarted(UInt64)
    case restoreCompleted(UInt64, AuthenticationSessionValue?)
    case loginCompleted(UInt64, AuthenticationLoginValue)
    case onboardingCompleted(UInt64, AuthenticationUser)
    case logoutCompleted(UInt64)
    case operationSucceeded(UInt64, route: AuthenticationRoute, message: String?)
    case operationFailed(UInt64, AuthenticationPresentationError, route: AuthenticationRoute? = nil)
    case clearFeedback
    case invalidate
}

struct AuthenticationPresentationReducer {
    private(set) var state = AuthenticationPresentationState()

    mutating func reduce(_ event: AuthenticationPresentationEvent) {
        switch event {
        case let .navigate(route):
            state.route = route
            state.isBusy = false
            state.error = nil
            state.successMessage = nil
            state.activeOperation = nil

        case let .operationStarted(identifier):
            state.activeOperation = identifier
            state.isBusy = true
            state.error = nil
            state.successMessage = nil

        case let .restoreCompleted(identifier, session):
            guard accepts(identifier) else { return }
            finish()
            switch session {
            case let .authenticated(user): state.route = .authenticated(user)
            case .onboarding: state.route = .onboarding
            case nil: state.route = .welcome
            }

        case let .loginCompleted(identifier, outcome):
            guard accepts(identifier) else { return }
            finish()
            switch outcome {
            case let .authenticated(user): state.route = .authenticated(user)
            case .onboarding: state.route = .onboarding
            case let .mfa(challenge): state.route = .mfa(challenge)
            }

        case let .onboardingCompleted(identifier, user):
            guard accepts(identifier) else { return }
            finish()
            state.route = .authenticated(user)

        case let .logoutCompleted(identifier):
            guard accepts(identifier) else { return }
            finish()
            state.route = .login
            state.successMessage = "You have been logged out."

        case let .operationSucceeded(identifier, route, message):
            guard accepts(identifier) else { return }
            finish()
            state.route = route
            state.successMessage = message

        case let .operationFailed(identifier, error, route):
            guard accepts(identifier) else { return }
            finish()
            if let route { state.route = route }
            state.error = error

        case .clearFeedback:
            state.error = nil
            state.successMessage = nil

        case .invalidate:
            state.activeOperation = nil
            state.isBusy = false
        }
    }

    private func accepts(_ identifier: UInt64) -> Bool {
        state.activeOperation == identifier
    }

    private mutating func finish() {
        state.activeOperation = nil
        state.isBusy = false
        state.error = nil
    }
}
