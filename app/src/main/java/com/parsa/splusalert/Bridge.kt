package com.parsa.splusalert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val DEFAULT_REPLY = "پیام دریافت شد 📩 در حال انتقال شما به صفحه چت 🚀"

/** پل بین پایتون و اندروید: پایتون وقتی پیام رسید onMessage رو صدا می‌زنه */
object Bridge {
    lateinit var app: Context
    private var lastOpen = 0L

    @JvmStatic
    fun log(msg: String) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        app.getSharedPreferences("cfg", Context.MODE_PRIVATE).edit().putString("log", "$t  $msg").apply()
    }

    @JvmStatic
    fun onMessage(text: String) {
        val c = app
        Alerts.alert(c, text)
        val sp = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (sp.getBoolean("autoOpen", true) && now - lastOpen > 8000) {
            lastOpen = now
            try {
                c.startActivity(
                    Intent(c, OpenChatActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                )
            } catch (e: Exception) {
                log("باز کردن چت ناموفق بود: " + e.message)
            }
        }
        log("پیام رسید، جواب رفت، چت در حال باز شدن")
    }
}

object Alerts {
    private const val CH = "splus_msg"

    fun alert(ctx: Context, text: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH) == null) {
            val ch = NotificationChannel(CH, "پیام مخاطب مهم", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(true)
            ch.vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            nm.createNotificationChannel(ch)
        }
        val pi = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, OpenChatActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("پیام جدید 📩")
            .setContentText(if (text.isBlank()) "مخاطب مهم پیام داد" else text.take(100))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_SOUND)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            nm.notify(7001, n)
        } catch (e: SecurityException) {
        }
        try {
            val v = ctx.getSystemService(Vibrator::class.java)
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 400), -1))
        } catch (e: Exception) {
        }
    }
}

/** باز کردن مستقیم صفحه‌ی چت توی برنامه‌ی سروش */
object Chat {
    val CANDIDATES = listOf("tg://user?id={id}", "tg://openmessage?user_id={id}", "splus://user?id={id}")

    private fun cfg(c: Context, k: String, d: String) =
        (c.getSharedPreferences("cfg", Context.MODE_PRIVATE).getString(k, d) ?: d).trim()

    private fun uris(c: Context): List<String> {
        val custom = cfg(c, "link", "")
        return if (custom.isNotEmpty()) listOf(custom) else CANDIDATES
    }

    private fun intentFor(c: Context, u: String): Intent {
        val id = cfg(c, "uid", "71354386")
        return Intent(Intent.ACTION_VIEW, Uri.parse(u.replace("{id}", id)))
            .setPackage(cfg(c, "pkg", "mobi.mmdt.ottplus"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** لینک‌هایی که برنامه‌ی سروش می‌شناسه */
    fun resolvable(c: Context): List<String> =
        uris(c).filter { intentFor(c, it).resolveActivity(c.packageManager) != null }

    fun open(c: Context): String {
        for (u in uris(c)) {
            val i = intentFor(c, u)
            if (i.resolveActivity(c.packageManager) != null) {
                try {
                    c.startActivity(i)
                    return "چت باز شد"
                } catch (e: Exception) {
                }
            }
        }
        val l = c.packageManager.getLaunchIntentForPackage(cfg(c, "pkg", "mobi.mmdt.ottplus"))
        if (l != null) {
            l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(l)
            return "لینک مستقیم چت جواب نداد؛ فقط خود سروش باز شد"
        }
        return "برنامه‌ی سروش پیدا نشد"
    }
}
