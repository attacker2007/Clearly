package com.clearly.studio

import android.app.Application
import com.clearly.studio.di.AppContainer

class ClearlyApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
