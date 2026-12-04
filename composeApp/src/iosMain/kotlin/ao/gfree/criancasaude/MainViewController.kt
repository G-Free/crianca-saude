package ao.gfree.criancasaude

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import ao.gfree.criancasaude.app.App
import ao.gfree.criancasaude.app.AppContainer
import ao.gfree.criancasaude.platform.IosBridge
import ao.gfree.criancasaude.platform.IosNativeBridge
import ao.gfree.criancasaude.platform.IosPlatformActions
import ao.gfree.criancasaude.platform.IosPlatformDeps
import ao.gfree.criancasaude.platform.IosToasts
import kotlinx.coroutines.delay
import io.github.jan.supabase.auth.handleDeeplinks
import platform.Foundation.NSURL
import platform.UIKit.UIViewController

/** Ponto de entrada chamado pelo Swift (ContentView). */
fun MainViewController(bridge: IosNativeBridge): UIViewController {
  IosBridge.native = bridge
  val container = AppContainer.get { IosPlatformDeps() }
  return ComposeUIViewController {
    val actions = remember { IosPlatformActions() }
    Box(Modifier.fillMaxSize()) {
      App(container, actions)
      ToastOverlay()
    }
  }
}

/** Chamado pelo AppDelegate quando a app volta ao primeiro plano (sincronização). */
fun onAppForeground() {
  runCatching { AppContainerHolder.requestSync() }
}

/** Regresso do início de sessão Microsoft/Apple pelo navegador (ao.gfree.criancasaude://login-callback). */
fun handleDeepLink(url: String) {
  val nsUrl = NSURL.URLWithString(url) ?: return
  runCatching { AppContainer.get { error("não inicializado") }.supabase.handleDeeplinks(nsUrl) }
}

private object AppContainerHolder {
  fun requestSync() = AppContainer.get { error("não inicializado") }.repository.requestSync(0)
}

@Composable
private fun ToastOverlay() {
  val msg by IosToasts.message.collectAsState()
  val current = msg ?: return
  LaunchedEffect(current.second) {
    delay(2800)
    IosToasts.clear()
  }
  Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 96.dp, start = 24.dp, end = 24.dp), contentAlignment = Alignment.BottomCenter) {
    Text(
      current.first,
      color = Color.White,
      modifier = Modifier.background(Color(0xE6222222), RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
    )
  }
}
