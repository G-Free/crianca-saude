package ao.gfree.criancasaude

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.room.*
import criancasaude.composeapp.generated.resources.Res
import criancasaude.composeapp.generated.resources.img_bebes_logo
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.LocalCacheSettings
import dev.gitlive.firebase.firestore.firestoreSettings
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.functions.functions
import dev.gitlive.firebase.app
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.painterResource

@Entity(tableName = "records")
data class ProbeEntity(@PrimaryKey val id: String, val payload: ByteArray)

@Dao
interface ProbeDao {
  @Query("SELECT * FROM records") suspend fun all(): List<ProbeEntity>
}

@Database(entities = [ProbeEntity::class], version = 1)
@ConstructedBy(ProbeDbCtor::class)
abstract class ProbeDb : RoomDatabase() { abstract fun dao(): ProbeDao }

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object ProbeDbCtor : RoomDatabaseConstructor<ProbeDb> { override fun initialize(): ProbeDb }

@Serializable
data class ProbeDoc(val id: String, val updatedAt: BaseTimestamp = Timestamp.ServerTimestamp)

fun probeFirestore(): FirebaseFirestore {
  val fs = Firebase.firestore(Firebase.app, "db")
  fs.settings = firestoreSettings { cacheSettings = LocalCacheSettings.Memory.newBuilder().build() }
  Firebase.functions("europe-west1").httpsCallable("x")
  Firebase.auth.currentUser?.uid
  return fs
}

@Composable
fun App() {
  MaterialTheme {
    Image(painterResource(Res.drawable.img_bebes_logo), null)
    Text("probe")
  }
}
