package pl.librarium.data

import java.io.File
import java.io.IOException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Portable, authenticated encrypted backups; passwords are not embedded in archives.
 * On-disk format: ASCII marker, 16-byte random salt, 12-byte IV, AES-256-GCM ciphertext.
 */
object EncryptedBackup {
    private val magic = "LIBRARIUM-ENC-01\n".toByteArray(Charsets.US_ASCII)
    private const val rounds = 180_000
    private val random = SecureRandom()

    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        if (password.size < 12) throw IOException("Hasło kopii musi mieć co najmniej 12 znaków")
        val spec = PBEKeySpec(password, salt, rounds, 256)
        val bytes = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
        return SecretKeySpec(bytes, "AES")
    }

    fun encrypt(source: File, destination: File, password: CharArray) {
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        cipher.updateAAD(magic + salt + iv)
        destination.outputStream().buffered().use { out ->
            out.write(magic); out.write(salt); out.write(iv)
            CipherOutputStream(out, cipher).use { stream ->
                source.inputStream().buffered().use { it.copyTo(stream, 65536) }
            }
        }
    }

    fun decrypt(source: File, destination: File, password: CharArray) {
        source.inputStream().buffered().use { input ->
            val expected = ByteArray(magic.size)
            if (input.read(expected) != expected.size || !expected.contentEquals(magic))
                throw IOException("Nieprawidłowy nagłówek zaszyfrowanej kopii")
            val salt = ByteArray(16)
            val iv = ByteArray(12)
            if (input.read(salt) != salt.size || input.read(iv) != iv.size)
                throw IOException("Ucięta kopia zapasowa")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
            cipher.updateAAD(magic + salt + iv)
            try {
                CipherInputStream(input, cipher).use { stream ->
                    destination.outputStream().buffered().use { out ->
                        stream.copyTo(out, 65536)
                    }
                }
            } catch (e: Exception) {
                destination.delete()
                throw IOException("Niepoprawne hasło lub uszkodzona kopia", e)
            }
        }
    }

    fun hasEncryptedHeader(file: File): Boolean = file.inputStream().use { input ->
        val header = ByteArray(magic.size)
        input.read(header) == header.size && header.contentEquals(magic)
    }
}
