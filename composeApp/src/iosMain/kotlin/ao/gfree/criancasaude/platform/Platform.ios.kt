package ao.gfree.criancasaude.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSLog
import platform.Foundation.create
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.posix.memcpy
import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalNativeApi::class)
actual val isDebugBuild: Boolean = Platform.isDebugBinary
actual val platformName: String = "ios"

internal actual fun platformLog(level: String, tag: String, message: String) {
  NSLog("CS/%@ [%@] %@", tag, level, message)
}

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
  // iOS usa gestos de navegação próprios; os ecrãs têm sempre um botão "Voltar" visível.
}

internal actual fun playSystemFeedback(kind: FeedbackKind) {
  when (kind) {
    FeedbackKind.SUCCESS -> UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
    FeedbackKind.NOTIFICATION -> UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeWarning)
    FeedbackKind.TICK -> UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).impactOccurred()
  }
}

actual fun decodeImage(bytes: ByteArray): ImageBitmap? =
  runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomBytes(size: Int): ByteArray {
  val out = ByteArray(size)
  if (size == 0) return out
  val status = out.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.toULong(), it.addressOf(0)) }
  check(status == 0) { "SecRandomCopyBytes falhou" }
  return out
}

@OptIn(ExperimentalForeignApi::class)
fun ByteArray.toNSData(): NSData = memScoped {
  NSData.create(bytes = allocArrayOf(this@toNSData), length = this@toNSData.size.toULong())
}

@OptIn(ExperimentalForeignApi::class)
fun NSData.toByteArray(): ByteArray {
  val size = length.toInt()
  val out = ByteArray(size)
  if (size > 0) out.usePinned { memcpy(it.addressOf(0), bytes, length) }
  return out
}

@Composable
actual fun rememberImagePicker(onResult: (ByteArray?) -> Unit): ImagePickerLauncher = remember {
  object : ImagePickerLauncher {
    override fun launch() {
      IosBridge.native.pickImage { data -> onResult(data?.toByteArray()) }
    }
  }
}

@Composable
actual fun rememberLocationRequester(onResult: (LocationResult) -> Unit): LocationRequester = remember {
  object : LocationRequester {
    override fun request() {
      IosBridge.native.requestLocation { lat, lng, status ->
        onResult(
          when (status) {
            0 -> LocationResult.Found(lat, lng)
            1 -> LocationResult.PermissionDenied
            else -> LocationResult.Unavailable
          },
        )
      }
    }
  }
}
