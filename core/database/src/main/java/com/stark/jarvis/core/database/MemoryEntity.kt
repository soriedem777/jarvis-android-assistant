package com.stark.jarvis.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "jarvis_memories")
data class MemoryEntity(
    @PrimaryKey
    val id: String,
    val category: String,
    val title: String,
    val content: String,
    val createdAt: Long,
    val confidence: Float
)
