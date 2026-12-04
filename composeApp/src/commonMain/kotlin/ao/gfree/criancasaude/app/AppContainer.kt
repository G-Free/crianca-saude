package ao.gfree.criancasaude.app

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import ao.gfree.criancasaude.core.nowMillis
import ao.gfree.criancasaude.data.HealthRepository
import ao.gfree.criancasaude.data.local.AppDatabase
import ao.gfree.criancasaude.data.local.RecordStore
import ao.gfree.criancasaude.data.remote.AppUser
import ao.gfree.criancasaude.data.remote.AuthService
import ao.gfree.criancasaude.data.remote.CloudApi
import ao.gfree.criancasaude.data.remote.IdentityProvider
import ao.gfree.criancasaude.data.remote.SyncEngine
import ao.gfree.criancasaude.platform.AppLog
import ao.gfree.criancasaude.security.AppLockController
import ao.gfree.criancasaude.security.BiometricAuthenticator
import ao.gfree.criancasaude.security.BlobVault
import ao.gfree.criancasaude.security.CryptoBox
import ao.gfree.criancasaude.security.KeyValueStore
import ao.gfree.criancasaude.security.PinManager
import ao.gfree.criancasaude.security.PrivateFiles
import ao.gfree.criancasaude.security.SecureSettings
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.CodeVerifierCache
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

/** Configuração do backend (ver docs/CONFIGURACAO.md). Estes valores são públicos por natureza. */
object AppConfig {
  const val SUPABASE_URL = "https://lhreqzgcajdetwtxwcza.supabase.co"
  /** Chave publicável: só permite o que as políticas RLS e as funções do servidor autorizam. */
  const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_fUY1eGrdFyrRCtipA_qPpA_cAoi0Gsa"

  /** Regresso à app depois de entrar com Microsoft/Apple no navegador. Registar em Auth > URL Configuration. */
  const val AUTH_SCHEME = "ao.gfree.criancasaude"
  const val AUTH_HOST = "login-callback"
  const val AUTH_REDIRECT_URL = "$AUTH_SCHEME://$AUTH_HOST"

  /**
   * ID de cliente OAuth "Web application" da Google Cloud (o mesmo configurado em
   * Supabase > Authentication > Providers > Google). Vazio = botão Google indica que não está configurado.
   */
  const val GOOGLE_WEB_CLIENT_ID = ""
}

/** Dependências fornecidas por cada plataforma. */
interface PlatformDeps {
  val crypto: CryptoBox
  val keyValueStore: KeyValueStore
  val files: PrivateFiles
  val identity: IdentityProvider
  val biometrics: BiometricAuthenticator
  fun databaseBuilder(): RoomDatabase.Builder<AppDatabase>
}

private val SupabaseJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}

/** Sessão Supabase guardada cifrada (AES-256-GCM com chave do Keystore/Keychain). */
private class EncryptedSessionManager(private val settings: SecureSettings) : SessionManager {
  override suspend fun saveSession(session: UserSession) =
    settings.put(KEY, SupabaseJson.encodeToString(UserSession.serializer(), session))
  override suspend fun loadSession(): UserSession? = settings.get(KEY)?.let {
    runCatching { SupabaseJson.decodeFromString(UserSession.serializer(), it) }.getOrNull()
  }
  override suspend fun deleteSession() = settings.put(KEY, null)
  companion object { const val KEY = "auth.session" }
}

private class EncryptedCodeVerifierCache(private val settings: SecureSettings) : CodeVerifierCache {
  override suspend fun saveCodeVerifier(codeVerifier: String) = settings.put(KEY, codeVerifier)
  override suspend fun loadCodeVerifier(): String? = settings.get(KEY)
  override suspend fun deleteCodeVerifier() = settings.put(KEY, null)
  companion object { const val KEY = "auth.pkce" }
}

/** Injeção de dependências manual (simples e multiplataforma). Uma instância por processo. */
class AppContainer(val platform: PlatformDeps) {
  val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  val crypto: CryptoBox = platform.crypto
  val settings = SecureSettings(platform.keyValueStore, crypto)

  private val database: AppDatabase = platform.databaseBuilder()
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.IO)
    .build()

  val store = RecordStore(database.recordDao(), crypto)
  val vault = BlobVault(platform.files, crypto)

  private val sessionManager = EncryptedSessionManager(settings)

  val supabase: SupabaseClient = createSupabaseClient(AppConfig.SUPABASE_URL, AppConfig.SUPABASE_PUBLISHABLE_KEY) {
    defaultSerializer = KotlinXSerializer(SupabaseJson)
    requestTimeout = 30.seconds
    install(Auth) {
      flowType = FlowType.PKCE
      scheme = AppConfig.AUTH_SCHEME
      host = AppConfig.AUTH_HOST
      sessionManager = this@AppContainer.sessionManager
      codeVerifierCache = EncryptedCodeVerifierCache(settings)
    }
    install(Postgrest)
    install(Functions)
  }

  val sync = SyncEngine(store, supabase, settings, ::nowMillis)
  val cloud = CloudApi(supabase)
  val repository = HealthRepository(store, settings, sync, cloud, vault, scope)
  val auth = AuthService(supabase, platform.identity) { sessionManager.loadSession() }
  val pinManager = PinManager(settings)
  val lock = AppLockController(pinManager, settings)
  val biometrics: BiometricAuthenticator = platform.biometrics

  private val _authResolved = MutableStateFlow(false)
  /** true depois de conhecido o estado inicial de autenticação. */
  val authResolved: StateFlow<Boolean> = _authResolved.asStateFlow()

  private val _currentUser = MutableStateFlow<AppUser?>(null)
  val currentUser: StateFlow<AppUser?> = _currentUser.asStateFlow()

  init {
    scope.launch {
      runCatching {
        auth.userFlow.collect { user ->
          val previous = _currentUser.value
          _currentUser.value = user
          if (previous?.uid != user?.uid || previous?.role != user?.role) repository.onAuthChanged(user)
          _authResolved.value = true
        }
      }.onFailure {
        AppLog.e("Container", "Autenticação indisponível", it)
        _authResolved.value = true
      }
    }
  }

  /** Atualiza o utilizador (ex.: depois de receber um papel profissional). */
  suspend fun refreshUser() {
    val u = auth.reloadUser()
    _currentUser.value = u
    repository.onAuthChanged(u)
  }

  /** Termina a sessão no servidor e apaga todos os dados locais, PIN incluído. */
  suspend fun signOutAndWipe() {
    auth.signOut()
    repository.wipeLocalData()
    lock.reset()
    _currentUser.value = null
  }

  companion object {
    private var instance: AppContainer? = null
    fun get(platform: () -> PlatformDeps): AppContainer = instance ?: AppContainer(platform()).also { instance = it }
  }
}
