package com.mariomanhique.drip.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import org.koin.core.scope.Scope
import platform.Foundation.NSHomeDirectory

actual fun platformDatabaseBuilder(scope: Scope): RoomDatabase.Builder<DripDatabase> =
    Room.databaseBuilder<DripDatabase>(NSHomeDirectory() + "/Documents/drip.db")
