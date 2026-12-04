package ao.gfree.criancasaude.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.LocationManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import ao.gfree.criancasaude.BuildConfig
import java.io.ByteArrayOutputStream
import java.security.SecureRandom

actual val isDebugBuild: Boolean = BuildConfig.DEBUG
actual val platformName: String = "android"

internal actual fun platformLog(level: String, tag: String, message: String) {
  when (level) {
    "E" -> Log.e("CS/$tag", message)
    "W" -> Log.w("CS/$tag", message)
    else -> Log.d("CS/$tag", message)
  }
}

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
  androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
}

internal actual fun playSystemFeedback(kind: FeedbackKind) {
  when (kind) {
    FeedbackKind.SUCCESS -> AndroidChime.playSuccess()
    FeedbackKind.NOTIFICATION -> AndroidChime.playNotification()
    FeedbackKind.TICK -> AndroidChime.playPleasantChime()
  }
}

actual fun decodeImage(bytes: ByteArray): ImageBitmap? =
  runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()

private val secureRandom = SecureRandom()
actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { secureRandom.nextBytes(it) }

/** Reduz a imagem para no máximo [maxSide] px e recomprime em JPEG (remove também metadados EXIF/GPS). */
internal fun readAndDownscale(context: Context, uri: Uri, maxSide: Int = 1600): ByteArray? = runCatching {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
  var sample = 1
  while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) sample *= 2
  val bmp = context.contentResolver.openInputStream(uri)?.use {
    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
  } ?: return null
  val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
  val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
  ByteArrayOutputStream().use { out ->
    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
    out.toByteArray()
  }
}.getOrNull()

@Composable
actual fun rememberImagePicker(onResult: (ByteArray?) -> Unit): ImagePickerLauncher {
  val context = LocalContext.current
  // Photo Picker do sistema: não requer permissão de acesso à galeria.
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    onResult(uri?.let { readAndDownscale(context, it) })
  }
  return remember(launcher) {
    object : ImagePickerLauncher {
      override fun launch() = launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
  }
}

@SuppressLint("MissingPermission")
private fun lastKnownCoarseLocation(context: Context): LocationResult {
  val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
  if (!granted) return LocationResult.PermissionDenied
  return runCatching {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return LocationResult.Unavailable
    val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
    loc?.let { LocationResult.Found(it.latitude, it.longitude) } ?: LocationResult.Unavailable
  }.getOrDefault(LocationResult.Unavailable)
}

@Composable
actual fun rememberLocationRequester(onResult: (LocationResult) -> Unit): LocationRequester {
  val context = LocalContext.current
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    onResult(if (granted) lastKnownCoarseLocation(context) else LocationResult.PermissionDenied)
  }
  return remember(launcher) {
    object : LocationRequester {
      override fun request() {
        val current = lastKnownCoarseLocation(context)
        if (current is LocationResult.PermissionDenied) launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        else onResult(current)
      }
    }
  }
}
