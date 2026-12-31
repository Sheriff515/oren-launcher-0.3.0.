package com.oren.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun IslandScreen(back: () -> Unit) {
    val c = LocalContext.current
    val p = remember { c.getSharedPreferences("island", Context.MODE_PRIVATE) }
    var changes by remember { mutableIntStateOf(0) }
    changes.let { }
    val on = p.getBoolean("on", false)
    val notch = p.getBoolean("notch", false)
    fun send(test: Boolean = false) { c.startService(Intent(c, Island::class.java).putExtra("test", test)) }
    fun update(edit: android.content.SharedPreferences.Editor.() -> Unit) { p.edit().apply(edit).apply(); changes++; send() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(8.dp)) {
        TextButton(back) { Text("‹ Customize") }
        val w = p.getFloat("width", 120f); val h = p.getFloat("height", 34f)
        val r = (h / 2).dp; val top = if (notch) 0.dp else r
        Box(Modifier.fillMaxWidth().height(110.dp).background(Color(0xFFB57BD8)), Alignment.TopCenter) {
            Box(Modifier.offset(p.getFloat("x", 0f).dp, p.getFloat("y", 6f).dp).size(w.dp, h.dp).background(Color.Black, RoundedCornerShape(top, top, r, r)))
        }
        if (!Settings.canDrawOverlays(c)) Button({ c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))) }) { Text("Allow display over other apps") }
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Dynamic Island", Modifier.weight(1f)); Switch(on, { v -> update { putBoolean("on", v) } }) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!notch, { update { putBoolean("notch", false) } }, { Text("Pill") })
            FilterChip(notch, { update { putBoolean("notch", true) } }, { Text("Notch") })
        }
        @Composable
        fun slider(name: String, key: String, start: Float, range: ClosedFloatingPointRange<Float>) {
            val v = p.getFloat(key, start)
            Text("$name ${v.toInt()}")
            Slider(v, { n -> update { putFloat(key, n) } }, valueRange = range)
        }
        slider("Width", "width", 120f, 60f..240f)
        slider("Height", "height", 34f, 20f..52f)
        slider("Horizontal position", "x", 0f, -160f..160f)
        slider("Vertical position", "y", 6f, 0f..80f)
        Button({ send(true) }) { Text("Test charging") }
        OutlinedButton({ update { remove("width"); remove("height"); remove("x"); remove("y") } }) { Text("Reset size and position") }
    }
}
