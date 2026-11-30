package com.rdxlabs.stonks.feature.authentication.data.source

internal enum class AuthenticationRemoteOperation {
    LOGIN,
    CREATE_ACCOUNT,
    RESEND_VERIFICATION,
    VERIFY_EMAIL,
    REQUEST_PASSWORD_RESET,
    CONFIRM_PASSWORD_RESET,
    RESTORE_SESSION,
    COMPLETE_ONBOARDING,
    LOGOUT,
}
