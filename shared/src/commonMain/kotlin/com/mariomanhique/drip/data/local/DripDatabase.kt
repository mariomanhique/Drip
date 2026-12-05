package com.mariomanhique.drip.data.local

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor

/** Last server snapshot of one listened collection, keyed `"<uid>:<collection>"`. */
@Entity(tableName = "snapshots")
data class SnapshotEntity(
    @PrimaryKey val key: String,
    val json: String,
)

@Dao
interface SnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: SnapshotEntity)

    @Query("SELECT * FROM snapshots WHERE `key` LIKE :prefix || '%'")
    suspend fun forUser(prefix: String): List<SnapshotEntity>

    @Query("DELETE FROM snapshots WHERE `key` LIKE :prefix || '%'")
    suspend fun clearUser(prefix: String)
}

@Database(entities = [SnapshotEntity::class], version = 1, exportSchema = true)
@ConstructedBy(DripDatabaseConstructor::class)
abstract class DripDatabase : RoomDatabase() {
    abstract fun snapshotDao(): SnapshotDao
}

@Suppress("KotlinNoActualForExpect")
expect object DripDatabaseConstructor : RoomDatabaseConstructor<DripDatabase> {
    override fun initialize(): DripDatabase
}
