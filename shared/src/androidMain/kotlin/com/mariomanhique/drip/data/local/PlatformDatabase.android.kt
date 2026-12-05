package com.mariomanhique.drip.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import org.koin.core.scope.Scope

actual fun platformDatabaseBuilder(scope: Scope): RoomDatabase.Builder<DripDatabase> {
    val context = scope.get<Context>()
    return Room.databaseBuilder<DripDatabase>(context, context.getDatabasePath("drip.db").absolutePath)
}
