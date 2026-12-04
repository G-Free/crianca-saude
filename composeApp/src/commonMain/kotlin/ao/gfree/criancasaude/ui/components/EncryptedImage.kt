package ao.gfree.criancasaude.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import ao.gfree.criancasaude.platform.decodeImage
import ao.gfree.criancasaude.ui.theme.Slate100
import ao.gfree.criancasaude.ui.theme.Slate400

/** Carrega e decifra um anexo guardado no cofre local. */
val LocalAttachmentLoader = staticCompositionLocalOf<suspend (String) -> ByteArray?> { { null } }

@Composable
fun EncryptedImage(blobName: String, contentDescription: String?, modifier: Modifier = Modifier) {
  val loader = LocalAttachmentLoader.current
  val bitmap by produceState<ImageBitmap?>(null, blobName) {
    value = if (blobName.isBlank()) null else loader(blobName)?.let { decodeImage(it) }
  }
  val bmp = bitmap
  if (bmp != null) {
    Image(bmp, contentDescription, modifier = modifier, contentScale = ContentScale.Crop)
  } else {
    Box(modifier.background(Slate100), contentAlignment = Alignment.Center) {
      Icon(Icons.Default.Image, contentDescription, tint = Slate400)
    }
  }
}
