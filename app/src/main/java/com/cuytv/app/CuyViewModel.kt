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
import org.json.JSONArray
import org.json.JSONObject

data class Film(
    val id: String,
    val title: String,
    val genre: String,
    val year: Int,
    val overview: String,
    val url: String,
    val artwork: Int,
    val live: Boolean = false,
    val radio: Boolean = false,
    val audio: Boolean = false,
    val pluginId: String = ""
)

data class FilmState(val favorite: Boolean = false, val position: Long = 0)

data class UserIdentity(
    val type: String,
    val userId: String?,
    val telegramId: String?,
    val telegramUsername: String?,
    val isAuthenticated: Boolean
)

class CuyViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = CuyRepository(app)
    private val prefs = app.getSharedPreferences("cuytv_identity", Context.MODE_PRIVATE)
    private val telegram = TelegramAuth(app)
    private fun localIdentity() = UserIdentity(
        prefs.getString("identity_type", "anonymous") ?: "anonymous", prefs.getString("user_id", null),
        prefs.getString("telegram_id", null), prefs.getString("telegram_username", null),
        prefs.getBoolean("authenticated", false)
    )
    private val mutableIdentity = MutableStateFlow(localIdentity())
    val identity = mutableIdentity.asStateFlow()

    fun registerAnonymous() {
        if (mutableIdentity.value.userId != null) return
        prefs.edit().putString("user_id", "anon_" + java.util.UUID.randomUUID()).apply()
        mutableIdentity.value = localIdentity()
    }

    fun logout() {
        prefs.edit().clear().apply()
        telegram.clearLinkedTelegram()
        mutableIdentity.value = localIdentity()
    }

    fun generateTelegramCode(id: String, username: String?): String {
        telegram.cleanupExpiredCodes()
        return telegram.generateVerificationCode(id, username)
    }

    private val pluginManager = PluginManager(app)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val databaseDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val mutableCatalog = MutableStateFlow<List<Film>>(emptyList())
    val catalog = mutableCatalog.asStateFlow()

    private val mutableLibrary = MutableStateFlow<Map<String, FilmState>>(emptyMap())
    val library = mutableLibrary.asStateFlow()

    private val mutablePlugins = MutableStateFlow<List<PluginInfo>>(emptyList())
    val plugins = mutablePlugins.asStateFlow()

    init {
        viewModelScope.launch(databaseDispatcher) { pluginManager.initialize() }
        refreshPlugins()
        refreshCatalog()
        viewModelScope.launch(databaseDispatcher) { mutableLibrary.value = repository.library() }
    }

    fun refreshPlugins() = viewModelScope.launch(databaseDispatcher) {
        mutablePlugins.value = pluginManager.getAllPlugins().map { it.info }
    }

    fun refreshCatalog() = viewModelScope.launch(databaseDispatcher) {
        val films = mutableListOf<Film>()
        for (plugin in pluginManager.getAllPlugins()) {
            val result = pluginManager.callDoor(plugin.id, "home.getRows")
            if (result.success && result.data is JSONObject) {
                val rows = (result.data as JSONObject).optJSONArray("rows")
                if (rows != null) {
                    for (i in 0 until rows.length()) {
                        val row = rows.getJSONObject(i)
                        val rowItems = row.optJSONArray("items")
                        if (rowItems != null) {
                            for (j in 0 until rowItems.length()) {
                                val item = rowItems.getJSONObject(j)
                                films.add(decodeFilm(item, plugin.id))
                            }
                        }
                    }
                }
            }
        }
        mutableCatalog.value = films
    }

    fun search(query: String): List<Film> {
        val results = mutableListOf<Film>()
        for (plugin in pluginManager.getAllPlugins()) {
            val result = pluginManager.callDoor(plugin.id, "catalog.search", mapOf("query" to query))
            if (result.success && result.data is JSONArray) {
                val array = result.data as JSONArray
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    results.add(decodeFilm(item, plugin.id))
                }
            }
        }
        return results
    }

    fun toggleFavorite(id: String) = viewModelScope.launch(databaseDispatcher) {
        repository.toggleFavorite(id)
        mutableLibrary.value = repository.library()
    }

    fun savePosition(id: String, position: Long) = viewModelScope.launch(databaseDispatcher) {
        repository.savePosition(id, position)
        mutableLibrary.value = repository.library()
    }

    private fun decodeFilm(item: JSONObject, pluginId: String): Film {
        return Film(
            id = item.optString("id", ""),
            title = item.optString("title", ""),
            genre = item.optString("genre", ""),
            year = item.optInt("year", 0),
            overview = item.optString("overview", ""),
            url = item.optString("videoUrl", item.optString("url", "")),
            artwork = R.drawable.cuy_logo,
            live = item.optString("kind", "") == "live",
            radio = false,
            audio = false,
            pluginId = pluginId
        )
    }

}

internal class CuyRepository(context: Context) : SQLiteOpenHelper(context, "cuy-library.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS progress (id TEXT PRIMARY KEY, progress_percent INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL DEFAULT 0)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS library (id TEXT PRIMARY KEY, favorite INTEGER NOT NULL DEFAULT 0, " +
                "position INTEGER NOT NULL DEFAULT 0)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = onCreate(db)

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
        db.execSQL("INSERT OR REPLACE INTO progress (id, progress_percent, updated_at) VALUES (?, ?, ?)", arrayOf(id, position, System.currentTimeMillis()))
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
