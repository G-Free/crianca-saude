package ao.gfree.criancasaude

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import ao.gfree.criancasaude.app.App
import ao.gfree.criancasaude.platform.AndroidPlatformActions
import ao.gfree.criancasaude.platform.CurrentActivity

class MainActivity : FragmentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Impede capturas de ecrã e esconde o conteúdo no ecrã de apps recentes (dados clínicos).
    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    enableEdgeToEdge()
    CurrentActivity.set(this)
    val container = (application as CriancaSaudeApplication).container
    setContent {
      val actions = remember { AndroidPlatformActions(this) }
      App(container, actions)
    }
  }

  override fun onResume() {
    super.onResume()
    CurrentActivity.set(this)
  }

  override fun onDestroy() {
    if (CurrentActivity.get() === this) CurrentActivity.set(null)
    super.onDestroy()
  }
}
