package com.zarc.vault.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The Uri-free decisions of the `.zrc` file explorer.
 *
 * The screen asks, this answers: how the container list is ordered, how it
 * is grouped into dated sections, when a fresh scan is worth reading the
 * sealed headers again, what a tap or a sweep does to the selection, and
 * what a granted folder is called. Everything here is plain data, so the
 * grid a user sees is the grid the tests read - without a phone, a
 * document provider or the container key.
 */
internal object ZrcExplorerLogic {

    /** One container as the grid sees it. */
    data class Item(
        val id: String,
        val name: String,
        val sizeBytes: Long,
        val lastModified: Long,
    )

    /** One dated section of the grid. */
    data class Section(val label: String, val items: List<Item>)

    /** Newest first, oldest first, A-Z by file name, or largest first. */
    fun sort(items: List<Item>, by: ZrcSort): List<Item> = when (by) {
        ZrcSort.NEWEST -> items.sortedByDescending { it.lastModified }
        ZrcSort.OLDEST -> items.sortedBy { it.lastModified }
        ZrcSort.NAME -> items.sortedBy { it.name.lowercase(Locale.US) }
        ZrcSort.SIZE -> items.sortedByDescending { it.sizeBytes }
    }

    /**
     * Group [items] into the sections the grid shows: the month of capture
     * when ordered by date, the first letter when ordered by name. An empty
     * list has no sections.
     */
    fun sections(items: List<Item>, by: ZrcSort): List<Section> {
        if (items.isEmpty()) return emptyList()
        val out = mutableListOf<Section>()
        var label = ""
        var bucket = mutableListOf<Item>()
        fun flush() {
            if (bucket.isNotEmpty()) {
                out.add(Section(label, bucket))
                bucket = mutableListOf()
            }
        }
        sort(items, by).forEach { item ->
            val next = labelOf(item, by)
            if (bucket.isNotEmpty() && next != label) flush()
            label = next
            bucket.add(item)
        }
        flush()
        return out
    }

    /**
     * Whether a rescan found nothing to re-read: the same count and the
     * same sizes. A file replaced in place at the same length is not
     * noticed - the refresh button exists for that.
     */
    fun unchanged(listed: List<Item>, known: Map<String, Long>): Boolean =
        listed.size == known.size && listed.all { known[it.id] == it.sizeBytes }

    /** Toggle one container in the selection, the way a tap and a sweep do. */
    fun toggle(selection: Set<String>, id: String): Set<String> =
        if (id in selection) selection - id else selection + id

    /**
     * The rows a sweep covers, anchored on the long-pressed cell. A finger
     * that wanders up or to the left is covered too.
     */
    fun sweptRows(anchorRow: Int, row: Int): IntRange = minOf(anchorRow, row)..maxOf(anchorRow, row)

    /** The columns a sweep covers, anchored on the long-pressed cell. */
    fun sweptColumns(anchorColumn: Int, column: Int): IntRange =
        minOf(anchorColumn, column)..maxOf(anchorColumn, column)

    /** The section header one container belongs to. */
    private fun labelOf(item: Item, by: ZrcSort): String =
        when (by) {
            ZrcSort.NAME -> item.name.take(1).uppercase(Locale.US)
            else -> SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(item.lastModified))
        }

    /** How a granted folder is named in the menu. */
    fun folderLabel(lastPathSegment: String?): String =
        lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?.let { "Watching: $it" } ?: "No folder granted"
}
