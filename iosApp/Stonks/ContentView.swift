import StonksShared
import SwiftUI

struct ContentView: View {
    var body: some View {
        VStack(spacing: 12) {
            Text("Stonks mobile shell")
                .font(.title)
            Text("Shared library \(SharedLibrary.shared.VERSION)")
            Text("SwiftUI owns iOS presentation")
                .foregroundStyle(.secondary)
        }
        .padding(24)
    }
}

#Preview {
    ContentView()
}
