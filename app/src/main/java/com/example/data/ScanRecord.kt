package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_records")
data class ScanRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawValue: String,
    val format: String,
    val category: String,
    val displayTitle: String,
    val note: String = "",
    val isFavorite: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)
