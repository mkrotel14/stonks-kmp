import Foundation
import StonksShared

@MainActor
final class HomeService {
    private let bridge: IosHomeBridge

    init(deployment: Deployment) {
        bridge = IosHomeBridge(deployment: deployment)
    }

    deinit {
        bridge.close()
    }

    /// Starts the shared gateway if needed, then waits for a usable snapshot.
    func load() async throws -> HomeSnapshot {
        try Task.checkCancellation()
        let result: IosHomeLoadResult? = try await call { bridge.load(completionHandler: $0) }
        try Task.checkCancellation()
        if let error = result?.error { throw HomeServiceError(error) }
        guard let snapshot = result?.snapshot else { throw HomeServiceError.unexpected }
        return HomeSnapshot(snapshot)
    }

    /// A fresh, oldest-first history page. Omit the cursor to load or refresh the latest page.
    func messages(channelID: String, beforeMessageID: String? = nil) async throws -> HomeMessagePage {
        try Task.checkCancellation()
        let result: IosHomeHistoryResult? = try await call {
            bridge.messages(channelId: channelID, beforeMessageId: beforeMessageID, completionHandler: $0)
        }
        try Task.checkCancellation()
        if let error = result?.error { throw HomeServiceError(error) }
        guard let page = result?.page else { throw HomeServiceError.unexpected }
        return HomeMessagePage(messages: page.messages.map(HomeMessage.init), hasMore: page.hasMore)
    }

    /// Returns the accepted message. Insert it by ID immediately, or call `messages` to refresh.
    func send(channelID: String, content: String) async throws -> HomeMessage {
        try Task.checkCancellation()
        let result: IosHomeSendResult? = try await call {
            bridge.send(channelId: channelID, content: content, idempotencyKey: UUID().uuidString, completionHandler: $0)
        }
        if let error = result?.error { throw HomeServiceError(error) }
        guard let message = result?.message else { throw HomeServiceError.unexpected }
        return HomeMessage(message)
    }

    /// Stops the gateway and removes this deployment's session from the Keychain.
    func logout() async throws {
        let error: AppError? = try await call { bridge.logout(completionHandler: $0) }
        if let error { throw HomeServiceError(error) }
    }

    /// Subscribes to the latest gateway state without opening a second connection.
    func updates() -> AsyncStream<HomeState> {
        AsyncStream(bufferingPolicy: .bufferingNewest(1)) { continuation in
            let observation = ObservationToken(bridge.observeHome(observer: StateObserver(continuation)))
            continuation.onTermination = { _ in observation.cancel() }
        }
    }

    /// Coalesced invalidations for the selected channel. Reload with `messages(channelID:)`.
    func messageUpdates(channelID: String) -> AsyncStream<Void> {
        AsyncStream(bufferingPolicy: .bufferingNewest(1)) { continuation in
            let observer = MessagesObserver(continuation)
            let observation = ObservationToken(bridge.observeMessages(channelId: channelID, observer: observer))
            continuation.onTermination = { _ in observation.cancel() }
        }
    }

    /// The full server directory count, not just the online members in the gateway snapshot.
    func serverMemberCount(serverID: String) async throws -> Int {
        try Task.checkCancellation()
        let result: IosHomeMemberCountResult? = try await call {
            bridge.serverMemberCount(serverId: serverID, completionHandler: $0)
        }
        try Task.checkCancellation()
        if let error = result?.error { throw HomeServiceError(error) }
        guard let result else { throw HomeServiceError.unexpected }
        return Int(result.count)
    }

    private func call<Value>(_ operation: (@escaping (Value?, Error?) -> Void) -> Void) async throws -> Value? {
        try await withCheckedThrowingContinuation { continuation in
            operation { value, error in
                if error != nil {
                    // Never forward a raw KMP exception or transport diagnostic to presentation.
                    continuation.resume(throwing: HomeServiceError.unexpected)
                } else {
                    continuation.resume(returning: value)
                }
            }
        }
    }
}

// Job.cancel is thread-safe; AsyncStream termination need not run on the main actor.
private struct ObservationToken: @unchecked Sendable {
    let observation: IosHomeObservation

    init(_ observation: IosHomeObservation) { self.observation = observation }
    func cancel() { observation.cancel() }
}

private final class StateObserver: NSObject, IosHomeStateObserver {
    private let continuation: AsyncStream<HomeState>.Continuation

    init(_ continuation: AsyncStream<HomeState>.Continuation) { self.continuation = continuation }

    func didUpdate(status: ConnectionStatus, snapshot: HomeSnapshotData?) {
        let phase: HomeConnectionPhase
        switch status.phase.name {
        case "IDLE": phase = .idle
        case "CONNECTING", "AUTHENTICATED": phase = .connecting
        case "READY": phase = .ready
        case "RECONNECTING": phase = .reconnecting
        case "LOGGED_OUT": phase = .signedOut
        case "FAILED" where status.reason?.name == "AUTHENTICATION_FAILED" || status.reason?.name == "SIGNED_OUT":
            phase = .signedOut
        default: phase = .failed
        }
        continuation.yield(HomeState(phase: phase, snapshot: snapshot.map(HomeSnapshot.init)))
    }

    func didFinish() { continuation.finish() }
}

private final class MessagesObserver: NSObject, IosHomeMessagesObserver {
    private let continuation: AsyncStream<Void>.Continuation

    init(_ continuation: AsyncStream<Void>.Continuation) { self.continuation = continuation }
    func didInvalidate() { continuation.yield(()) }
    func didFinish() { continuation.finish() }
}

private extension HomeSnapshot {
    init(_ snapshot: HomeSnapshotData) {
        self.init(
            currentUserID: snapshot.currentUserId,
            currentUserName: snapshot.currentUserName,
            directMessages: snapshot.directMessages.map(HomeChannel.init),
            servers: snapshot.servers.map { HomeServer(id: $0.id, name: $0.name, channels: $0.channels.map(HomeChannel.init)) },
            friends: snapshot.friends.map { HomeFriend(id: $0.id, name: $0.name, conversationID: $0.conversationId) }
        )
    }
}

private extension HomeChannel {
    init(_ channel: HomeChannelData) {
        self.init(
            id: channel.id,
            name: channel.name,
            serverID: channel.serverId,
            isVoice: channel.isVoice,
            supportsMessaging: channel.supportsMessaging,
            lastMessageID: channel.lastMessageId,
            mentionCount: Int(channel.mentionCount)
        )
    }
}

private extension HomeMessage {
    init(_ message: Message) {
        let author = message.author
        self.init(
            id: message.id,
            channelID: message.channelId,
            authorID: author.id,
            authorName: message.masquerade?.name ?? author.memberNickname ?? author.displayName ?? author.username,
            content: message.content,
            isSystem: message.system != nil,
            attachmentCount: message.attachments.count
        )
    }
}

private extension HomeServiceError {
    init(_ error: AppError) {
        self.init(code: error.code.name, message: error.message, retryable: error.retryable)
    }

    static let unexpected = Self(code: "UNKNOWN", message: "The home operation could not be completed.", retryable: true)
}
