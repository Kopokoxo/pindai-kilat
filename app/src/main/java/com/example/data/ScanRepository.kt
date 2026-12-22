package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class ScanRepository(
    private val context: Context,
    private val scanDao: ScanDao,
) {
    val allScans: Flow<List<ScanRecord>> = scanDao.observeAll()

    suspend fun insert(record: ScanRecord): Long = scanDao.insert(record)

    suspend fun updateNote(id: Long, note: String) = scanDao.updateNote(id, note)

    suspend fun updateFavorite(id: Long, isFavorite: Boolean) = scanDao.updateFavorite(id, isFavorite)

    suspend fun deleteById(id: Long) = scanDao.deleteById(id)

    suspend fun deleteByIds(ids: List<Long>) = scanDao.deleteByIds(ids)

    suspend fun deleteAll() = scanDao.deleteAll()

    fun getDatabaseSizeBytes(): Long {
        val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
        val walFile = context.getDatabasePath("${AppDatabase.DB_NAME}-wal")
        val shmFile = context.getDatabasePath("${AppDatabase.DB_NAME}-shm")
        var total = 0L
        if (dbFile.exists()) total += dbFile.length()
        if (walFile.exists()) total += walFile.length()
        if (shmFile.exists()) total += shmFile.length()
        return total
    }
}
