package com.example.app

import android.app.Application
import com.example.app.di.initKoin
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger

class TemplateApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin {
            // Koin's logging is for development only; release builds stay quiet.
            if (BuildConfig.DEBUG) androidLogger()
            androidContext(this@TemplateApplication)
        }
    }
}
