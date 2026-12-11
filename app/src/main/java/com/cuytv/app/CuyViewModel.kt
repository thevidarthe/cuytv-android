package com.cuytv.app

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class Film(
    val id: String,
    val title: String,
    val genre: String,
    val year: Int,
    val overview: String,
    val url: String,
    val artwork: Int,
    val demo: Boolean = true,
    val live: Boolean = false,
    val radio: Boolean = false,
    val audio: Boolean = false
)

data class FilmState(val favorite: Boolean = false, val position: Long = 0)

data class CatalogState(
    val films: List<Film> = emptyList(),
    val library: Map<String, FilmState> = emptyMap(),
    val loading: Boolean = true,
    val error: Boolean = false
)

class CuyViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = CuyRepository(app)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val databaseDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val mutableCatalog = MutableStateFlow(CatalogState())
    val catalog = mutableCatalog.asStateFlow()

    init {
        refresh()
    }

    fun refresh() = viewModelScope.launch(databaseDispatcher) {
        mutableCatalog.value = CatalogState()
        mutableCatalog.value = try {
            CatalogState(repository.films(), repository.library(), loading = false)
        } catch (_: Exception) {
            CatalogState(loading = false, error = true)
        }
    }

    fun toggleFavorite(id: String) = viewModelScope.launch(databaseDispatcher) {
        repository.toggleFavorite(id)
        mutableCatalog.value = mutableCatalog.value.copy(library = repository.library())
    }

    fun savePosition(id: String, position: Long) = viewModelScope.launch(databaseDispatcher) {
        repository.savePosition(id, position)
        mutableCatalog.value = mutableCatalog.value.copy(library = repository.library())
    }

    suspend fun search(query: String): List<Film> = withContext(databaseDispatcher) {
        repository.search(query)
    }
}

private class CuyRepository(private val context: Context) :
    SQLiteOpenHelper(context, "cuy-library.db", null, 1) {

    private val plugins = PluginManager(context)
    private val covers = mapOf(
            "sintel" to R.drawable.sintel,
            "big-buck-bunny" to R.drawable.bigbuckbunny,
            "tears-of-steel" to R.drawable.tearsofsteel
        )
    fun films() = decodeItems(plugins.home())

    fun search(query: String) = decodeItems(plugins.search(query))

    private fun decodeItems(items: JSONArray): List<Film> =
        List(items.length()) { index ->
            val item = items.getJSONObject(index)
            val id = item.getString("id")
            val source = item.getString("videoUrl")
            require(item.getString("kind") == "movie" && source.matches(Regex("asset:///[a-z]+\\.mp4")))
            Film(id, item.getString("title"), item.getJSONArray("genres").getString(0), item.getInt("year"),
                item.getString("overview"), source, covers.getValue(id))
        }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE library (id TEXT PRIMARY KEY, favorite INTEGER NOT NULL DEFAULT 0, " +
                "position INTEGER NOT NULL DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("No hay migración de biblioteca de $oldVersion a $newVersion")
    }

    fun library(): Map<String, FilmState> = buildMap {
        readableDatabase.query("library", arrayOf("id", "favorite", "position"),
            null, null, null, null, null).use { cursor ->
            while (cursor.moveToNext()) {
                put(cursor.getString(0), FilmState(cursor.getInt(1) != 0, cursor.getLong(2)))
            }
        }
    }

    fun toggleFavorite(id: String) = update(id) { db ->
        db.execSQL("UPDATE library SET favorite = 1 - favorite WHERE id = ?", arrayOf(id))
    }

    fun savePosition(id: String, position: Long) = update(id) { db ->
        db.execSQL("UPDATE library SET position = ? WHERE id = ?", arrayOf(position, id))
    }

    private fun update(id: String, action: (SQLiteDatabase) -> Unit) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply { put("id", id) }
            db.insertWithOnConflict("library", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            action(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
