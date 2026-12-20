import Foundation

struct HomeSnapshot: Equatable, Sendable {
    let currentUserID: String
    let currentUserName: String
    let directMessages: [HomeChannel]
    let servers: [HomeServer]
    let friends: [HomeFriend]
}

struct HomeFriend: Equatable, Identifiable, Sendable {
    let id: String
    let name: String
    /// Existing one-to-one DM channel ID; nil means no conversation is available to open.
    let conversationID: String?
}

struct HomeServer: Equatable, Identifiable, Sendable {
    let id: String
    let name: String
    let channels: [HomeChannel]
}

struct HomeChannel: Equatable, Identifiable, Sendable {
    let id: String
    let name: String
    let serverID: String?
    let isVoice: Bool
    let supportsMessaging: Bool
    let lastMessageID: String?
    let mentionCount: Int
}

struct HomeMessage: Equatable, Identifiable, Sendable {
    let id: String
    let channelID: String
    let authorID: String
    let authorName: String
    let content: String?
    let isSystem: Bool
    let attachmentCount: Int
}

struct HomeMessagePage: Equatable, Sendable {
    let messages: [HomeMessage]
    let hasMore: Bool
}

struct HomeState: Equatable, Sendable {
    let phase: HomeConnectionPhase
    let snapshot: HomeSnapshot?
}

enum HomeConnectionPhase: Equatable, Sendable {
    case idle, connecting, ready, reconnecting, failed, signedOut
}

struct HomeServiceError: LocalizedError, Equatable, Sendable {
    let code: String
    let message: String
    let retryable: Bool

    var errorDescription: String? { message }
}
