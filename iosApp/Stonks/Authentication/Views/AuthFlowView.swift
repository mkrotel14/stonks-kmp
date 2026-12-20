import StonksShared
import SwiftUI
import UIKit

/// Give this view a new identity after shared logout to begin a fresh authentication flow.
@available(iOS 26.0, *)
@MainActor
struct AuthFlowView: View {
    @State private var model = AuthenticationFlowModel()
    private let onAuthenticated: (Deployment, AuthenticationUser) -> Void

    init(onAuthenticated: @escaping (Deployment, AuthenticationUser) -> Void) {
        self.onAuthenticated = onAuthenticated
    }

    var body: some View {
        AuthScreens(model: model)
            .task { model.start() }
            .onChange(of: model.state.route, initial: true) { _, _ in
                if let (deployment, user) = model.claimAuthentication() {
                    onAuthenticated(deployment, user)
                }
            }
    }
}

@available(iOS 26.0, *)
@MainActor
private struct AuthScreens: View {
    @Bindable var model: AuthenticationFlowModel

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if let deployment = model.deployment, model.state.route != .serverSelection {
                    serverBadge(deployment)
                }
                screen
                    .disabled(model.state.isBusy)
                if let error = model.state.error {
                    Label(error.message, systemImage: "exclamationmark.circle")
                        .foregroundStyle(.red)
                }
                if let message = model.state.successMessage {
                    Label(message, systemImage: "checkmark.circle")
                        .foregroundStyle(.secondary)
                }
                if model.state.isBusy, model.state.route != .restoring {
                    ProgressView(model.state.route == .serverSelection ? "Connecting…" : "Please wait…")
                }
            }
            .frame(maxWidth: 440, alignment: .leading)
            .padding(.horizontal, 24)
            .padding(.vertical, 32)
            .frame(maxWidth: .infinity)
        }
        .defaultScrollAnchor(.center, for: .alignment)
        .scrollDismissesKeyboard(.interactively)
        .background(Color(uiColor: .systemBackground).ignoresSafeArea())
    }

    @ViewBuilder private var screen: some View {
        switch model.state.route {
        case .serverSelection: serverSelection
        case .restoring: restoring
        case .welcome: welcome
        case .login: login
        case .signUp: signUp
        case let .mfa(challenge): mfa(challenge)
        case .onboarding: onboarding
        case .verifyEmail: verifyEmail
        case .requestPasswordReset: requestPasswordReset
        case .confirmPasswordReset: confirmPasswordReset
        case .authenticated: ProgressView("Opening Stonks Chat…")
        }
    }

    private var serverSelection: some View {
        Group {
            heading("Choose a server", detail: "Use the official Stoat server or connect to a community server.", icon: "server.rack")
            primary("Use Official Stoat") { model.connect(to: AuthenticationDeploymentService.officialAddress) }
            Divider()
            Text("Community server").font(.headline)
            TextField("HTTPS server address", text: $model.address, prompt: Text("https://chat.example.com"))
                .textFieldStyle(.roundedBorder)
                .keyboardType(.URL)
                .textContentType(.URL)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.go)
                .onSubmit {
                    if present(model.address) { model.connect(to: model.address) }
                }
            Button {
                model.connect(to: model.address)
            } label: {
                Text("Connect").frame(maxWidth: .infinity)
            }
            .buttonStyle(.glass)
            .controlSize(.large)
            .disabled(!present(model.address))
        }
    }

    private var restoring: some View {
        Group {
            if model.state.error == nil {
                ProgressView(model.deployment == nil ? "Checking for a saved server…" : "Restoring your session…")
            } else {
                let canRetry = model.state.error?.retryable == true
                heading("Couldn’t restore your session", detail: canRetry ? "Try again or sign in with your account details." : "Sign in with your account details to continue.", icon: "person.crop.circle.badge.exclamationmark")
                if canRetry {
                    primary("Try again", action: model.restore)
                }
                secondary("Go to sign in") { model.navigate(to: .login) }
                secondary("Change server", action: model.changeServer)
            }
        }
    }

    private var welcome: some View {
        Group {
            heading("Welcome to Stonks Chat", detail: "Sign in or create an account on this server.", icon: "bubble.left.and.bubble.right")
            primary("Sign in") { model.navigate(to: .login) }
            secondary(model.captchaRequired ? "Account creation options" : "Create an account") { model.navigate(to: .signUp) }
            secondary("Change server", action: model.changeServer)
        }
    }

    private var login: some View {
        let canSubmit = present(model.fields.email) && !model.fields.password.isEmpty
        return Group {
            heading("Sign in", detail: "Use your account for this server.", icon: "person.crop.circle")
            emailField(forCredentials: true)
            passwordField()
                .submitLabel(.go)
                .onSubmit { if canSubmit { model.login() } }
            primary("Sign in", enabled: canSubmit, action: model.login)
            if model.emailEnabled {
                secondary("Forgot password?") { model.navigate(to: .requestPasswordReset) }
                secondary("Verify email") { model.navigate(to: .verifyEmail) }
            }
            secondary("Back to welcome") { model.navigate(to: .welcome) }
        }
    }

    private var signUp: some View {
        Group {
            heading("Create an account", detail: "This account is only for the selected server.", icon: "person.crop.circle.badge.plus")
            if model.captchaRequired {
                captchaNotice("Account creation")
            } else {
                emailField(forCredentials: true)
                passwordField(isNew: true)
                tokenField(model.inviteRequired ? "Invite code" : "Invite code (optional)", text: $model.fields.invite)
                primary("Create account", enabled: present(model.fields.email) && !model.fields.password.isEmpty
                        && (!model.inviteRequired || present(model.fields.invite)), action: model.signUp)
            }
            secondary("Back to welcome") { model.navigate(to: .welcome) }
        }
    }

    private func mfa(_ challenge: AuthenticationMFAChallenge) -> some View {
        let method = model.fields.mfaMethod
        return Group {
            heading("Two-step verification", detail: method?.prompt ?? "Choose a method to continue.", icon: "lock.shield")
            if challenge.allowedMethods.count > 1 {
                Picker("Authentication method", selection: Binding(
                    get: { model.fields.mfaMethod }, set: model.selectMFAMethod
                )) {
                    ForEach(challenge.allowedMethods, id: \.self) { method in
                        Text(method.title).tag(Optional(method))
                    }
                }
            }
            if let method {
                switch method {
                case .password:
                    SecureField("Password", text: $model.fields.code)
                        .textContentType(.password)
                        .textFieldStyle(.roundedBorder)
                case .recoveryCode:
                    tokenField("Recovery code", text: $model.fields.code)
                case .totp:
                    tokenField("Authenticator code", text: $model.fields.code)
                        .textContentType(.oneTimeCode)
                        .keyboardType(.numberPad)
                }
            }
            primary("Continue", enabled: method == .password ? !model.fields.code.isEmpty : present(model.fields.code), action: model.completeMFA)
            secondary("Back to sign in") { model.navigate(to: .login) }
        }
    }

    private var onboarding: some View {
        Group {
            heading("Choose a username", detail: "Finish setting up your account on this server.", icon: "person.text.rectangle")
            tokenField("Username", text: $model.fields.username)
                .textContentType(.username)
            primary("Finish setup", enabled: present(model.fields.username), action: model.completeOnboarding)
            Button("Sign out", role: .destructive, action: model.signOutOfOnboarding)
        }
    }

    private var verifyEmail: some View {
        Group {
            heading("Verify your email", detail: "Enter the code or paste the link from your verification email.", icon: "envelope.badge.shield.half.filled")
            emailTokenField("Verification code or link", linkPath: "/login/verify/")
            primary("Verify email", enabled: model.emailToken != nil, action: model.verifyEmail)
            Divider()
            if model.captchaRequired {
                captchaNotice("Resending a verification email")
            } else {
                emailField()
                secondary("Resend verification email", enabled: present(model.fields.email), action: model.resendVerification)
            }
            secondary("Back to sign in") { model.navigate(to: .login) }
        }
    }

    private var requestPasswordReset: some View {
        Group {
            heading("Reset your password", detail: "Request a reset email for your account on this server.", icon: "key")
            if model.captchaRequired {
                captchaNotice("Requesting a reset email")
            } else {
                emailField()
                primary("Send reset email", enabled: present(model.fields.email), action: model.requestPasswordReset)
            }
            secondary("I already have a reset token") { model.navigate(to: .confirmPasswordReset) }
            secondary("Back to sign in") { model.navigate(to: .login) }
        }
    }

    private var confirmPasswordReset: some View {
        Group {
            heading("Choose a new password", detail: "Enter the token or paste the link from your reset email.", icon: "key")
            emailTokenField("Reset token or link", linkPath: "/login/reset/")
            passwordField(isNew: true)
            Toggle("Sign out other sessions", isOn: $model.fields.removeSessions)
            primary("Change password", enabled: model.emailToken != nil && !model.fields.password.isEmpty, action: model.confirmPasswordReset)
            secondary("Back to sign in") { model.navigate(to: .login) }
        }
    }

    private func serverBadge(_ deployment: Deployment) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Label(deployment.displayName, systemImage: "server.rack")
                .font(.subheadline.weight(.semibold))
            Text(deployment.url)
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
        .accessibilityElement(children: .combine)
    }

    private func heading(_ title: String, detail: String, icon: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Image(systemName: icon)
                .font(.title)
                .foregroundStyle(.tint)
                .accessibilityHidden(true)
            Text(title)
                .font(.largeTitle.bold())
                .accessibilityAddTraits(.isHeader)
            Text(detail).foregroundStyle(.secondary)
        }
    }

    private func captchaNotice(_ action: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Label("\(action) requires a CAPTCHA on this server. Stonks Chat for iOS can’t complete it yet.", systemImage: "info.circle")
                .foregroundStyle(.secondary)
            if let deployment = model.deployment, let url = URL(string: deployment.url) {
                Link("Open server website", destination: url)
            }
        }
    }

    private func emailTokenField(_ title: String, linkPath: String) -> some View {
        Group {
            tokenField(title, text: $model.fields.code)
                .textContentType(.oneTimeCode)
            if present(model.fields.code), model.emailToken == nil {
                Text("This link doesn’t match the selected server or action. Paste only the code after \(linkPath).")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }

    private func emailField(forCredentials: Bool = false) -> some View {
        tokenField("Email address", text: $model.fields.email)
            .keyboardType(.emailAddress)
            .textContentType(forCredentials ? .username : .emailAddress)
    }

    private func passwordField(isNew: Bool = false) -> some View {
        SecureField(isNew ? "New password" : "Password", text: $model.fields.password)
            .textFieldStyle(.roundedBorder)
            .textContentType(isNew ? .newPassword : .password)
    }

    private func tokenField(_ title: String, text: Binding<String>) -> some View {
        TextField(title, text: text)
            .textFieldStyle(.roundedBorder)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
    }

    private func primary(_ title: String, enabled: Bool = true, action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(title).frame(maxWidth: .infinity) }
            .buttonStyle(.glassProminent)
            .controlSize(.large)
            .disabled(!enabled)
    }

    private func secondary(_ title: String, enabled: Bool = true, action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(title).frame(minHeight: 44, alignment: .leading) }
            .buttonStyle(.borderless)
            .disabled(!enabled)
    }

    private func present(_ value: String) -> Bool {
        !value.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }
}
