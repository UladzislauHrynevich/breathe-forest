package com.uladzislau.breatheforest.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AttemptEntity::class,
        PriceChangeEntity::class,
        SoftRelapseEntity::class,
        DeclinedProposalEntity::class,
        EquivalentItemEntity::class,
        EquivalentPriceEntity::class,
        SentMilestoneEntity::class,
    ],
    version = 1,
    // Schema JSON goes to app/schemas: needed to write migrations once the app is public.
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "breatheforest.db").build()
    }
}
