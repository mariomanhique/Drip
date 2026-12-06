package com.mariomanhique.drip.data.local

import androidx.room.AutoMigration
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

/** A profile the user opened from search, scoped per signed-in account. */
@Entity(tableName = "recent_searches", primaryKeys = ["uid", "userId"])
data class RecentSearchEntity(
    val uid: String,
    val userId: String,
    val searchedAt: Long,
)

@Dao
interface RecentSearchDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RecentSearchEntity)

    @Query("SELECT userId FROM recent_searches WHERE uid = :uid ORDER BY searchedAt DESC LIMIT :limit")
    fun observe(uid: String, limit: Int): kotlinx.coroutines.flow.Flow<List<String>>

    @Query("DELETE FROM recent_searches WHERE uid = :uid AND userId = :userId")
    suspend fun delete(uid: String, userId: String)

    @Query("DELETE FROM recent_searches WHERE uid = :uid")
    suspend fun clear(uid: String)
}

@Database(
    entities = [SnapshotEntity::class, RecentSearchEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@ConstructedBy(DripDatabaseConstructor::class)
abstract class DripDatabase : RoomDatabase() {
    abstract fun snapshotDao(): SnapshotDao
    abstract fun recentSearchDao(): RecentSearchDao
}

@Suppress("KotlinNoActualForExpect")
expect object DripDatabaseConstructor : RoomDatabaseConstructor<DripDatabase> {
    override fun initialize(): DripDatabase
}
