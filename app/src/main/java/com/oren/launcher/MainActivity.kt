package com.oren.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var isDefault by mutableStateOf(false)
    private val roles by lazy { getSystemService(RoleManager::class.java) }
    override fun onResume() { super.onResume(); isDefault = roles.isRoleHeld(RoleManager.ROLE_HOME) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val ui = Ui(this)
        setContent {
            MaterialTheme(darkColorScheme()) {
                var tab by remember { mutableIntStateOf(0) }
                var island by remember { mutableStateOf(false) }
                var style by remember { mutableIntStateOf(ui.style) }
                var size by remember { mutableFloatStateOf(ui.size) }
                var labels by remember { mutableStateOf(ui.labels) }
                var profile by remember { mutableIntStateOf(ui.profile) }
                var speed by remember { mutableFloatStateOf(ui.speed) }
                Scaffold(bottomBar = {
                    NavigationBar { listOf("Home", "Customize", "Animations", "Settings").forEachIndexed { i, n ->
                        NavigationBarItem(tab == i, { tab = i }, { Text(listOf("⌂", "✦", "≋", "⚙")[i]) }, label = { Text(n) })
                    } }
                }) { pad ->
                    AnimatedContent(tab, Modifier.padding(pad), transitionSpec = { fadeIn(motion(profile, speed)) togetherWith fadeOut(motion(profile, speed)) }, label = "tab") { t ->
                        Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(16.dp)) {
                            if (t == 1 && island) IslandScreen { island = false } else when (t) {
                                0 -> {
                                    Image(painterResource(R.drawable.ic_oren), "OREN", Modifier.size(96.dp))
                                    Text("OREN OS 0.3.0", style = MaterialTheme.typography.headlineSmall)
                                    Text(if (isDefault) "OREN is your default launcher" else "OREN is not your default launcher")
                                    Button({ start() }, Modifier.fillMaxWidth()) { Text("Start") }
                                    OutlinedButton({ startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }, Modifier.fillMaxWidth()) { Text("Stop: choose another launcher") }
                                }
                                1 -> {
                                    Button({ island = true }, Modifier.fillMaxWidth()) { Text("Dynamic Island ›") }
                                    Text("Icon style")
                                    Chips(styles, style) { style = it; ui.style = it }
                                    Text("Icon size ${size.toInt()}")
                                    Slider(size, { size = it; ui.size = it }, valueRange = 46f..68f)
                                    Row(verticalAlignment = Alignment.CenterVertically) { Text("App labels", Modifier.weight(1f)); Switch(labels, { labels = it; ui.labels = it }) }
                                }
                                2 -> {
                                    Chips(profiles, profile) { profile = it; ui.profile = it }
                                    Text("Speed %.1fx".format(speed))
                                    Slider(speed, { speed = it; ui.speed = it }, valueRange = .5f..2f)
                                    var moved by remember { mutableStateOf(false) }
                                    val x by animateDpAsState(if (moved) 220.dp else 0.dp, motion(profile, speed), label = "preview")
                                    Image(painterResource(R.drawable.ic_oren), null, Modifier.offset(x = x).size(64.dp))
                                    Button({ moved = !moved }) { Text("Preview") }
                                }
                                else -> {
                                    Text("System interface management is not built yet. OREN does not block any Android panel.")
                                    Button({ startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }) { Text("Default launcher settings") }
                                    Button({ startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Allow notification badges") }
                                    OutlinedButton({ getSharedPreferences("layout", MODE_PRIVATE).edit().clear().apply() }) { Text("Reset home layout") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun Chips(names: List<String>, selected: Int, pick: (Int) -> Unit) =
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { names.forEachIndexed { i, n -> FilterChip(i == selected, { pick(i) }, { Text(n) }) } }

    private fun start() {
        if (isDefault) startActivity(Intent(this, HomeActivity::class.java))
        else @Suppress("DEPRECATION") startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 1)
    }
}
