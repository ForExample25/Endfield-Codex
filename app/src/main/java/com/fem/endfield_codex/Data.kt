package com.fem.endfield_codex

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray

@Entity(tableName = "operators")
data class Operator(
    @PrimaryKey val id: String, val name: String, val rarity: Int, val role: String,
    val element: String, val weapon: String, val overview: String, val combat: String,
    val build: String, val team: String, val teamNote: String, val imageDir: String,
    val version: String, val sourceUrl: String, val verified: String,
    val overviewFa: String, val combatFa: String, val buildFa: String, val teamNoteFa: String
)

@Entity(tableName = "entries")
data class Entry(
    @PrimaryKey val id: String, val kind: String, val title: String, val titleFa: String,
    val category: String, val categoryFa: String, val minutes: Int, val body: String, val bodyFa: String,
    val ops: String, val image: String, val version: String, val sourceUrl: String, val verified: String
)

@Dao interface EntryDao {
    @Query("SELECT * FROM entries ORDER BY title") fun all(): Flow<List<Entry>>
    @Upsert suspend fun upsert(items: List<Entry>)
}

@Dao interface OperatorDao {
    @Query("SELECT * FROM operators ORDER BY rarity DESC, name") fun all(): Flow<List<Operator>>
    @Upsert suspend fun upsert(items: List<Operator>)
}

@Database(
    entities = [
        Operator::class, Entry::class,
        NewsEntity::class, VideoEntity::class, GalleryEntity::class,
        SourceStatusEntity::class, SyncMetaEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class Db : RoomDatabase() {
    abstract fun operators(): OperatorDao
    abstract fun entries(): EntryDao
    abstract fun news(): NewsDao
    abstract fun videos(): VideoDao
    abstract fun gallery(): GalleryDao
    abstract fun sources(): SourceStatusDao
    abstract fun syncMeta(): SyncMetaDao

    companion object {
        @Volatile private var instance: Db? = null

        /** Single app-wide Room instance shared by the catalog, media and online-content layers. */
        fun get(context: Context): Db = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, Db::class.java, "endfield.db")
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}

class Repository(private val app: Application) {
    private val db = Db.get(app)
    private val dao = db.operators()
    val entries = db.entries().all()
    val operators = dao.all()
    suspend fun seed() {
        val a = JSONArray(app.assets.open("data/operators.json").bufferedReader().use { it.readText() })
        dao.upsert(List(a.length()) { i ->
            val o = a.getJSONObject(i)
            fun s(k: String) = o.getString(k)
            Operator(s("id"), s("name"), o.getInt("rarity"), s("role"), s("element"), s("weapon"),
                s("overview"), s("combat"), s("build"), s("team"), s("teamNote"), s("imageDir"),
                s("version"), s("sourceUrl"), s("verified"), s("overviewFa"), s("combatFa"), s("buildFa"), s("teamNoteFa"))
        })
        val c = JSONArray(app.assets.open("data/content.json").bufferedReader().use { it.readText() })
        db.entries().upsert(List(c.length()) { i ->
            val o = c.getJSONObject(i)
            fun s(k: String) = o.getString(k)
            Entry(s("id"), s("kind"), s("title"), s("titleFa"), s("category"), s("categoryFa"), o.getInt("minutes"),
                s("body"), s("bodyFa"), s("ops"), s("image"), s("version"), s("sourceUrl"), s("verified"))
        })
    }
}

class OperatorsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    val error = MutableStateFlow<String?>(null)
    val catalog = MutableStateFlow<Catalog?>(null)
    val operators = repo.operators.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val entries = repo.entries.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repo.seed() }.onFailure { error.value = it.message ?: "Unknown error" }
            runCatching { Catalog.load(getApplication()) }
                .onSuccess { catalog.value = it }
                .onFailure { error.value = it.message ?: "Unknown catalog error" }
        }
    }
}
