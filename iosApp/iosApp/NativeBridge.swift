import Foundation
import UIKit
import CryptoKit
import Security
import AuthenticationServices
import PhotosUI
import UniformTypeIdentifiers
import CoreLocation
import FirebaseCore
import FirebaseAuth
import GoogleSignIn
import ComposeApp

/// Implementa em Swift as funcionalidades nativas usadas pelo código Kotlin partilhado.
final class NativeBridge: NSObject, IosNativeBridge {

  // MARK: Cifra (CryptoKit AES-256-GCM, chave no Keychain só deste dispositivo)

  private lazy var dataKey: SymmetricKey = KeychainKey.loadOrCreate(account: "data-key-v1")

  func seal(plain_ plain: Data) -> Data? {
    try? AES.GCM.seal(plain, using: dataKey).combined
  }

  func open(sealed_ sealed: Data) -> Data? {
    guard let box = try? AES.GCM.SealedBox(combined: sealed) else { return nil }
    return try? AES.GCM.open(box, using: dataKey)
  }

  // MARK: Google Sign-In

  func googleSignIn(completion: @escaping (String?, String?) -> Void) {
    DispatchQueue.main.async {
      guard let clientID = FirebaseApp.app()?.options.clientID else {
        completion(nil, "Início de sessão Google não configurado.")
        return
      }
      guard let presenter = UIApplication.topViewController() else {
        completion(nil, "Indisponível.")
        return
      }
      GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
      GIDSignIn.sharedInstance.signIn(withPresenting: presenter) { result, error in
        if let token = result?.user.idToken?.tokenString {
          completion(token, nil)
        } else {
          completion(nil, error == nil ? "Início de sessão cancelado." : "Não foi possível iniciar sessão com a Google.")
        }
      }
    }
  }

  // MARK: Sign in with Apple

  private var appleCoordinator: AppleSignInCoordinator?

  func appleSignIn(completion: @escaping (String?, String?, String?) -> Void) {
    DispatchQueue.main.async {
      let coordinator = AppleSignInCoordinator { [weak self] token, nonce, error in
        completion(token, nonce, error)
        self?.appleCoordinator = nil
      }
      self.appleCoordinator = coordinator
      coordinator.start()
    }
  }

  func signOutProviders() {
    GIDSignIn.sharedInstance.signOut()
  }

  // MARK: Microsoft (fluxo OAuth gerido pelo Firebase)

  private var oauthProvider: OAuthProvider?

  func oauthSignIn(providerId: String, completion: @escaping (String?) -> Void) {
    DispatchQueue.main.async {
      let provider = OAuthProvider(providerID: providerId)
      if providerId == "microsoft.com" {
        provider.scopes = ["openid", "email", "profile"]
        provider.customParameters = ["prompt": "select_account"]
      }
      self.oauthProvider = provider
      provider.getCredentialWith(nil) { credential, error in
        guard let credential = credential, error == nil else {
          self.oauthProvider = nil
          completion(error.map { NativeBridge.authMessage($0) } ?? "Início de sessão cancelado.")
          return
        }
        Auth.auth().signIn(with: credential) { _, error in
          self.oauthProvider = nil
          completion(error.map { NativeBridge.authMessage($0) })
        }
      }
    }
  }

  // MARK: Telemóvel (SMS)

  func sendPhoneCode(phoneNumber: String, completion: @escaping (String?, String?) -> Void) {
    DispatchQueue.main.async {
      Auth.auth().languageCode = "pt"
      PhoneAuthProvider.provider().verifyPhoneNumber(phoneNumber, uiDelegate: nil) { verificationID, error in
        completion(verificationID, error.map { NativeBridge.authMessage($0) })
      }
    }
  }

  func confirmPhoneCode(verificationId: String, code: String, completion: @escaping (String?) -> Void) {
    let credential = PhoneAuthProvider.provider().credential(withVerificationID: verificationId, verificationCode: code)
    Auth.auth().signIn(with: credential) { _, error in
      completion(error.map { NativeBridge.authMessage($0) })
    }
  }

