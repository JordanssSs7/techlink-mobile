package com.techlink.tecsup.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Un cambio hecho sin internet que se enviará al servidor cuando vuelva la conexión. */
data class CambioPendiente(val id: Long, val tipo: String, val dato: String)

// HU-42: almacenamiento local en el celular (SQLite). Guarda las últimas consultas para mostrarlas sin internet
// y la cola de cambios pendientes por sincronizar.
class CacheLocal(contexto: Context) : SQLiteOpenHelper(contexto, "techlink_cache.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE cache (clave TEXT PRIMARY KEY, json TEXT NOT NULL, guardado INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE pendientes (id INTEGER PRIMARY KEY AUTOINCREMENT, tipo TEXT NOT NULL, dato TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, anterior: Int, nueva: Int) {
        db.execSQL("DROP TABLE IF EXISTS cache")
        db.execSQL("DROP TABLE IF EXISTS pendientes")
        onCreate(db)
    }

    suspend fun guardar(clave: String, json: String) = withContext(Dispatchers.IO) {
        val valores = ContentValues().apply {
            put("clave", clave)
            put("json", json)
            put("guardado", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("cache", null, valores, SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun leer(clave: String): String? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT json FROM cache WHERE clave = ?", arrayOf(clave)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    suspend fun agregarPendiente(tipo: String, dato: String) = withContext(Dispatchers.IO) {
        writableDatabase.insert("pendientes", null, ContentValues().apply { put("tipo", tipo); put("dato", dato) })
    }

    suspend fun pendientes(tipo: String): List<CambioPendiente> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT id, tipo, dato FROM pendientes WHERE tipo = ? ORDER BY id", arrayOf(tipo)).use { c ->
            buildList { while (c.moveToNext()) add(CambioPendiente(c.getLong(0), c.getString(1), c.getString(2))) }
        }
    }

    suspend fun quitarPendiente(id: Long) = withContext(Dispatchers.IO) {
        writableDatabase.delete("pendientes", "id = ?", arrayOf(id.toString()))
    }

    suspend fun borrarTodo() = withContext(Dispatchers.IO) {
        writableDatabase.execSQL("DELETE FROM cache")
        writableDatabase.execSQL("DELETE FROM pendientes")
    }
}
