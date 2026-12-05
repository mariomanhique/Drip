package com.mariomanhique.drip.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import org.koin.core.scope.Scope

/** Platform-specific Room builder (Android needs a Context, iOS a file path). */
expect fun platformDatabaseBuilder(scope: Scope): RoomDatabase.Builder<DripDatabase>

fun buildDripDatabase(builder: RoomDatabase.Builder<DripDatabase>): DripDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()

/**
 * Offline copy of the last server snapshots. [RemoteDripRepository] writes every snapshot here and
 * hydrates from it on launch, so the app shows data with no network.
 */
interface LocalCache {
    suspend fun load(uid: String): Map<String, String>
    suspend fun save(uid: String, collection: String, json: String)
    suspend fun clear(uid: String)
}

class RoomLocalCache(private val dao: SnapshotDao) : LocalCache {
    override suspend fun load(uid: String): Map<String, String> =
        dao.forUser("$uid:").associate { it.key.removePrefix("$uid:") to it.json }

    override suspend fun save(uid: String, collection: String, json: String) =
        dao.upsert(SnapshotEntity("$uid:$collection", json))

    override suspend fun clear(uid: String) = dao.clearUser("$uid:")
}

object NoCache : LocalCache {
    override suspend fun load(uid: String) = emptyMap<String, String>()
    override suspend fun save(uid: String, collection: String, json: String) {}
    override suspend fun clear(uid: String) {}
}
