import SwiftUI
import FirebaseCore
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
  let bridge: NativeBridge

  func makeUIViewController(context: Context) -> UIViewController {
    MainViewControllerKt.MainViewController(bridge: bridge, firebaseConfigured: FirebaseApp.app() != nil)
  }

  func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
  private let bridge = NativeBridge()

  var body: some View {
    ComposeView(bridge: bridge).ignoresSafeArea(.keyboard)
  }
}
