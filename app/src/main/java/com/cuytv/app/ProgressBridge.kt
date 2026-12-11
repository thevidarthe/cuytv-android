package com.cuytv.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Puente entre JavaScript (plugin) y SQLite local para progreso de usuario */
internal class ProgressBridge(private val context: Context) {
    private val helper = CuyRepository(context)

    fun saveProgress(itemId: String, positionMs: Long): Map<String, Any?> {
        helper.savePosition(itemId, positionMs)
        return mapOf("success" to true, "progress" to positionMs)
    }

    fun getProgress(itemId: String): Map<String, Any?> {
        val db = helper.readableDatabase
        return db.query(
            "progress", arrayOf("progress_percent", "updated_at"),
            "id = ?", arrayOf(itemId), null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                mapOf(
                    "success" to true,
                    "progress" to cursor.getLong(cursor.getColumnIndexOrThrow("progress_percent")),
                    "updated_at" to cursor.getLong(cursor.getColumnIndexOrThrow("updated_at"))
                )
            } else {
                mapOf("success" to false, "progress" to 0L)
            }
        }
    }

    fun syncAll(): Map<String, Any?> {
        return mapOf("success" to true, "synced" to 0)
    }
}
