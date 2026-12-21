package com.sallapro.app

import android.app.Application
import com.sallapro.app.data.cloud.FirebaseSyncManager
import com.sallapro.app.data.local.SallaDatabase
import com.sallapro.app.data.repository.SallaRepository

class SallaProApplication : Application() {
    lateinit var repository: SallaRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = SallaDatabase.getInstance(this)
        val cloud = FirebaseSyncManager(this, database.sallaDao())
        repository = SallaRepository(this, database.sallaDao(), cloud)
    }
}
