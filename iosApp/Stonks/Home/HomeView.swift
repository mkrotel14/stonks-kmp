import StonksShared
import SwiftUI

@MainActor
struct HomeView: View {
    private enum TabID: Hashable { case messages, servers, you }
    private enum Route: Hashable {
        case conversation(String)
        case server(String)
        case channel(server: String, id: String)
        case profile
        case appearance
        case about
    }
    private enum Inbox: Hashable { case conversations, friends }

    @State private var selection: TabID = .messages
    @State private var inbox: Inbox = .conversations
    @State private var messagesPath: [Route] = []
    @State private var serversPath: [Route] = []
    @State private var youPath: [Route] = []
    @State private var snapshot: HomeSnapshot?
    @State private var phase: HomeConnectionPhase = .idle
    @State private var loadError: String?
    @State private var actionError: String?
    @State private var loading = false
    @State private var confirmSignOut = false
    @State private var signingOut = false
    @AppStorage("stonks.ios.appearance") private var appearance = HomeAppearance.system

    let service: HomeService
    let user: AuthenticationUser
    let serverURL: String
    let onSignedOut: () -> Void

    init(service: HomeService, user: AuthenticationUser, serverURL: String, onSignedOut: @escaping () -> Void) {
        self.service = service
        self.user = user
        self.serverURL = serverURL
        self.onSignedOut = onSignedOut
    }

    var body: some View {
        Group {
            if let actionError {
                ContentUnavailableView {
                    Label("Sign-out incomplete", systemImage: "person.crop.circle.badge.exclamationmark")
                } description: {
                    Text(actionError)
                } actions: {
                    Button("Retry Sign-Out") { Task { await signOut() } }
                        .buttonStyle(.glassProminent)
                        .disabled(signingOut)
                }
            } else {
                tabs.disabled(signingOut)
            }
        }
        .task { await load() }
        .task { await observeGateway() }
        .confirmationDialog("Sign out of Stonks Chat?", isPresented: $confirmSignOut, titleVisibility: .visible) {
            Button("Sign Out", role: .destructive) { Task { await signOut() } }
        }
    }

    private var tabs: some View {
        TabView(selection: $selection) {
            Tab("Messages", systemImage: "bubble.left.and.bubble.right", value: TabID.messages) {
                NavigationStack(path: $messagesPath) {
                    messagesList
                        .navigationDestination(for: Route.self, destination: destination)
                }
            }
            Tab("Servers", systemImage: "square.grid.2x2", value: TabID.servers) {
                NavigationStack(path: $serversPath) {
                    serversList
                        .navigationDestination(for: Route.self, destination: destination)
                }
            }
            Tab("You", systemImage: "person.crop.circle", value: TabID.you) {
                NavigationStack(path: $youPath) {
                    settingsList
                        .navigationDestination(for: Route.self, destination: destination)
                }
            }
        }
        .safeAreaInset(edge: .top, spacing: 0) {
            if snapshot != nil && (phase == .reconnecting || phase == .failed) {
                HStack {
                    Label(phase == .failed ? "Connection lost" : "Reconnecting…", systemImage: "wifi.exclamationmark")
                    if phase == .failed {
                        Button("Retry") { Task { await load() } }.disabled(loading)
                    }
                }
                .font(.footnote)
                .padding(.vertical, 7)
                .frame(maxWidth: .infinity)
                .background(.bar)
            }
        }
    }

    private var messagesList: some View {
        Group {
            if let snapshot {
                List {
                    Section {
                        Picker("Messages", selection: $inbox) {
                            Text("Conversations").tag(Inbox.conversations)
                            Text("Friends").tag(Inbox.friends)
                        }
                        .pickerStyle(.segmented)
                        .listRowInsets(EdgeInsets())
                        .listRowBackground(Color.clear)
                    }
                    switch inbox {
                    case .conversations:
                        if snapshot.directMessages.isEmpty {
                            ContentUnavailableView("No conversations", systemImage: "bubble.left.and.bubble.right")
                        }
                        ForEach(snapshot.directMessages) { channel in
                            NavigationLink(value: Route.conversation(channel.id)) {
                                channelLabel(channel, systemImage: "bubble.left")
                            }
                        }
                    case .friends:
                        if snapshot.friends.isEmpty {
                            ContentUnavailableView("No friends yet", systemImage: "person.2")
                        }
                        ForEach(snapshot.friends) { friend in
                            if let id = friend.conversationID {
                                NavigationLink(value: Route.conversation(id)) {
                                    Label(friend.name, systemImage: "person.crop.circle")
                                }
                            } else {
                                Label(friend.name, systemImage: "person.crop.circle")
                            }
                        }
                    }
                }
                .refreshable { await load() }
            } else {
                gatewayPlaceholder
            }
        }
        .navigationTitle("Messages")
    }

    private var serversList: some View {
        Group {
            if let snapshot {
                if snapshot.servers.isEmpty {
                    ContentUnavailableView("No servers yet", systemImage: "square.grid.2x2")
                } else {
                    List(snapshot.servers) { server in
                        NavigationLink(value: Route.server(server.id)) {
                            Label(server.name, systemImage: "square.stack")
                        }
                    }
                    .refreshable { await load() }
                }
            } else {
                gatewayPlaceholder
            }
        }
        .navigationTitle("Servers")
    }

