package com.x1colegal.browserengine

/** In-memory navigation entries for a single browser tab. */
internal data class TabNavigationHistory<T>(
    private val entries: List<T> = emptyList(),
    private val index: Int = -1
) {
    val current: T? get() = entries.getOrNull(index)
    val canGoBack: Boolean get() = index > 0
    val canGoForward: Boolean get() = index + 1 < entries.size

    fun visit(entry: T): TabNavigationHistory<T> {
        if (index >= 0 && current == entry) return this
        return TabNavigationHistory(entries.take(index + 1) + entry, index + 1)
    }

    fun visitFromStartPage(startPage: T, entry: T): TabNavigationHistory<T> {
        if (index != 0 || current != startPage || !canGoForward) return visit(entry)
        val withHome = if (entries.last() == startPage) entries else entries + startPage
        return TabNavigationHistory(withHome + entry, withHome.size)
    }

    fun replaceCurrent(entry: T): TabNavigationHistory<T> {
        if (index < 0) return visit(entry)
        if (current == entry) return this
        return copy(entries = entries.toMutableList().apply { set(index, entry) })
    }

    fun move(forward: Boolean): TabNavigationHistory<T> {
        val destination = index + if (forward) 1 else -1
        return if (destination in entries.indices) copy(index = destination) else this
    }
}
