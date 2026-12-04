import SwiftUI
import GoogleSignIn
import ComposeApp

@main
struct iOSApp: App {
  @Environment(\.scenePhase) private var scenePhase
  @State private var obscured = false

  var body: some Scene {
    WindowGroup {
      ZStack {
        ContentView().ignoresSafeArea(.all)
        if obscured { PrivacyCover() }
      }
      .onOpenURL { url in
        // Regresso do início de sessão Microsoft/Apple pelo navegador; caso contrário, Google Sign-In.
        if url.scheme == "ao.gfree.criancasaude" {
          MainViewControllerKt.handleDeepLink(url: url.absoluteString)
          return
        }
        _ = GIDSignIn.sharedInstance.handle(url)
      }
    }
    .onChange(of: scenePhase) { phase in
      // Esconde os dados clínicos no seletor de apps e em capturas do sistema.
      obscured = phase != .active
      if phase == .active { MainViewControllerKt.onAppForeground() }
    }
  }
}

struct PrivacyCover: View {
  var body: some View {
    ZStack {
      Rectangle().fill(.ultraThickMaterial).ignoresSafeArea()
      VStack(spacing: 12) {
        Image(systemName: "lock.shield.fill").font(.system(size: 48)).foregroundStyle(.teal)
        Text("CriançaSaúde").font(.headline)
      }
    }
  }
}
