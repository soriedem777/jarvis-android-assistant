package com.stark.jarvis.core.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM jarvis_memories ORDER BY createdAt DESC") fun getAllMemories(): Flow<List<MemoryEntity>>
    @Query("SELECT * FROM jarvis_memories ORDER BY createdAt DESC LIMIT :limit") suspend fun getRecentMemories(limit: Int): List<MemoryEntity>
    @Query("SELECT * FROM jarvis_memories WHERE category = :category ORDER BY createdAt DESC") suspend fun getByCategory(category: String): List<MemoryEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertMemory(memory: MemoryEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertMemories(memories: List<MemoryEntity>)
    @Delete suspend fun deleteMemory(memory: MemoryEntity)
    @Query("DELETE FROM jarvis_memories WHERE id = :id") suspend fun deleteById(id: String)
    @Query("DELETE FROM jarvis_memories") suspend fun deleteAll()
}
