package com.oren.launcher

import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap

data class App(val id: String, val label: String, val icon: ImageBitmap, val category: String)
private val Glass = Color.White.copy(alpha = .22f)
private const val PAGE = 24

class HomeActivity : ComponentActivity() {
    private var apps by mutableStateOf(mapOf<String, App>())
    private var grid by mutableStateOf(listOf<String>())
    private var dock by mutableStateOf(listOf<String>())
    private var look by mutableIntStateOf(0)
    private var iconSize by mutableFloatStateOf(60f)
    private var labels by mutableStateOf(true)
    private val ui by lazy { Ui(this) }
    private val prefs by lazy { getSharedPreferences("layout", MODE_PRIVATE) }

    override fun onResume() { super.onResume(); look = ui.style; iconSize = ui.size; labels = ui.labels; load(); startService(Intent(this, Island::class.java)) }

    private fun load() {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map {
                val id = ComponentName(it.activityInfo.packageName, it.activityInfo.name).flattenToString()
                val d = it.loadIcon(packageManager)
                val bmp = if (d is AdaptiveIconDrawable) android.graphics.Bitmap.createBitmap(144, 144, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
                    val c = android.graphics.Canvas(b)
                    listOfNotNull(d.background, d.foreground).forEach { l -> l.setBounds(-36, -36, 180, 180); l.draw(c) }
                } else d.toBitmap(144, 144).let { raw ->
                    if (android.graphics.Color.alpha(raw.getPixel(12, 12)) > 128) raw
                    else android.graphics.Bitmap.createBitmap(144, 144, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
                        val c = android.graphics.Canvas(b); c.drawColor(-1)
                        c.drawBitmap(raw, null, android.graphics.Rect(18, 18, 126, 126), null)
                    }
                }
                App(id, it.loadLabel(packageManager).toString(), bmp.asImageBitmap(),
                    Layout.category(id, it.loadLabel(packageManager).toString(), it.activityInfo.applicationInfo.category))
            }.sortedBy { it.label.lowercase() }.associateBy { it.id }
        fun read(key: String) = prefs.getString(key, "")!!.split("\n").filter { it.isNotEmpty() }
        var d = read("dock")
        if (!prefs.contains("dock")) d = apps.keys.filter { k -> listOf("dialer", "messag", "chrome", "camera").any { it in k.lowercase() } }.take(4)
        val (g, newDock) = Layout.sync(read("grid"), d, apps.keys.toList())
        save(g, newDock)
    }

    private fun save(g: List<String>, d: List<String>) {
        grid = g; dock = d
        prefs.edit().putString("grid", g.joinToString("\n")).putString("dock", d.joinToString("\n")).apply()
    }

