package ao.gfree.criancasaude.data

import ao.gfree.criancasaude.data.remote.SyncStatus

/** Estado de sincronização apresentado nos ecrãs (compatível com a versão Android original). */
sealed class FirestoreSyncState {
  data object Idle : FirestoreSyncState()
  data object Loading : FirestoreSyncState()
  data class Synced(val count: Int, val label: String = "Sincronizado na nuvem") : FirestoreSyncState()
  data class Offline(val count: Int, val label: String = "Apenas neste dispositivo") : FirestoreSyncState()
  data class Error(val message: String) : FirestoreSyncState()

  companion object {
    fun from(status: SyncStatus, count: Int, pending: Int): FirestoreSyncState = when (status) {
      SyncStatus.Idle -> Idle
      SyncStatus.Syncing -> Loading
      is SyncStatus.Synced -> if (pending > 0) Offline(count, "$pending alteração(ões) por enviar") else Synced(count)
      SyncStatus.LocalOnly -> Offline(count)
      is SyncStatus.Blocked -> Offline(count, status.reason)
      is SyncStatus.Error -> Error(status.message)
    }
  }
}
