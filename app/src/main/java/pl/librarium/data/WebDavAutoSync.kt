package pl.librarium.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.json.JSONObject
import pl.librarium.network.SafeSourceUrl
import java.io.IOException
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Opt-in daily encrypted backup. This is NOT conflict-resolving bidirectional sync. */
object WebDavAutoSync {
    private const val name = "LibrariumWebDavDailyEncryptedBackup"
    private const val alias = "librarium.webdav.device.secret.v1"
    private const val configPrefs = "librarium_webdav_auto"

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(configPrefs, Context.MODE_PRIVATE)
            .getString("sealed", null) != null

    fun validate(address: String, username: String, password: String,
                 archivePassword: String) {
        val uri = SafeSourceUrl.https(address)
        if (!uri.path.orEmpty().endsWith(".lbr", true) || uri.query != null ||
            uri.fragment != null)
            throw IOException("Automatyczna kopia wymaga adresu HTTPS zakończonego .lbr")
        if (username.length > 200 || password.length > 1024 ||
            archivePassword.length < 12)
            throw IOException("Niepoprawne dane logowania lub za krótkie hasło kopii (min. 12 znaków)")
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build())
        return generator.generateKey()
    }

    fun enable(context: Context, address: String, username: String, password: String,
               archivePassword: String) {
        validate(address, username, password, archivePassword)
        val content = JSONObject().apply {
            put("address", address.trim())
            put("username", username)
            put("password", password)
            put("archivePassword", archivePassword)
        }.toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        val iv = cipher.iv
        val sealed = iv + cipher.doFinal(content)
        context.getSharedPreferences(configPrefs, Context.MODE_PRIVATE).edit {
            putString("sealed", Base64.encodeToString(sealed, Base64.NO_WRAP))
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<WebDavAutoBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            name, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(name)
        context.getSharedPreferences(configPrefs, Context.MODE_PRIVATE).edit {
            remove("sealed")
        }
    }

    internal fun configuration(context: Context): JSONObject? {
        val text = context.getSharedPreferences(configPrefs, Context.MODE_PRIVATE)
            .getString("sealed", null) ?: return null
        val raw = Base64.decode(text, Base64.NO_WRAP)
        if (raw.size < 29) throw IOException("Uszkodzona konfiguracja synchronizacji")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        return JSONObject(String(cipher.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8))
    }
}

class WebDavAutoBackupWorker(
    context: Context, parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val config = try { WebDavAutoSync.configuration(applicationContext) }
        catch (_: Exception) { return Result.failure() }
            ?: return Result.success()
        return try {
            LibraryDb(applicationContext).use { db ->
                WebDavBackup(applicationContext, LibraryBackup(applicationContext, db)).upload(
                    config.getString("address"),
                    config.optString("username"),
                    config.optString("password"),
                    config.getString("archivePassword")
                )
            }
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
    }
}
