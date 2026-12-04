package ao.gfree.criancasaude.data.local

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Cada registo clínico é guardado como JSON cifrado (AES-256-GCM) em [payload].
 * Só os metadados necessários para pesquisa (dono, tipo, criança, datas) ficam em claro;
 * nomes, diagnósticos, alergias, etc. nunca são gravados sem cifra.
 */
@Entity(
  tableName = "records",
  primaryKeys = ["ownerId", "kind", "id"],
  indices = [Index(value = ["ownerId", "kind", "childId"])],
)
data class RecordEntity(
  val ownerId: String,
  val kind: String,
  val id: String,
  val childId: String,
  val updatedAt: Long,
  /** true quando o documento já existe no Firestore (usado para detetar remoções remotas). */
  val remoteKnown: Boolean,
  val payload: ByteArray,
) {
  override fun equals(other: Any?): Boolean =
    other is RecordEntity && other.ownerId == ownerId && other.kind == kind && other.id == id &&
      other.updatedAt == updatedAt && other.payload.contentEquals(payload)

  override fun hashCode(): Int = (ownerId + kind + id).hashCode() * 31 + updatedAt.hashCode()
}

/** Fila de alterações locais por enviar para a nuvem (padrão outbox). */
@Entity(tableName = "outbox", indices = [Index(value = ["ownerId", "kind", "recordId"])])
data class OutboxEntity(
  @PrimaryKey(autoGenerate = true) val seq: Long = 0,
  val ownerId: String,
  val kind: String,
  val recordId: String,
  /** "UPSERT" ou "DELETE". */
  val op: String,
  val createdAt: Long,
  val attempts: Int = 0,
  val lastError: String? = null,
)

@Dao
interface RecordDao {
  @Query("SELECT * FROM records WHERE ownerId = :ownerId AND kind = :kind ORDER BY updatedAt DESC")
  fun observeKind(ownerId: String, kind: String): Flow<List<RecordEntity>>

  @Query("SELECT * FROM records WHERE ownerId = :ownerId AND kind = :kind")
  suspend fun listKind(ownerId: String, kind: String): List<RecordEntity>

  @Query("SELECT * FROM records WHERE ownerId = :ownerId AND kind = :kind AND id = :id LIMIT 1")
  suspend fun get(ownerId: String, kind: String, id: String): RecordEntity?

  @Query("SELECT * FROM records WHERE ownerId = :ownerId AND childId = :childId")
  suspend fun listForChild(ownerId: String, childId: String): List<RecordEntity>

  @Query("SELECT * FROM records WHERE ownerId = :ownerId")
  suspend fun listOwner(ownerId: String): List<RecordEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: RecordEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<RecordEntity>)

  @Query("DELETE FROM records WHERE ownerId = :ownerId AND kind = :kind AND id = :id")
  suspend fun delete(ownerId: String, kind: String, id: String)

  @Query("DELETE FROM records WHERE ownerId = :ownerId")
  suspend fun deleteOwner(ownerId: String)

  @Query("DELETE FROM records")
  suspend fun deleteAll()

  @Insert
  suspend fun enqueue(op: OutboxEntity): Long

  @Query("SELECT * FROM outbox WHERE ownerId = :ownerId ORDER BY seq ASC LIMIT :limit")
  suspend fun pendingOps(ownerId: String, limit: Int = 200): List<OutboxEntity>

  @Query("SELECT COUNT(*) FROM outbox WHERE ownerId = :ownerId")
  fun observePendingCount(ownerId: String): Flow<Int>

  @Query("SELECT COUNT(*) FROM outbox WHERE ownerId = :ownerId AND kind = :kind AND recordId = :recordId")
  suspend fun pendingFor(ownerId: String, kind: String, recordId: String): Int

  @Query("DELETE FROM outbox WHERE seq = :seq")
  suspend fun removeOp(seq: Long)

  @Query("UPDATE outbox SET attempts = attempts + 1, lastError = :error WHERE seq = :seq")
  suspend fun markFailed(seq: Long, error: String)

  @Query("DELETE FROM outbox WHERE ownerId = :ownerId")
  suspend fun clearOutbox(ownerId: String)

  @Query("DELETE FROM outbox")
  suspend fun clearAllOutbox()

  @Query("UPDATE records SET ownerId = :newOwner WHERE ownerId = :oldOwner")
  suspend fun reassignRecords(oldOwner: String, newOwner: String)

  @Query("UPDATE outbox SET ownerId = :newOwner WHERE ownerId = :oldOwner")
  suspend fun reassignOutbox(oldOwner: String, newOwner: String)

  @Transaction
  suspend fun adoptLocalData(oldOwner: String, newOwner: String) {
    reassignRecords(oldOwner, newOwner)
    reassignOutbox(oldOwner, newOwner)
  }
}

@Database(entities = [RecordEntity::class, OutboxEntity::class], version = 1, exportSchema = true)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun recordDao(): RecordDao

  companion object {
    const val FILE_NAME = "crianca_saude_v2.db"
  }
}

@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
  override fun initialize(): AppDatabase
}
