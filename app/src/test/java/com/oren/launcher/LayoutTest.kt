package com.oren.launcher
import org.junit.Assert.assertEquals
import org.junit.Test
class LayoutTest {
    @Test fun merge() = assertEquals(listOf("F|Folder|b,a"), Layout.merge(listOf("a", "b"), "a", "b"))
    @Test fun move() = assertEquals(listOf("b", "c", "a"), Layout.move(listOf("a", "b", "c"), "a", 9))
    @Test fun category() = assertEquals("Trading", Layout.category("com.tradingview.app", "TradingView", -1))
    @Test fun sync() = assertEquals(listOf("a", "c") to emptyList<String>(),
        Layout.sync(listOf("F|X|a,b"), emptyList(), listOf("a", "c")))
}
