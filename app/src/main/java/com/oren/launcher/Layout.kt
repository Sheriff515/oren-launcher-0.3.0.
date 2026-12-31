package com.oren.launcher

/** An entry is an app id, or a folder: "F|name|id,id". Pages are chunks of one list, so there are no gaps. */
object Layout {
    fun isFolder(e: String) = e.startsWith("F|")
    fun name(e: String) = e.split("|")[1]
    fun apps(e: String) = if (isFolder(e)) e.split("|")[2].split(",") else listOf(e)
    fun folder(name: String, apps: List<String>) = "F|${name.replace("|", " ")}|${apps.joinToString(",")}"

    fun move(list: List<String>, item: String, to: Int): List<String> =
        (list - item).toMutableList().apply { add(to.coerceIn(0, size), item) }

    fun merge(list: List<String>, item: String, target: String): List<String> {
        if (item == target || isFolder(item) || target !in list) return list
        val merged = folder(if (isFolder(target)) name(target) else "Folder", apps(target) + item)
        return (list - item).map { if (it == target) merged else it }
    }

    /** Drops uninstalled apps, dissolves folders of one, appends new apps. */
    fun sync(grid: List<String>, dock: List<String>, installed: List<String>): Pair<List<String>, List<String>> {
        fun clean(list: List<String>) = list.mapNotNull { e ->
            val a = apps(e).filter { it in installed }
            when { a.isEmpty() -> null; a.size == 1 -> a[0]; else -> folder(name(e), a) }
        }
        val d = clean(dock)
        val g = clean(grid)
        val placed = (d + g).flatMap { apps(it) }.toSet()
        return g + installed.filter { it !in placed } to d
    }

    fun category(id: String, label: String, system: Int): String {
        val t = "$id $label".lowercase()
        fun has(words: String) = words.split(" ").any { it in t }
        return when {
            has("tradingview metatrader mt5 binance exness deriv") -> "Trading"
            has("bank mpesa m-pesa pay wallet loan equity kcb") -> "Finance"
            has("whatsapp instagram facebook tiktok telegram snapchat twitter messag") || system == 4 -> "Social"
            has("camera photo gallery") || system == 3 -> "Photography"
            has("shop jumia amazon kilimall glovo bolt") -> "Shopping"
            has("youtube music spotify netflix video") || system in 0..2 -> "Entertainment"
            has("mail calendar note docs drive sheets office") || system == 7 -> "Productivity"
            has("settings files calculator clock tool") -> "Tools"
            else -> "Other"
        }
    }
}
