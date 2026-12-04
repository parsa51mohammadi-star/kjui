package com.parsa.splusalert

import android.app.Application
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Bridge.app = applicationContext
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }
    }
}

object Py {
    fun mod() = Python.getInstance().getModule("bot")
}
