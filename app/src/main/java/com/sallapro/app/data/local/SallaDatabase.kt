package com.sallapro.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sallapro.app.data.model.ActivityLogEntity
import com.sallapro.app.data.model.ListInvitationEntity
import com.sallapro.app.data.model.ListMemberEntity
import com.sallapro.app.data.model.PantryItemEntity
import com.sallapro.app.data.model.ShoppingItemEntity
import com.sallapro.app.data.model.ShoppingListEntity
import com.sallapro.app.data.model.UserEntity

@Database(
    entities = [
        UserEntity::class,
        ShoppingListEntity::class,
        ListMemberEntity::class,
        ListInvitationEntity::class,
        ShoppingItemEntity::class,
        PantryItemEntity::class,
        ActivityLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SallaDatabase : RoomDatabase() {
    abstract fun sallaDao(): SallaDao

    companion object {
        @Volatile
        private var INSTANCE: SallaDatabase? = null

        fun getInstance(context: Context): SallaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SallaDatabase::class.java,
                    "sallapro_offline_first.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
