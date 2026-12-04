package ao.gfree.criancasaude.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Indica se a build é de depuração (logs e ferramentas de diagnóstico só neste caso). */
expect val isDebugBuild: Boolean

/** Nome curto da plataforma ("android" / "ios"). */
expect val platformName: String

/**
 * Registo de diagnóstico sem dados pessoais. Em release não escreve nada.
 * Nunca passar nomes, e-mails, UIDs ou conteúdo clínico.
 */
object AppLog {
  fun d(tag: String, message: String) { if (isDebugBuild) platformLog("D", tag, message) }
  fun w(tag: String, message: String, error: Throwable? = null) {
    if (isDebugBuild) platformLog("W", tag, message + (error?.let { " (${it::class.simpleName})" } ?: ""))
  }
  fun e(tag: String, message: String, error: Throwable? = null) {
    if (isDebugBuild) platformLog("E", tag, message + (error?.let { " (${it::class.simpleName})" } ?: ""))
  }
}

internal expect fun platformLog(level: String, tag: String, message: String)

/**
 * Ações que dependem do sistema operativo (mensagens curtas, chamadas, mapas, partilha de ficheiros).
 * Uma implementação por plataforma é fornecida através de [LocalPlatform].
 */
interface PlatformActions {
  fun toast(message: String, long: Boolean = false)
  fun dial(phoneNumber: String)
  fun sendSms(phoneNumber: String)
  fun openMap(latitude: Double, longitude: Double, label: String)
  fun openUrl(url: String): Boolean
  /** Partilha bytes como ficheiro temporário (apagado automaticamente pela app). */
  fun shareFile(bytes: ByteArray, fileName: String, mimeType: String)
  fun hapticSuccess()
  fun hapticNotification()
}

val LocalPlatform = staticCompositionLocalOf<PlatformActions> { error("PlatformActions não fornecido") }

/** Intercepta o gesto/botão "voltar" (Android). No iOS não tem efeito. */
@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Feedback sonoro/háptico discreto. Mantém a API da versão Android original. */
object AudioChime {
  fun playSuccess(platform: PlatformActions? = null) { platform?.hapticSuccess() ?: playSystemFeedback(FeedbackKind.SUCCESS) }
  fun playNotification(platform: PlatformActions? = null) { platform?.hapticNotification() ?: playSystemFeedback(FeedbackKind.NOTIFICATION) }
  fun playPleasantChime() = playSystemFeedback(FeedbackKind.TICK)
}

enum class FeedbackKind { SUCCESS, NOTIFICATION, TICK }

internal expect fun playSystemFeedback(kind: FeedbackKind)

/** Seletor de imagem da galeria; devolve os bytes (JPEG/PNG) ou null se cancelado. */
interface ImagePickerLauncher { fun launch() }

@Composable
expect fun rememberImagePicker(onResult: (ByteArray?) -> Unit): ImagePickerLauncher

/** Pedido de localização aproximada (permissão + leitura). */
interface LocationRequester { fun request() }

@Composable
expect fun rememberLocationRequester(onResult: (LocationResult) -> Unit): LocationRequester

sealed interface LocationResult {
  data class Found(val latitude: Double, val longitude: Double) : LocationResult
  data object PermissionDenied : LocationResult
  data object Unavailable : LocationResult
}

/** Descodifica bytes de imagem para exibição em Compose. */
expect fun decodeImage(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap?