    private fun open(id: String, from: Rect? = null) {
        val opts = from?.let { android.app.ActivityOptions.makeClipRevealAnimation(window.decorView, it.left.toInt(), it.top.toInt(), it.width.toInt(), it.height.toInt()).toBundle() }
        runCatching { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName.unflattenFromString(id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), opts) }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContent { MaterialTheme(darkColorScheme()) { Home() } }
    }

    @OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
    @Composable
    private fun Home() {
        val cells = remember { mutableMapOf<String, Rect>() }
        var drag by remember { mutableStateOf<String?>(null) }
        var at by remember { mutableStateOf(Offset.Zero) }
        var openFolder by remember { mutableStateOf<String?>(null) }
        var search by remember { mutableStateOf(false) }
        var menu by remember { mutableStateOf(false) }
        var width by remember { mutableIntStateOf(0) }
        var dockTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
        val pager = rememberPagerState { maxOf(1, (grid.size + PAGE - 1) / PAGE) + if (drag != null) 1 else 0 }

        fun visible(e: String) = e in dock || grid.indexOf(e) / PAGE == pager.currentPage
        fun drop(item: String) {
            val hit = cells.entries.firstOrNull { it.key != item && (it.key in grid || it.key in dock) && visible(it.key) && it.value.contains(at) }
            val target = hit?.key
            val centre = hit != null && (at - hit.value.center).getDistance() < hit.value.width * .28f
            val g = grid - item
            val d = dock - item
            when {
                centre && !Layout.isFolder(item) && target in grid -> save(Layout.merge(grid, item, target!!), d)
                centre && !Layout.isFolder(item) && target in dock -> save(g, Layout.merge(dock, item, target!!))
                at.y >= dockTop && (item in dock || dock.size < 4) ->
                    save(g, Layout.move(dock, item, target?.let { dock.indexOf(it) } ?: dock.size))
                at.y < dockTop -> save(Layout.move(grid, item,
                    target?.takeIf { it in grid }?.let { grid.indexOf(it) } ?: (pager.currentPage * PAGE + PAGE - 1)), d)
            }
        }
        // Holding an item at a screen edge turns the page.
        val edge = if (drag == null) 0 else if (at.x > width * .92f) 1 else if (at.x in 1f..width * .08f) -1 else 0
        LaunchedEffect(edge) {
            while (edge != 0) {
                kotlinx.coroutines.delay(500)
                pager.animateScrollToPage((pager.currentPage + edge).coerceIn(0, pager.pageCount - 1))
            }
        }

        Box(Modifier.fillMaxSize().onSizeChanged { width = it.width }.pointerInput(Unit) {
            var total = 0f
            detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total < -150f) search = true }) { _, dy -> total += dy }
        }.pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { p -> at = p; drag = cells.entries.firstOrNull { (it.key in grid || it.key in dock) && visible(it.key) && it.value.contains(p) }?.key; if (drag == null) menu = true },
                onDrag = { change, _ -> at = change.position },
                onDragEnd = { drag?.let { drop(it) }; drag = null },
                onDragCancel = { drag = null })
        }) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                AndroidView({ android.widget.TextClock(it).apply { format12Hour = "EEE d MMM  h:mm"; format24Hour = "EEE d MMM  HH:mm"; textSize = 20f; setTextColor(-1) } }, Modifier.align(Alignment.CenterHorizontally).padding(8.dp))
                HorizontalPager(pager, Modifier.weight(1f), userScrollEnabled = drag == null) { page ->
                    Column(Modifier.fillMaxSize()) {
                        val items = grid.drop(page * PAGE).take(PAGE)
                        repeat(6) { row -> Row(Modifier.weight(1f)) {
                            repeat(4) { col ->
                                val e = items.getOrNull(row * 4 + col)
                                Box(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) {
                                    if (e != null) Cell(e, cells, drag == e) { if (Layout.isFolder(e)) openFolder = e else open(e, cells[e]) }
                                }
                            }
                        } }
                    }
                }
                Text(if (pager.isScrollInProgress) (0 until pager.pageCount).joinToString(" ") { if (it == pager.currentPage) "●" else "○" } else "⌕ Search", Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(50)).background(Glass)
                    .clickable { search = true }.padding(horizontal = 16.dp, vertical = 6.dp), Color.White, 13.sp)
                Row(Modifier.padding(12.dp).fillMaxWidth().height(96.dp).clip(RoundedCornerShape(32.dp)).background(Glass)
                    .onGloballyPositioned { dockTop = it.boundsInRoot().top },
                    Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                    dock.forEach { e -> key(e) { Cell(e, cells, drag == e, false) { if (Layout.isFolder(e)) openFolder = e else open(e, cells[e]) } } }
                }
            }
            drag?.let { e -> Box(Modifier.offset { IntOffset(at.x.toInt() - 30.dp.roundToPx(), at.y.toInt() - 30.dp.roundToPx()) }) { Icon(e) } }
            AnimatedVisibility(search, enter = slideInVertically(motion(ui.profile, ui.speed)) { it } + fadeIn(), exit = slideOutVertically(motion(ui.profile, ui.speed)) { it } + fadeOut()) { Library { search = false } }
        }
        if (menu) ModalBottomSheet({ menu = false }) {
            listOf("Customize icons", "Animations", "OREN settings").forEach { n ->
                TextButton({ menu = false; startActivity(Intent(this@HomeActivity, MainActivity::class.java)) }, Modifier.fillMaxWidth()) { Text(n) }
            }
            TextButton({ menu = false; startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }, Modifier.fillMaxWidth()) { Text("Wallpaper") }
            Spacer(Modifier.height(24.dp))
        }

        openFolder?.let { f ->
            var title by remember(f) { mutableStateOf(Layout.name(f)) }
            fun replace(new: String, extra: String? = null) {
                fun swap(l: List<String>) = l.map { if (it == f) new else it }
                save(swap(grid) + listOfNotNull(extra), swap(dock))
            }
            val shown = remember(f) { MutableTransitionState(false).apply { targetState = true } }
            Dialog({ if (title != Layout.name(f)) replace(Layout.folder(title, Layout.apps(f))); openFolder = null }) {
                AnimatedVisibility(shown, enter = scaleIn(motion(ui.profile, ui.speed), .6f) + fadeIn()) { Column(Modifier.clip(RoundedCornerShape(32.dp)).background(Color(0xE0303040)).padding(16.dp)) {
                    TextField(title, { title = it }, singleLine = true)
                    LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 360.dp)) {
                        items(Layout.apps(f).size) { i ->
                            val id = Layout.apps(f)[i]
                            Column(Modifier.padding(8.dp).combinedClickable(onLongClick = {
                                val rest = Layout.apps(f) - id
                                replace(if (rest.size == 1) rest[0] else Layout.folder(title, rest), id)
                                openFolder = null
                            }) { open(id) }, horizontalAlignment = Alignment.CenterHorizontally) { Icon(id); Label(id) }
                        }
                    }
                    Text("Hold an app to remove it from the folder", color = Color.White, fontSize = 12.sp)
                } }
            }
        }
    }

    @Composable
    private fun Icon(e: String, size: Dp = iconSize.dp) {
        val shape = RoundedCornerShape(size * .23f)
        if (!Layout.isFolder(e)) apps[e]?.let { Image(it.icon, it.label, Modifier.size(size).clip(shape)
            .then(if (look == 1) Modifier.border(1.dp, Color.White.copy(.6f), shape) else Modifier),
            alpha = if (look == 1) .8f else 1f,
            colorFilter = when (look) { 2 -> tint(Color(0xFFB9C0FF)); 3 -> tint(Color(0xFF63F5D2)); else -> null }) }
        else Column(Modifier.size(size).clip(shape).background(Glass).padding(6.dp), Arrangement.spacedBy(3.dp)) {
            Layout.apps(e).take(9).chunked(3).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { r.forEach { Icon(it, (size - 18.dp) / 3) } } }
        }
    }

    @Composable
    private fun Label(e: String) = Text(if (Layout.isFolder(e)) Layout.name(e) else apps[e]?.label.orEmpty(),
        color = Color.White, fontSize = 12.sp, maxLines = 1, style = androidx.compose.ui.text.TextStyle(shadow = Shadow(Color.Black.copy(.6f), blurRadius = 6f)), overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)

    @Composable
    private fun Cell(e: String, cells: MutableMap<String, Rect>, hidden: Boolean, label: Boolean = true, tap: () -> Unit) {
        DisposableEffect(e) { onDispose { cells.remove(e) } }
        Column(Modifier.width(iconSize.dp + 12.dp).onGloballyPositioned { cells[e] = it.boundsInRoot() }.clickable(onClick = tap),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(iconSize.dp)) {
                if (!hidden) Icon(e)
                val n = Layout.apps(e).map { it.substringBefore("/") }.distinct().sumOf { Badges.counts[it] ?: 0 }
                if (n > 0 && !hidden) Text("$n", Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).background(Color(0xFFFF3B30), RoundedCornerShape(50)).padding(horizontal = 6.dp), Color.White, 12.sp)
            }
            if (label && labels) Label(e)
        }
    }

    @Composable
    private fun Library(close: () -> Unit) {
        var q by remember { mutableStateOf("") }
        var group by remember { mutableStateOf<String?>(null) }
        BackHandler { if (group != null) group = null else close() }
        Column(Modifier.fillMaxSize().background(Color(0xE6101018)).systemBarsPadding().padding(16.dp)) {
            TextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("App Library") }, singleLine = true, shape = RoundedCornerShape(24.dp))
            TextButton({ if (group != null) group = null else close() }) { Text(group?.let { "‹ $it" } ?: "Close") }
            if (q.isEmpty() && group == null) {
                val groups = apps.values.groupBy { it.category }.toList()
                LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(groups.size) { i ->
                        val (name, list) = groups[i]
                        Column(Modifier.clickable { group = name }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Column(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(28.dp)).background(Glass), Arrangement.SpaceEvenly) {
                                list.take(4).chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { row.forEach { Icon(it.id) } } }
                            }
                            Text(name, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                val found = apps.values.filter { it.label.contains(q, true) && (group == null || it.category == group) }
                LazyVerticalGrid(GridCells.Fixed(4)) {
                    items(found.size) { i ->
                        val a = found[i]
                        Column(Modifier.padding(vertical = 12.dp).clickable { open(a.id); close() }, horizontalAlignment = Alignment.CenterHorizontally) { Icon(a.id); Label(a.id) }
                    }
                }
            }
        }
    }
}
