package doug.financetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import doug.financetracker.data.local.entity.SyncTombstoneEntity

@Dao
interface SyncTombstoneDao {
    @Query("SELECT EXISTS(SELECT 1 FROM sync_tombstones WHERE tableName = :table AND remoteId = :remoteId)")
    suspend fun contains(table: String, remoteId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tombstone: SyncTombstoneEntity): Long

    @Query("SELECT * FROM sync_tombstones ORDER BY createdAt ASC")
    suspend fun getAll(): List<SyncTombstoneEntity>

    @Query("DELETE FROM sync_tombstones WHERE id = :id")
    suspend fun delete(id: Long)
}