  /// Devolve o código de erro Firebase (ex.: "invalid-verification-code") para ser traduzido no Kotlin.
  static func authMessage(_ error: Error) -> String {
    let ns = error as NSError
    if let name = ns.userInfo["FIRAuthErrorUserInfoNameKey"] as? String {
      return name.replacingOccurrences(of: "ERROR_", with: "").replacingOccurrences(of: "_", with: "-").lowercased()
    }
    return ns.localizedDescription
  }

  // MARK: Seletor de fotos (PHPicker, sem permissão de acesso à galeria)

  private var pickerDelegate: PickerDelegate?

  func pickImage(completion: @escaping (Data?) -> Void) {
    DispatchQueue.main.async {
      var config = PHPickerConfiguration()
      config.filter = .images
      config.selectionLimit = 1
      let picker = PHPickerViewController(configuration: config)
      let delegate = PickerDelegate { [weak self] data in
        completion(data)
        self?.pickerDelegate = nil
      }
      self.pickerDelegate = delegate
      picker.delegate = delegate
      UIApplication.topViewController()?.present(picker, animated: true)
    }
  }

  // MARK: Partilha de ficheiros (PDF / exportação)

  func shareFile(data: Data, fileName: String, mimeType: String) {
    DispatchQueue.main.async {
      let safeName = fileName.replacingOccurrences(of: "[^A-Za-z0-9._-]", with: "_", options: .regularExpression)
      let dir = FileManager.default.temporaryDirectory.appendingPathComponent("shared", isDirectory: true)
      try? FileManager.default.removeItem(at: dir)
      try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
      let url = dir.appendingPathComponent(safeName)
      do {
        try data.write(to: url, options: [.completeFileProtection])
      } catch {
        return
      }
      let activity = UIActivityViewController(activityItems: [url], applicationActivities: nil)
      activity.completionWithItemsHandler = { _, _, _, _ in try? FileManager.default.removeItem(at: url) }
      if let top = UIApplication.topViewController() {
        activity.popoverPresentationController?.sourceView = top.view
        top.present(activity, animated: true)
      }
    }
  }

  // MARK: Localização aproximada

  private var locationHelper: LocationHelper?

  func requestLocation(completion: @escaping (KotlinDouble, KotlinDouble, KotlinInt) -> Void) {
    DispatchQueue.main.async {
      let helper = LocationHelper { [weak self] lat, lng, status in
        completion(KotlinDouble(value: lat), KotlinDouble(value: lng), KotlinInt(value: Int32(status)))
        self?.locationHelper = nil
      }
      self.locationHelper = helper
      helper.start()
    }
  }
}

// MARK: - Keychain

enum KeychainKey {
  private static let service = "ao.gfree.criancasaude"

  static func loadOrCreate(account: String) -> SymmetricKey {
    let query: [String: Any] = [
      kSecClass as String: kSecClassGenericPassword,
      kSecAttrService as String: service,
      kSecAttrAccount as String: account,
      kSecReturnData as String: true,
      kSecMatchLimit as String: kSecMatchLimitOne,
    ]
    var item: CFTypeRef?
    if SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess, let data = item as? Data {
      return SymmetricKey(data: data)
    }
    let key = SymmetricKey(size: .bits256)
    let keyData = key.withUnsafeBytes { Data($0) }
    let add: [String: Any] = [
      kSecClass as String: kSecClassGenericPassword,
      kSecAttrService as String: service,
      kSecAttrAccount as String: account,
      kSecValueData as String: keyData,
      // Disponível após o primeiro desbloqueio (sincronização em segundo plano), nunca em backups nem noutro dispositivo.
      kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
    ]
    SecItemAdd(add as CFDictionary, nil)
    return key
  }
}

// MARK: - Apple

final class AppleSignInCoordinator: NSObject, ASAuthorizationControllerDelegate, ASAuthorizationControllerPresentationContextProviding {
  private let completion: (String?, String?, String?) -> Void
  private var rawNonce = ""

  init(completion: @escaping (String?, String?, String?) -> Void) {
    self.completion = completion
  }

