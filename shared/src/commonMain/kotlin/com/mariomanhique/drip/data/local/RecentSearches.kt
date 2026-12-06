package com.mariomanhique.drip.data.local

import kotlinx.coroutines.flow.Flow

/** Profiles recently opened from search, newest first, per account. */
class RecentSearches(private val dao: RecentSearchDao) {
    fun observe(uid: String): Flow<List<String>> = dao.observe(uid, LIMIT)
    suspend fun add(uid: String, userId: String, nowMs: Long) = dao.upsert(RecentSearchEntity(uid, userId, nowMs))
    suspend fun remove(uid: String, userId: String) = dao.delete(uid, userId)
    suspend fun clear(uid: String) = dao.clear(uid)

    private companion object { const val LIMIT = 10 }
}
