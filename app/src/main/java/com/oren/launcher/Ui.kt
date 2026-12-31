package com.oren.launcher

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.*

val styles = listOf("Original", "Glass", "Midnight", "Aurora")
val profiles = listOf("Natural", "Classic", "Bouncy")

class Ui(c: Context) {
    private val p = c.getSharedPreferences("ui", Context.MODE_PRIVATE)
    var style get() = p.getInt("style", 0); set(v) = p.edit().putInt("style", v).apply()
    var size get() = p.getFloat("size", 60f); set(v) = p.edit().putFloat("size", v).apply()
    var labels get() = p.getBoolean("labels", true); set(v) = p.edit().putBoolean("labels", v).apply()
    var profile get() = p.getInt("profile", 0); set(v) = p.edit().putInt("profile", v).apply()
    var speed get() = p.getFloat("speed", 1f); set(v) = p.edit().putFloat("speed", v).apply()
}

fun <T> motion(profile: Int, speed: Float): FiniteAnimationSpec<T> = when (profile) {
    1 -> tween((200 / speed).toInt())
    2 -> spring(dampingRatio = .5f, stiffness = 300f * speed)
    else -> spring(dampingRatio = .85f, stiffness = 380f * speed)
}

/** Maps an icon's brightness onto one tint colour. */
fun tint(c: Color): ColorFilter {
    fun row(k: Float) = floatArrayOf(.3f * k, .59f * k, .11f * k, 0f, 0f)
    return ColorFilter.colorMatrix(ColorMatrix(row(c.red) + row(c.green) + row(c.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}
