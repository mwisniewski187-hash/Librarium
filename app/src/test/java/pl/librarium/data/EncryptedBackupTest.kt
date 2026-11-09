package pl.librarium.data

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException

class EncryptedBackupTest {
    @Test fun roundTripAndWrongPasswordAndCorruption() {
        val source = File.createTempFile("librarium-source", ".zip")
        val sealed = File.createTempFile("librarium-sealed", ".lbr")
        val restored = File.createTempFile("librarium-restored", ".zip")
        try {
            source.writeBytes(ByteArray(12345) { (it % 251).toByte() })
            EncryptedBackup.encrypt(source, sealed, "A very long unique passphrase!".toCharArray())
            assertTrue(EncryptedBackup.hasEncryptedHeader(sealed))
            assertFalse(sealed.readBytes().containsSequence(source.readBytes().take(100).toByteArray()))
            EncryptedBackup.decrypt(sealed, restored, "A very long unique passphrase!".toCharArray())
            assertArrayEquals(source.readBytes(), restored.readBytes())
            assertFails { EncryptedBackup.decrypt(sealed, restored, "An incorrect password".toCharArray()) }
            val damaged = sealed.readBytes()
            damaged[damaged.lastIndex - 20] = (damaged[damaged.lastIndex - 20].toInt() xor 1).toByte()
            sealed.writeBytes(damaged)
            assertFails { EncryptedBackup.decrypt(sealed, restored, "A very long unique passphrase!".toCharArray()) }
        } finally {
            source.delete(); sealed.delete(); restored.delete()
        }
    }

    @Test fun passwordsMustBeAtLeastTwelveCharacters() {
        val a = File.createTempFile("source-", ".zip")
        val b = File.createTempFile("backup-", ".lbr")
        try {
            assertFails { EncryptedBackup.encrypt(a, b, "short".toCharArray()) }
        } finally { a.delete(); b.delete() }
    }

    private fun ByteArray.containsSequence(needle: ByteArray): Boolean =
        indices.any { at -> at + needle.size <= size &&
            (0 until needle.size).all { k -> this[at + k] == needle[k] } }
    private fun assertFails(block: () -> Unit) {
        try { block(); fail("Expected IOException") }
        catch (_: IOException) { }
    }
}
