package ao.gfree.criancasaude

import androidx.compose.ui.window.ComposeUIViewController
import platform.LocalAuthentication.LAContext

fun MainViewController() = ComposeUIViewController { App() }
fun probeLa() = LAContext()