  func start() {
    rawNonce = Self.randomNonce()
    let request = ASAuthorizationAppleIDProvider().createRequest()
    request.requestedScopes = [.fullName, .email]
    request.nonce = Self.sha256(rawNonce)
    let controller = ASAuthorizationController(authorizationRequests: [request])
    controller.delegate = self
    controller.presentationContextProvider = self
    controller.performRequests()
  }

  func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
    UIApplication.topViewController()?.view.window ?? ASPresentationAnchor()
  }

  func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
    guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
          let tokenData = credential.identityToken,
          let token = String(data: tokenData, encoding: .utf8) else {
      completion(nil, nil, "Não foi possível iniciar sessão com a Apple.")
      return
    }
    completion(token, rawNonce, nil)
  }

  func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
    completion(nil, nil, "Início de sessão cancelado.")
  }

  private static func randomNonce(length: Int = 32) -> String {
    let charset = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
    var bytes = [UInt8](repeating: 0, count: length)
    _ = SecRandomCopyBytes(kSecRandomDefault, length, &bytes)
    return String(bytes.map { charset[Int($0) % charset.count] })
  }

  private static func sha256(_ input: String) -> String {
    SHA256.hash(data: Data(input.utf8)).map { String(format: "%02x", $0) }.joined()
  }
}

// MARK: - PHPicker

final class PickerDelegate: NSObject, PHPickerViewControllerDelegate {
  private let completion: (Data?) -> Void
  init(completion: @escaping (Data?) -> Void) { self.completion = completion }

  func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
    picker.dismiss(animated: true)
    guard let provider = results.first?.itemProvider,
          provider.hasItemConformingToTypeIdentifier(UTType.image.identifier) else {
      completion(nil)
      return
    }
    provider.loadDataRepresentation(forTypeIdentifier: UTType.image.identifier) { data, _ in
      // Reduz para 1600 px e recomprime em JPEG (remove metadados EXIF/GPS).
      let output = data.flatMap { UIImage(data: $0) }.flatMap { $0.downscaled(maxSide: 1600).jpegData(compressionQuality: 0.85) }
      DispatchQueue.main.async { self.completion(output) }
    }
  }
}

extension UIImage {
  func downscaled(maxSide: CGFloat) -> UIImage {
    let scale = min(1, maxSide / max(size.width, size.height))
    if scale >= 1 { return self }
    let newSize = CGSize(width: size.width * scale, height: size.height * scale)
    return UIGraphicsImageRenderer(size: newSize).image { _ in draw(in: CGRect(origin: .zero, size: newSize)) }
  }
}

// MARK: - Localização

final class LocationHelper: NSObject, CLLocationManagerDelegate {
  private let manager = CLLocationManager()
  private let completion: (Double, Double, Int) -> Void
  private var finished = false

  init(completion: @escaping (Double, Double, Int) -> Void) {
    self.completion = completion
    super.init()
    manager.delegate = self
    manager.desiredAccuracy = kCLLocationAccuracyKilometer
  }

  func start() {
    switch manager.authorizationStatus {
    case .notDetermined: manager.requestWhenInUseAuthorization()
    case .denied, .restricted: finish(0, 0, 1)
    default: manager.requestLocation()
    }
  }

  func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
    switch manager.authorizationStatus {
    case .authorizedWhenInUse, .authorizedAlways: manager.requestLocation()
    case .denied, .restricted: finish(0, 0, 1)
    default: break
    }
  }

  func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
    guard let loc = locations.last else { return finish(0, 0, 2) }
    finish(loc.coordinate.latitude, loc.coordinate.longitude, 0)
  }

  func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
    finish(0, 0, 2)
  }

  private func finish(_ lat: Double, _ lng: Double, _ status: Int) {
    if finished { return }
    finished = true
    completion(lat, lng, status)
  }
}

// MARK: - Utilitários

extension UIApplication {
  static func topViewController() -> UIViewController? {
    let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first { $0.activationState == .foregroundActive }
      ?? UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
    var top = scene?.windows.first { $0.isKeyWindow }?.rootViewController
    while let presented = top?.presentedViewController { top = presented }
    return top
  }
}
