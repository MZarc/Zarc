package com.zarc.vault.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Unit tests for the framing of an encrypted backup.
 *
 * The container frames bytes that are already encrypted, so the tests check
 * the parts a restore depends on: the members come back byte for byte, in
 * order, with the names that address the vault, and a damaged file is
 * reported instead of silently yielding a partial vault.
 */
class BackupContainerTest {

    private fun sampleVault(): Map<String, ByteArray> = linkedMapOf(
        "manifest.blob" to ByteArray(64) { it.toByte() },
        "keys/vmk.zarc" to ByteArray(97) { (it * 7).toByte() },
        "keys/vmk.witness" to ByteArray(48),
        "vault/index.bin" to ByteArray(4_096) { (it % 251).toByte() },
        "vault/objects/zarc_obj_0001" to ByteArray(70_000) { (it % 253).toByte() },
        "vault/private/index.bin" to ByteArray(2_048) { (it % 241).toByte() },
    )

    private fun writeBackup(members: Map<String, ByteArray>): ByteArray =
        ByteArrayOutputStream().also { out ->
            val writer = BackupContainer.write(out)
            members.forEach { (name, bytes) -> writer.write(name, bytes) }
        }.toByteArray()

    @Test
    fun `the members survive the round trip byte for byte`() {
        val original = sampleVault()
        val written = writeBackup(original)

        val read = linkedMapOf<String, ByteArray>()
        val reader = BackupContainer.read(ByteArrayInputStream(written))
        var entry = reader.next()
        while (entry != null) {
            read[entry.name] = reader.readBytes(entry)
            entry = reader.next()
        }

        assertEquals(original.keys, read.keys)
        original.forEach { (name, bytes) ->
            assertArrayEquals("the member $name changed on the way through", bytes, read[name])
        }
        assertEquals(original.size, reader.count)
    }

    @Test
    fun `a large member is streamed in full`() {
        val payload = ByteArray(300_000) { (it % 256).toByte() }
        val written = writeBackup(linkedMapOf("vault/objects/big" to payload))

        val reader = BackupContainer.read(ByteArrayInputStream(written))
        val entry = reader.next() ?: throw IllegalStateException("the member was not framed")
        assertEquals(payload.size.toLong(), entry.length)
        val target = ByteArrayOutputStream()
        reader.copyTo(entry, target)
        assertArrayEquals(payload, target.toByteArray())
        assertNull(reader.next())
    }

    @Test
    fun `a file that is not a backup is rejected`() {
        try {
            BackupContainer.read(ByteArrayInputStream("just some media".toByteArray())).next()
            fail("a foreign file was accepted as a backup")
        } catch (error: IOException) {
            assertTrue(error.message!!.contains("not a Zarc encrypted backup"))
        }
    }

    @Test
    fun `a truncated payload is reported`() {
        val written = writeBackup(sampleVault())
        val damaged = written.copyOf(written.size - 32)

        try {
            val reader = BackupContainer.read(ByteArrayInputStream(damaged))
            var entry = reader.next()
            while (entry != null) {
                reader.copyTo(entry, ByteArrayOutputStream())
                entry = reader.next()
            }
            fail("a truncated backup was read to its end")
        } catch (error: IOException) {
            assertTrue(error.message!!.contains("truncated"))
        }
    }

    @Test
    fun `a wrong format version is rejected`() {
        val written = writeBackup(sampleVault())
        written[BackupContainer.MAGIC.length] = 9

        try {
            BackupContainer.read(ByteArrayInputStream(written)).next()
            fail("an unknown format version was accepted")
        } catch (error: IOException) {
            assertTrue(error.message!!.contains("unsupported format version"))
        }
    }

    @Test
    fun `an empty payload is framed and read`() {
        val written = writeBackup(linkedMapOf("vault/bin/thumbs/.keep" to ByteArray(0)))
        val reader = BackupContainer.read(ByteArrayInputStream(written))
        val entry = reader.next() ?: throw IllegalStateException("the empty member was not framed")
        assertEquals(0L, entry.length)
        assertArrayEquals(ByteArray(0), reader.readBytes(entry))
        assertNull(reader.next())
    }
}