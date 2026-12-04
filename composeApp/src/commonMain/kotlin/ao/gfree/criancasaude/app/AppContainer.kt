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
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.app
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.LocalCacheSettings
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.firestore.firestoreSettings
import dev.gitlive.firebase.functions.FirebaseFunctions
import dev.gitlive.firebase.functions.functions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Configuração do projeto Firebase (ver docs/CONFIGURACAO.md). */
object AppConfig {
  /** Base Firestore nomeada usada pelo projeto original (AI Studio). */
  const val FIRESTORE_DATABASE_ID = "ai-studio-android-crianasa-fde88001-930e-4fb5-aa17-f6ad6a1096f1"
  /** Tem de coincidir com a região definida em functions/src/config.ts. */
  const val FUNCTIONS_REGION = "europe-west1"
}

/** Dependências fornecidas por cada plataforma. */
interface PlatformDeps {
  val crypto: CryptoBox
  val keyValueStore: KeyValueStore
  val files: PrivateFiles
  val identity: IdentityProvider
  val biometrics: BiometricAuthenticator
  /** false quando o ficheiro de configuração Firebase não está presente (app funciona só localmente). */
  val firebaseAvailable: Boolean
  fun databaseBuilder(): RoomDatabase.Builder<AppDatabase>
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

  private val firestore: FirebaseFirestore by lazy {
    Firebase.firestore(Firebase.app, AppConfig.FIRESTORE_DATABASE_ID).also { fs ->
      // Sem cache persistente do Firestore: a única cópia local é a base cifrada da app.
      runCatching { fs.settings = firestoreSettings { cacheSettings = LocalCacheSettings.Memory.newBuilder().build() } }
        .onFailure { AppLog.w("Container", "Não foi possível configurar o Firestore", it) }
    }
  }
  private val functions: FirebaseFunctions by lazy { Firebase.functions(AppConfig.FUNCTIONS_REGION) }

  val sync = SyncEngine(store, { firestore }, scope, ::nowMillis)
  val cloud = CloudApi({ functions }, { firestore })
  val repository = HealthRepository(store, settings, sync, cloud, vault, scope)
  val auth = AuthService({ Firebase.auth }, platform.identity)
  val pinManager = PinManager(settings)
  val lock = AppLockController(pinManager, settings)
  val biometrics: BiometricAuthenticator = platform.biometrics

  private val _authResolved = MutableStateFlow(!platform.firebaseAvailable)
  /** true depois de conhecido o estado inicial de autenticação. */
  val authResolved: StateFlow<Boolean> = _authResolved.asStateFlow()

  private val _currentUser = MutableStateFlow<AppUser?>(null)
  val currentUser: StateFlow<AppUser?> = _currentUser.asStateFlow()

  init {
    if (platform.firebaseAvailable) {
      scope.launch {
        runCatching {
          auth.userFlow.collect { user ->
            _currentUser.value = user
            repository.onAuthChanged(user)
            _authResolved.value = true
          }
        }.onFailure {
          AppLog.e("Container", "Autenticação indisponível", it)
          _authResolved.value = true
        }
      }
    } else {
      scope.launch { repository.onAuthChanged(null) }
    }
  }

  /** Atualiza o utilizador (ex.: após confirmar o e-mail ou receber um novo papel). */
  suspend fun refreshUser() {
    val u = auth.reloadUser()
    _currentUser.value = u
    repository.onAuthChanged(u)
  }

  /** Termina a sessão e apaga todos os dados locais, PIN incluído. */
  suspend fun signOutAndWipe() {
    repository.wipeLocalData()
    auth.signOut()
    lock.reset()
    _currentUser.value = null
  }

  companion object {
    private var instance: AppContainer? = null
    fun get(platform: () -> PlatformDeps): AppContainer = instance ?: AppContainer(platform()).also { instance = it }
  }
}
