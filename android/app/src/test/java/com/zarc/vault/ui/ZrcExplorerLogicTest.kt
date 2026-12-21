package com.zarc.vault.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the decisions of the `.zrc` file explorer.
 *
 * The explorer screen asks [ZrcExplorerLogic] how to order and group the
 * containers, when a scan is worth re-reading, and what a tap or a sweep
 * does to the selection - so these tests read the grid a user sees without
 * a phone, a document provider or the container key.
 */
class ZrcExplorerLogicTest {

    private fun item(
        id: String,
        name: String = "$id.zrc",
        sizeBytes: Long = 1_000L,
        lastModified: Long = JAN_2026,
    ) = ZrcExplorerLogic.Item(id, name, sizeBytes, lastModified)

    private fun sectionsOf(items: List<ZrcExplorerLogic.Item>, by: ZrcSort = ZrcSort.NEWEST) =
        ZrcExplorerLogic.sections(items, by).map { it.label }

    @Test
    fun `newest first is the default order`() {
        val older = item("a", lastModified = JAN_2026)
        val newer = item("b", lastModified = MAR_2026)

        assertEquals(listOf("b", "a"), ZrcExplorerLogic.sort(listOf(older, newer), ZrcSort.NEWEST).map { it.id })
    }

    @Test
    fun `oldest first reverses the date order`() {
        val older = item("a", lastModified = JAN_2026)
        val newer = item("b", lastModified = MAR_2026)

        assertEquals(listOf("a", "b"), ZrcExplorerLogic.sort(listOf(newer, older), ZrcSort.OLDEST).map { it.id })
    }

    @Test
    fun `largest first orders by size`() {
        val small = item("s", sizeBytes = 100L)
        val big = item("b", sizeBytes = 9_000L)

        assertEquals(listOf("b", "s"), ZrcExplorerLogic.sort(listOf(small, big), ZrcSort.SIZE).map { it.id })
    }

    @Test
    fun `ordering by name ignores case and puts zeta before alpha names by text`() {
        val z = item("z", name = "Zeta.zrc")
        val a = item("a", name = "apple.zrc")
        val m = item("m", name = "Mango.zrc")

        val sorted = ZrcExplorerLogic.sort(listOf(z, a, m), ZrcSort.NAME).map { it.name }

        assertEquals(listOf("apple.zrc", "Mango.zrc", "Zeta.zrc"), sorted)
    }

    @Test
    fun `the month of capture groups the grid into dated sections`() {
        val items = listOf(
            item("jan1", lastModified = JAN_2026),
            item("mar1", lastModified = MAR_2026),
            item("jan2", lastModified = JAN_2026 + 86_400_000L),
            item("feb1", lastModified = FEB_2026),
        )

        val sections = ZrcExplorerLogic.sections(items, ZrcSort.NEWEST)

        assertEquals(listOf("March 2026", "February 2026", "January 2026"), sections.map { it.label })
        // Newest first inside the section too: 2 January comes before 1 January.
        assertEquals(listOf("jan2", "jan1"), sections.single { it.label == "January 2026" }.items.map { it.id })
    }

    @Test
    fun `ordering by name groups on the first letter, uppercased`() {
        val items = listOf(
            item("b", name = "beta.zrc"),
            item("a1", name = "Alpha.zrc"),
            item("a2", name = "apple.zrc"),
        )

        val sections = ZrcExplorerLogic.sections(items, ZrcSort.NAME)

        assertEquals(listOf("A", "B"), sections.map { it.label })
        assertEquals(listOf("Alpha.zrc", "apple.zrc"), sections.first().items.map { it.name })
    }

    @Test
    fun `an empty folder has no sections`() {
        assertTrue(ZrcExplorerLogic.sections(emptyList(), ZrcSort.NEWEST).isEmpty())
        assertTrue(ZrcExplorerLogic.sections(emptyList(), ZrcSort.NAME).isEmpty())
    }

    @Test
    fun `a scan that found the same files at the same sizes is unchanged`() {
        val listed = listOf(item("a"), item("b", sizeBytes = 2_000L))
        val known = mapOf("a" to 1_000L, "b" to 2_000L)

        assertTrue(ZrcExplorerLogic.unchanged(listed, known))
    }

    @Test
    fun `a new or removed file makes the scan worth re-reading`() {
        val known = mapOf("a" to 1_000L, "b" to 2_000L)

        assertFalse(
            ZrcExplorerLogic.unchanged(listOf(item("a"), item("b"), item("c")), known),
        )
        assertFalse(
            ZrcExplorerLogic.unchanged(listOf(item("a")), known),
        )
    }

    @Test
    fun `a file that grew makes the scan worth re-reading`() {
        assertFalse(
            ZrcExplorerLogic.unchanged(listOf(item("a", sizeBytes = 5_000L)), mapOf("a" to 1_000L)),
        )
    }

    @Test
    fun `a tap and a sweep toggle a container in and out of the selection`() {
        val empty: Set<String> = emptySet()
        val one = ZrcExplorerLogic.toggle(empty, "a")
        assertEquals(setOf("a"), one)

        assertEquals(emptySet<String>(), ZrcExplorerLogic.toggle(one, "a"))
        assertEquals(setOf("a", "b"), ZrcExplorerLogic.toggle(one, "b"))
    }

    @Test
    fun `a sweep covers the whole rectangle between the anchor and the finger`() {
        assertEquals(2..4, ZrcExplorerLogic.sweptRows(anchorRow = 4, row = 2))
        assertEquals(2..4, ZrcExplorerLogic.sweptColumns(anchorColumn = 2, column = 4))
        assertEquals(3..3, ZrcExplorerLogic.sweptRows(anchorRow = 3, row = 3))
    }

    @Test
    fun `a granted folder is named after its last path segment`() {
        assertEquals(
            "Watching: Journal",
            ZrcExplorerLogic.folderLabel("primary:Downloads/Journal"),
        )
        assertEquals("No folder granted", ZrcExplorerLogic.folderLabel(null))
        assertEquals("No folder granted", ZrcExplorerLogic.folderLabel("primary:Downloads/"))
    }

    private companion object {
        /** Noon UTC on the first of the month: the label holds in every zone. */
        val JAN_2026: Long = 1767273600000L
        val FEB_2026: Long = 1769952000000L
        val MAR_2026: Long = 1772371200000L
    }
}
