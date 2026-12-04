package com.parsa.splusalert

import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle

/**
 * صفحه‌ی نامرئی: روی صفحه‌ی قفل نشون داده می‌شه، صفحه رو روشن می‌کنه،
 * و به‌محض باز شدن قفل (رمز / اثر انگشت) مستقیم چت سروش رو باز می‌کنه.
 */
class OpenChatActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        val km = getSystemService(KeyguardManager::class.java)
        if (!km.isKeyguardLocked) {
            Bridge.log(Chat.open(applicationContext))
            finish()
            return
        }
        km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                Bridge.log(Chat.open(applicationContext))
                finish()
            }

            override fun onDismissCancelled() {
                finish()
            }

            override fun onDismissError() {
                finish()
            }
        })
    }
}
