package com.ruptr.app

import com.ruptr.app.data.DailyReflectionPreferences
import android.app.Application
import com.ruptr.app.data.BlocklistManager
import com.ruptr.app.data.BlocklistRefreshScheduler
import com.ruptr.app.data.RuptrDatabase
import com.ruptr.app.data.RuptrRepository
import com.ruptr.app.services.EveningReflectionScheduler

import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class RuptrApplication : Application() {
    val database: RuptrDatabase by lazy { RuptrDatabase.create(this) }
    val repository: RuptrRepository by lazy {
        RuptrRepository(database) { DailyReflectionPreferences.triggerDays(this) }
    }

    override fun onCreate() {
        super.onCreate()
        // The detector and DNS service load their baseline before they accept traffic. Keeping
        // this work off the application main thread prevents a cold app open from stuttering.
        BlocklistManager.refreshCommunitySources(this)
        BlocklistRefreshScheduler.schedule(this)
        EveningReflectionScheduler.scheduleNext(this)
    }
}
