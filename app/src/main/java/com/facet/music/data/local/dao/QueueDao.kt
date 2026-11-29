package com.facet.music.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.facet.music.data.local.entity.QueueEntity
import com.facet.music.data.local.entity.QueueMetaEntity

@Dao
interface QueueDao {

    @Query("SELECT * FROM queue ORDER BY position ASC")
    suspend fun getAll(): List<QueueEntity>

    @Query("DELETE FROM queue")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<QueueEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMeta(meta: QueueMetaEntity)

    @Query("SELECT * FROM queue_meta WHERE id = 1")
    suspend fun getMeta(): QueueMetaEntity?

    @Query("DELETE FROM queue_meta")
    suspend fun clearMeta()

    @Transaction
    suspend fun replaceAll(items: List<QueueEntity>) {
        clear()
        insertAll(items)
    }

    @Transaction
    suspend fun replaceAllWithMeta(
        items: List<QueueEntity>,
        currentIndex: Int,
        positionMs: Long,
    ) {
        clear()
        insertAll(items)
        putMeta(QueueMetaEntity(currentIndex = currentIndex, positionMs = positionMs))
    }

    @Transaction
    suspend fun clearAll() {
        clear()
        clearMeta()
    }
}
