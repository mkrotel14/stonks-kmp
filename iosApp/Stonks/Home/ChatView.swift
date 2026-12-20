import SwiftUI
import UIKit

@MainActor
struct ChatView: View {
    let channel: HomeChannel
    let currentUserID: String
    let service: HomeService

    @State private var messages: [HomeMessage] = []
    @State private var draft = ""
    @State private var hasLoaded = false
    @State private var hasMore = false
    @State private var loadingLatest = false
    @State private var loadingHistory = false
    @State private var needsRefresh = false
    @State private var sending = false
    @State private var historyError: String?
    @State private var sendError: String?
    @State private var scrollRequest = 0
    @State private var sendRevision = 0

    init(channel: HomeChannel, currentUserID: String, service: HomeService) {
        self.channel = channel
        self.currentUserID = currentUserID
        self.service = service
    }

    private var canSend: Bool {
        channel.supportsMessaging && !sending && !draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    var body: some View {
        ScrollViewReader { scroll in
            ScrollView {
                LazyVStack(spacing: 14) {
                    if let historyError {
                        VStack(spacing: 8) {
                            Text(historyError).font(.footnote).foregroundStyle(.secondary)
                            Button("Retry") { Task { await loadLatest() } }
                        }
                        .frame(maxWidth: .infinity)
                    }
                    if hasMore {
                        Button(loadingHistory ? "Loading…" : "Load Earlier Messages") {
                            Task { await loadEarlier() }
                        }
                        .font(.footnote)
                        .disabled(loadingHistory || loadingLatest)
                    }
                    if !hasLoaded && loadingLatest {
                        ProgressView("Loading messages…")
                            .frame(maxWidth: .infinity, minHeight: 130)
                    } else if hasLoaded && messages.isEmpty {
                        ContentUnavailableView("No messages yet", systemImage: "bubble.left")
                    }
                    ForEach(messages) { message in
                        messageRow(message)
                    }
                    Color.clear.frame(height: 1).id("timeline-bottom")
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .defaultScrollAnchor(.bottom, for: .initialOffset)
            .scrollDismissesKeyboard(.interactively)
            .refreshable { await loadLatest() }
            .onChange(of: scrollRequest) { _, _ in
                scroll.scrollTo("timeline-bottom", anchor: .bottom)
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if channel.supportsMessaging { composer }
        }
        .navigationTitle(channel.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarVisibility(.hidden, for: .tabBar)
        .task(id: channel.id) {
            let updates = service.messageUpdates(channelID: channel.id)
            await loadLatest()
            for await _ in updates {
                if Task.isCancelled { return }
                await loadLatest()
            }
        }
        .alert("Couldn’t send message", isPresented: Binding(
            get: { sendError != nil }, set: { if !$0 { sendError = nil } }
        )) {
            Button("OK", role: .cancel) { sendError = nil }
        } message: {
            Text(sendError ?? "")
        }
    }

    private var composer: some View {
        HStack(alignment: .bottom, spacing: 10) {
            TextField("Message", text: $draft, axis: .vertical)
                .lineLimit(1...5)
                .textFieldStyle(.roundedBorder)
                .accessibilityLabel("Message")
            Button {
                Task { await send() }
            } label: {
                if sending {
                    ProgressView().controlSize(.small)
                } else {
                    Image(systemName: "arrow.up").fontWeight(.semibold)
                }
            }
            .buttonStyle(.glassProminent)
            .buttonBorderShape(.circle)
            .accessibilityLabel("Send message")
            .disabled(!canSend)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(.bar)
    }

    @ViewBuilder
    private func messageRow(_ message: HomeMessage) -> some View {
        if message.isSystem {
            Text(message.content ?? "Channel activity")
                .font(.caption)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity)
        } else {
            let mine = message.authorID == currentUserID
            VStack(alignment: mine ? .trailing : .leading, spacing: 4) {
                Text(message.authorName).font(.caption.weight(.medium)).foregroundStyle(.secondary)
                VStack(alignment: .leading, spacing: 5) {
                    if let content = message.content, !content.isEmpty {
                        Text(content)
                            .textSelection(.enabled)
                            .contextMenu {
                                Button("Copy Text", systemImage: "doc.on.doc") {
                                    UIPasteboard.general.string = content
                                }
                            }
                    }
                    if message.attachmentCount > 0 {
                        Label("Attachments: \(message.attachmentCount)", systemImage: "paperclip")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(mine ? Color.accentColor.opacity(0.15) : Color(uiColor: .secondarySystemBackground), in: .rect(cornerRadius: 16))
            }
            .frame(maxWidth: .infinity, alignment: mine ? .trailing : .leading)
            .padding(mine ? .leading : .trailing, 36)
        }
    }

    private func loadLatest() async {
        if loadingLatest || loadingHistory {
            needsRefresh = true
            return
        }
        loadingLatest = true
        defer { loadingLatest = false }
        repeat {
            needsRefresh = false
            let revision = sendRevision
            do {
                let page = try await service.messages(channelID: channel.id)
                if Task.isCancelled { return }
                // A history fetch that started before a successful send must not hide it.
                if revision != sendRevision {
                    needsRefresh = true
                    continue
                }
                let firstLoad = !hasLoaded
                let older: [HomeMessage]
                if page.hasMore, let first = page.messages.first,
                   let overlap = messages.firstIndex(where: { $0.id == first.id }) {
                    older = Array(messages.prefix(upTo: overlap))
                } else {
                    older = []
                }
                // Keep earlier loaded pages when the newest page overlaps them.
                // Replace the newest window so edits and deletions there are reflected.
                messages = unique(older + page.messages)
                if older.isEmpty { hasMore = page.hasMore }
                hasLoaded = true
                historyError = nil
                if firstLoad { scrollRequest += 1 }
            } catch is CancellationError {
                return
            } catch {
                historyError = error.localizedDescription
            }
        } while needsRefresh && !Task.isCancelled
    }

    private func loadEarlier() async {
        guard !loadingHistory, !loadingLatest, let first = messages.first else { return }
        loadingHistory = true
        do {
            let page = try await service.messages(channelID: channel.id, beforeMessageID: first.id)
            messages = unique(page.messages + messages)
            hasMore = page.hasMore && page.messages.contains { $0.id != first.id }
            historyError = nil
        } catch is CancellationError {
        } catch {
            historyError = error.localizedDescription
        }
        loadingHistory = false
        if needsRefresh { await loadLatest() }
    }

    private func send() async {
        guard canSend else { return }
        let submitted = draft
        sending = true
        defer { sending = false }
        do {
            let message = try await service.send(channelID: channel.id, content: submitted.trimmingCharacters(in: .whitespacesAndNewlines))
            sendRevision += 1
            messages = unique(messages + [message])
            if draft == submitted { draft = "" }
            scrollRequest += 1
        } catch {
            sendError = error.localizedDescription
        }
    }

    private func unique(_ messages: [HomeMessage]) -> [HomeMessage] {
        var ids = Set<String>()
        return messages.filter { ids.insert($0.id).inserted }
    }
}