    private var settingsList: some View {
        List {
            Section {
                NavigationLink(value: Route.profile) {
                    Label(snapshot?.currentUserName ?? user.username, systemImage: "person.crop.circle.fill")
                        .font(.headline)
                }
            }
            Section("App") {
                NavigationLink(value: Route.appearance) { Label("Appearance", systemImage: "circle.lefthalf.filled") }
                NavigationLink(value: Route.about) { Label("About", systemImage: "info.circle") }
            }
            Section {
                Button("Sign Out", role: .destructive) { confirmSignOut = true }
                    .disabled(signingOut)
            }
        }
        .navigationTitle("You")
    }

    @ViewBuilder
    private var gatewayPlaceholder: some View {
        if let loadError {
            ContentUnavailableView {
                Label("Couldn’t load Stonks Chat", systemImage: "wifi.exclamationmark")
            } description: {
                Text(loadError)
            } actions: {
                Button("Try Again") { Task { await load() } }
                    .buttonStyle(.bordered)
                    .disabled(loading)
            }
        } else {
            ProgressView("Connecting…")
        }
    }

    @ViewBuilder
    private func destination(_ route: Route) -> some View {
        switch route {
        case .conversation(let id):
            if let channel = snapshot?.directMessages.first(where: { $0.id == id }) {
                chat(channel)
            } else {
                missingChannel
            }
        case .server(let serverID):
            if let server = snapshot?.servers.first(where: { $0.id == serverID }) {
                serverChannels(server)
            } else {
                ContentUnavailableView("Server unavailable", systemImage: "square.grid.2x2")
            }
        case let .channel(serverID, id):
            if let channel = snapshot?.servers.first(where: { $0.id == serverID })?.channels.first(where: { $0.id == id }) {
                chat(channel)
            } else {
                missingChannel
            }
        case .profile:
            Form {
                LabeledContent("Username", value: snapshot?.currentUserName ?? user.username)
                LabeledContent("Server", value: serverURL)
            }
            .navigationTitle("Profile")
        case .appearance:
            Form {
                Picker("Appearance", selection: $appearance) {
                    Text("System").tag(HomeAppearance.system)
                    Text("Light").tag(HomeAppearance.light)
                    Text("Dark").tag(HomeAppearance.dark)
                }
                .pickerStyle(.inline)
            }
            .navigationTitle("Appearance")
        case .about:
            Form {
                LabeledContent("App version", value: Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "—")
                LabeledContent("Shared library", value: SharedLibrary.shared.VERSION)
            }
            .navigationTitle("About")
        }
    }

    private var missingChannel: some View {
        ContentUnavailableView("Conversation unavailable", systemImage: "bubble.left")
    }

    private func serverChannels(_ server: HomeServer) -> some View {
        List {
            Section("Channels") {
                if server.channels.isEmpty { Text("No channels to show").foregroundStyle(.secondary) }
                ForEach(server.channels) { channel in
                    if channel.supportsMessaging && !channel.isVoice {
                        NavigationLink(value: Route.channel(server: server.id, id: channel.id)) {
                            channelLabel(channel, systemImage: "number")
                        }
                    } else if channel.isVoice {
                        VStack(alignment: .leading, spacing: 4) {
                            Label(channel.name, systemImage: "speaker.wave.2")
                            Text("Voice isn’t available on iOS yet").font(.caption).foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
        .navigationTitle(server.name)
    }

    private func channelLabel(_ channel: HomeChannel, systemImage: String) -> some View {
        HStack {
            Label(channel.name, systemImage: systemImage)
            if channel.mentionCount > 0 {
                Spacer()
                Text(channel.mentionCount, format: .number)
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(.secondary)
                    .accessibilityLabel("Mentions: \(channel.mentionCount)")
            }
        }
    }

    @ViewBuilder
    private func chat(_ channel: HomeChannel) -> some View {
        if channel.supportsMessaging && !channel.isVoice {
            ChatView(channel: channel, currentUserID: user.id, service: service)
                .id(channel.id)
        } else {
            missingChannel
        }
    }

    private func observeGateway() async {
        for await state in service.updates() {
            if Task.isCancelled { return }
            phase = state.phase
            if let update = state.snapshot {
                snapshot = update
                loadError = nil
            }
            if state.phase == .failed && snapshot == nil && loadError == nil {
                loadError = String(localized: "The server connection was lost.")
            }
            if state.phase == .signedOut && !signingOut && actionError == nil {
                onSignedOut()
                return
            }
        }
    }

    private func load() async {
        guard !loading else { return }
        loading = true
        defer { loading = false }
        do {
            let initial = try await service.load()
            if snapshot == nil { snapshot = initial }
            loadError = nil
        } catch is CancellationError {
        } catch {
            loadError = error.localizedDescription
        }
    }

    private func signOut() async {
        guard !signingOut else { return }
        signingOut = true
        defer { signingOut = false }
        do {
            try await service.logout()
            onSignedOut()
        } catch {
            actionError = error.localizedDescription
        }
    }
}

enum HomeAppearance: String {
    case system, light, dark

    var scheme: ColorScheme? {
        switch self {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}
