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
    val audio: Boolean = false
)

data class FilmState(val favorite: Boolean = false, val position: Long = 0)

class CuyViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = CuyRepository(app)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val databaseDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val mutableLibrary = MutableStateFlow<Map<String, FilmState>>(emptyMap())
    val library = mutableLibrary.asStateFlow()

    init {
        viewModelScope.launch(databaseDispatcher) { mutableLibrary.value = repository.library() }
    }

    fun toggleFavorite(id: String) = viewModelScope.launch(databaseDispatcher) {
        repository.toggleFavorite(id)
        mutableLibrary.value = repository.library()
    }

    fun savePosition(id: String, position: Long) = viewModelScope.launch(databaseDispatcher) {
        repository.savePosition(id, position)
        mutableLibrary.value = repository.library()
    }
}

private class CuyRepository(context: Context) : SQLiteOpenHelper(context, "cuy-library.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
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
