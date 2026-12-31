package com.oren.launcher

import android.app.Service
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*

/** Floating pill or notch. Settings live in the "island" preferences. */
class Island : Service() {
    private var view: LinearLayout? = null
    private lateinit var left: TextView
    private lateinit var right: TextView
    private var wide = false
    private val main = Handler(Looper.getMainLooper())
    private val collapse = Runnable { wide = false; apply() }
    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = show(if (i.action == Intent.ACTION_BATTERY_LOW) "Low battery" else "Charging")
    }
    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(android.app.NotificationManager::class.java).createNotificationChannel(android.app.NotificationChannel("island", "Dynamic Island", android.app.NotificationManager.IMPORTANCE_MIN))
        startForeground(1, android.app.Notification.Builder(this, "island").setSmallIcon(R.drawable.ic_oren).setContentTitle("Dynamic Island is on").build())
        registerReceiver(power, IntentFilter(Intent.ACTION_POWER_CONNECTED).apply { addAction(Intent.ACTION_BATTERY_LOW) })
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (!getSharedPreferences("island", 0).getBoolean("on", false) || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        if (i?.getBooleanExtra("test", false) == true) show("Charging") else apply()
        return START_STICKY
    }

    private fun show(title: String) {
        val level = getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        wide = true; apply()
        left.text = title; right.text = "$level%"
        right.setTextColor(if (level <= 20) Color.rgb(255, 80, 80) else Color.rgb(75, 230, 110))
        main.removeCallbacks(collapse); main.postDelayed(collapse, 3000)
    }

    private fun apply() {
        val p = getSharedPreferences("island", 0)
        val d = resources.displayMetrics.density
        fun px(v: Float) = (v * d).toInt()
        val wm = getSystemService(WindowManager::class.java)
        val v = view ?: LinearLayout(this).also { box ->
            left = TextView(this).apply { setTextColor(Color.WHITE); textSize = 13f }
            right = TextView(this).apply { textSize = 13f }
            box.gravity = Gravity.CENTER_VERTICAL
            box.setPadding(px(16f), 0, px(16f), 0)
            box.addView(left, LinearLayout.LayoutParams(0, -2, 1f)); box.addView(right)
        }
        val h = p.getFloat("height", 34f)
        val r = px(h / 2).toFloat()
        val top = if (p.getBoolean("notch", false)) 0f else r
        v.background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadii = floatArrayOf(top, top, top, top, r, r, r, r) }
        if (!wide) { left.text = ""; right.text = "" }
        val lp = WindowManager.LayoutParams(px(if (wide) 300f else p.getFloat("width", 120f)), px(h),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.fitInsetsTypes = 0
        lp.x = px(p.getFloat("x", 0f)); lp.y = px(p.getFloat("y", 6f))
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (view == null) { wm.addView(v, lp); view = v } else wm.updateViewLayout(v, lp)
    }

    override fun onDestroy() {
        unregisterReceiver(power); main.removeCallbacks(collapse)
        view?.let { getSystemService(WindowManager::class.java).removeView(it) }
        super.onDestroy()
    }
}
