package com.parsa.splusalert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.File

class WatchService : Service() {
    private var wl: PowerManager.WakeLock? = null

    @Volatile
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("splus_fg", "سرویس پس‌زمینه", NotificationManager.IMPORTANCE_MIN))
        val n = NotificationCompat.Builder(this, "splus_fg")
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("سلف‌بات فعاله")
            .setContentText("منتظر پیام مخاطب مهم...")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        if (wl == null) {
            wl = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "splus:watch")
            wl?.acquire()
        }
        if (!running) {
            running = true
            val sp = getSharedPreferences("cfg", Context.MODE_PRIVATE)
            val uid = (sp.getString("uid", "71354386") ?: "").trim().toLongOrNull() ?: 0L
            val reply = sp.getString("reply", DEFAULT_REPLY) ?: DEFAULT_REPLY
            Thread {
                var ok = false
                while (running && !ok) {
                    try {
                        Py.mod().callAttr("start_watch", filesDir.path, uid, reply)
                        ok = true
                        Bridge.log("سلف‌بات فعال شد و منتظر پیامه")
                    } catch (e: Exception) {
                        Bridge.log("خطا (۱۵ ثانیه‌ی دیگه دوباره): " + e.message)
                        try {
                            Thread.sleep(15000)
                        } catch (x: InterruptedException) {
                        }
                    }
                }
            }.start()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        Thread {
            try {
                Py.mod().callAttr("stop_watch")
            } catch (e: Exception) {
            }
        }.start()
        try {
            wl?.release()
        } catch (e: Exception) {
        }
        super.onDestroy()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val sp = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val hasSession = File(c.filesDir, "session.txt").exists()
        if (sp.getBoolean("enabled", false) && hasSession) {
            ContextCompat.startForegroundService(c, Intent(c, WatchService::class.java))
        }
    }
}
