package ao.gfree.criancasaude.platform

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/** Build de depuração: fornecedor de depuração (registe o token impresso no logcat na consola Firebase). */
internal fun appCheckProviderFactory(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
