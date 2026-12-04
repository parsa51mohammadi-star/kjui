package com.parsa.splusalert

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import java.io.File

class MainActivity : Activity() {
    private lateinit var sp: SharedPreferences
    private lateinit var root: LinearLayout
    private var pad = 0
    private var status: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sp = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        pad = (16 * resources.displayMetrics.density).toInt()
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad * 2, pad, pad)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
        if (!sp.getBoolean("seenGuide", false)) showGuide() else route()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    // ---------- ابزارهای ساخت صفحه ----------
    private fun clear() {
        root.removeAllViews()
        status = null
    }

    private fun tv(t: String, size: Float = 15f): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size
        v.setPadding(0, pad / 2, 0, pad / 4)
        root.addView(v)
        return v
    }

    private fun field(hint: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT, onChange: ((String) -> Unit)? = null): EditText {
        val e = EditText(this)
        e.hint = hint
        e.inputType = type
        e.setText(value)
        if (onChange != null) e.doAfterTextChanged { onChange(it?.toString() ?: "") }
        root.addView(e)
        return e
    }

    private fun prefField(key: String, hint: String, def: String) {
        field(hint, sp.getString(key, def) ?: def) { sp.edit().putString(key, it).apply() }
    }

    private fun btn(t: String, onClick: () -> Unit) {
        val b = Button(this)
        b.text = t
        b.setOnClickListener { onClick() }
        root.addView(b)
    }

    private fun footer() {
        val v = tv("ساخته شده توسط پارسا", 12f)
        v.gravity = android.view.Gravity.CENTER
        v.setPadding(0, pad * 2, 0, pad)
    }

    private fun bg(work: () -> Unit, fail: (String) -> Unit) {
        Thread {
            try {
                work()
            } catch (e: Exception) {
                runOnUiThread { fail(e.message ?: "خطای نامشخص") }
            }
        }.start()
    }

    private fun hasSession() = File(filesDir, "session.txt").let { it.exists() && it.length() > 0 }

    private fun route() {
        if (hasSession()) showPanel() else showLogin()
    }

    // ---------- صفحه‌ی ۱: راهنما ----------
    private fun showGuide() {
        clear()
        tv("راهنما", 24f)
        tv(
            "این برنامه مثل یه سلف‌بات با حساب خودت توی سروش وارد می‌شه و همیشه، حتی وقتی برنامه بسته‌ست، " +
                    "پیام‌های یه ایدی عددی مشخص رو زیر نظر داره.\n\n" +
                    "وقتی اون کاربر پیام بده:\n" +
                    "۱) فوری بهش جواب خودکار می‌ده\n" +
                    "۲) برات اعلان و ویبره می‌زنه\n" +
                    "۳) خودش بدون پرسیدن سروش رو باز می‌کنه و می‌بره تو صفحه‌ی چتش. اگه گوشی قفل باشه، صفحه روشن می‌شه و " +
                    "بعد از باز کردن قفل (رمز یا اثر انگشت) مستقیم میره تو همون چت.\n\n" +
                    "مراحل کار:\n" +
                    "• با شماره و کد سروش وارد شو\n" +
                    "• ایدی عددی و متن جواب رو تنظیم کن\n" +
                    "• اجازه‌ها رو بده (مخصوصاً «نمایش روی برنامه‌های دیگر»، که برای باز شدن خودکار سروش لازمه)\n" +
                    "• کلید «سلف‌بات روشن» رو بزن"
        )
        btn("ادامه") {
            sp.edit().putBoolean("seenGuide", true).apply()
            route()
        }
        footer()
    }

    // ---------- صفحه‌ی ۲: ورود ----------
    private fun showLogin() {
        clear()
        tv("ورود به سروش", 22f)
        val phone = field("شماره با کد کشور، مثل +98912xxxxxxx", "", InputType.TYPE_CLASS_PHONE)
        val msg = tv("")
        btn("ارسال کد") {
            val p = phone.text.toString().trim()
            msg.text = "در حال ارسال کد..."
            bg({
                Py.mod().callAttr("begin_login", filesDir.path, p)
                runOnUiThread { msg.text = "کد برات تو سروش اومد؛ پایین وارد کن." }
            }, { msg.text = "خطا: $it" })
        }
        val code = field("کدی که سروش فرستاد", "", InputType.TYPE_CLASS_NUMBER)
        val pass = field("رمز دومرحله‌ای (اگه داری)", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        btn("ورود") {
            val p = phone.text.toString().trim()
            msg.text = "در حال ورود..."
            bg({
                Py.mod().callAttr("finish_login", filesDir.path, p, code.text.toString().trim(), pass.text.toString())
                runOnUiThread { showPanel() }
            }, { msg.text = "خطا: $it" })
        }
        footer()
    }

    // ---------- صفحه‌ی ۳: پنل ----------
    private fun showPanel() {
        clear()
        tv("سلف‌بات سروش", 22f)
        status = tv("")

        val sw = Switch(this)
        sw.text = "سلف‌بات روشن"
        sw.isChecked = sp.getBoolean("enabled", false)
        sw.setPadding(0, pad / 2, 0, pad / 2)
        sw.setOnCheckedChangeListener { _, on ->
            sp.edit().putBoolean("enabled", on).apply()
            if (on) startWatch() else stopService(Intent(this, WatchService::class.java))
            refreshStatus()
        }
        root.addView(sw)
        if (sw.isChecked) startWatch()

        tv("تنظیمات", 18f)
        prefField("uid", "ایدی عددی کاربر", "71354386")
        prefField("reply", "متن جواب خودکار", DEFAULT_REPLY)
        prefField("pkg", "نام پکیج سروش", "mobi.mmdt.ottplus")
        prefField("link", "لینک چت (اختیاری؛ خالی = خودکار، می‌تونی {id} بذاری)", "")
        val s = Switch(this)
        s.text = "باز کردن خودکار صفحه‌ی چت"
        s.isChecked = sp.getBoolean("autoOpen", true)
        s.setOnCheckedChangeListener { _, v -> sp.edit().putBoolean("autoOpen", v).apply() }
        root.addView(s)
        tv("بعد از تغییر ایدی یا متن جواب، کلید روشن رو یک‌بار خاموش و روشن کن.", 12f)

        tv("اجازه‌ها", 18f)
        btn("۱) نمایش روی برنامه‌های دیگر (اجباری)") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        btn("۲) بدون محدودیت باتری") {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }
        btn("۳) اجازه‌ی اعلان") {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        tv("تست", 18f)
        btn("تست اعلان + ویبره + باز شدن چت") {
            Thread { Bridge.onMessage("پیام آزمایشی") }.start()
        }
        btn("کدوم لینک‌های چت رو سروش می‌شناسه؟") {
            val r = Chat.resolvable(this)
            tv(if (r.isEmpty()) "هیچ‌کدوم؛ فقط خود سروش باز می‌شه. لینک درست رو بالا بنویس." else "قابل استفاده:\n" + r.joinToString("\n"))
        }
        btn("خروج از حساب") {
            sp.edit().putBoolean("enabled", false).apply()
            stopService(Intent(this, WatchService::class.java))
            bg({
                Py.mod().callAttr("logout", filesDir.path)
                runOnUiThread { showLogin() }
            }, { tv("خطا: $it") })
        }
        footer()
        refreshStatus()
    }

    private fun startWatch() {
        ContextCompat.startForegroundService(this, Intent(this, WatchService::class.java))
    }

    private fun refreshStatus() {
        val st = status ?: return
        val o = Settings.canDrawOverlays(this)
        val b = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        fun m(x: Boolean) = if (x) "✅" else "❌"
        st.text = "وضعیت:\n" + m(sp.getBoolean("enabled", false)) + " سلف‌بات روشن\n" +
                m(o) + " نمایش روی برنامه‌های دیگر\n" + m(b) + " بدون محدودیت باتری\n\nآخرین رویداد:\n" +
                (sp.getString("log", "هنوز چیزی نیومده") ?: "")
    }
}
