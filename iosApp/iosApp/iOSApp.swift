import SwiftUI
import FirebaseCore
import FirebaseAppCheck
import GoogleSignIn
import ComposeApp

/// App Attest em release; fornecedor de depuração em builds de desenvolvimento.
final class CriancaSaudeAppCheckFactory: NSObject, AppCheckProviderFactory {
  func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
    #if DEBUG
    return AppCheckDebugProvider(app: app)
    #else
    return AppAttestProvider(app: app)
    #endif
  }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
  func application(_ application: UIApplication,
                   didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
    // Sem GoogleService-Info.plist a app funciona apenas localmente (sem conta/nuvem).
    if Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil {
      AppCheck.setAppCheckProviderFactory(CriancaSaudeAppCheckFactory())
      FirebaseApp.configure()
    }
    return true
  }
}

@main
struct iOSApp: App {
  @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
  @Environment(\.scenePhase) private var scenePhase
  @State private var obscured = false

  var body: some Scene {
    WindowGroup {
      ZStack {
        ContentView().ignoresSafeArea(.all)
        if obscured { PrivacyCover() }
      }
      .onOpenURL { url in _ = GIDSignIn.sharedInstance.handle(url) }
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
