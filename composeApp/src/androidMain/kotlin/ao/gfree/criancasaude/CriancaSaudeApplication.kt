package ao.gfree.criancasaude

import android.app.Application
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ao.gfree.criancasaude.app.AppContainer
import ao.gfree.criancasaude.platform.AndroidPlatformActions
import ao.gfree.criancasaude.platform.AndroidPlatformDeps
import ao.gfree.criancasaude.platform.AppLog
import ao.gfree.criancasaude.platform.appCheckProviderFactory
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import java.util.concurrent.TimeUnit

class CriancaSaudeApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    val firebaseReady = runCatching {
      (FirebaseApp.getApps(this).firstOrNull() ?: FirebaseApp.initializeApp(this)) != null
    }.getOrDefault(false)
    if (firebaseReady) {
      runCatching { FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProviderFactory()) }
        .onFailure { AppLog.e("App", "App Check não inicializado", it) }
    } else {
      AppLog.w("App", "google-services.json ausente: modo apenas local")
    }
    container = AppContainer.get { AndroidPlatformDeps(this, firebaseReady) }
    AndroidPlatformActions.cleanupSharedFiles(this)
    if (firebaseReady) scheduleSync()
  }

  private fun scheduleSync() {
    val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
      .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
      .build()
    WorkManager.getInstance(this).enqueueUniquePeriodicWork("cs-sync", ExistingPeriodicWorkPolicy.KEEP, request)
  }
}

/** Envia alterações pendentes em segundo plano (mesmo que a app não seja aberta). */
class SyncWorker(context: android.content.Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val app = applicationContext as CriancaSaudeApplication
    return if (app.container.repository.syncPendingOfflineChanges().isSuccess) Result.success() else Result.retry()
  }
}
