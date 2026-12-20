import StonksShared
import SwiftUI

@MainActor
struct ContentView: View {
    private struct SignedIn {
        let service: HomeService
        let user: AuthenticationUser
        let serverURL: String
    }

    @State private var signedIn: SignedIn?
    @State private var authenticationID = UUID()
    @AppStorage("stonks.ios.appearance") private var appearance = HomeAppearance.system

    var body: some View {
        Group {
            if let signedIn {
                HomeView(service: signedIn.service, user: signedIn.user, serverURL: signedIn.serverURL) {
                    self.signedIn = nil
                    authenticationID = UUID()
                }
            } else {
                AuthFlowView { deployment, user in
                    signedIn = SignedIn(
                        service: HomeService(deployment: deployment),
                        user: user,
                        serverURL: deployment.url
                    )
                }
                .id(authenticationID)
            }
        }
        .preferredColorScheme(appearance.scheme)
    }
}

#Preview {
    ContentView()
}
