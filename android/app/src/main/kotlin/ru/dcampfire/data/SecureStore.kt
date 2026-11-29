package ru.dcampfire.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val KEY_ALIAS = "campfire.local.v1"
private const val IV_LENGTH = 12
private const val AUTHENTICATION_TAG_BITS = 128

@Serializable
data class StoredSession(val token: String, val snapshot: LocalSnapshot, val onboarding: Boolean = false)

@Serializable data class PendingVerification(val email: String, val resendAt: Long = 0)

class SecureStore(context: Context, private val json: Json) {
    private val directory = File(context.noBackupFilesDir, "campfire").apply { mkdirs() }
    private val mutex = Mutex()
    private val key: SecretKey by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)
            ?: run {
                KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                    .apply {
                        init(
                            KeyGenParameterSpec.Builder(
                                KEY_ALIAS,
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                            )
                                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                                .build(),
                        )
                    }
                    .generateKey()
            }
    }

    suspend fun session(): StoredSession? = access {
        val saved = read("session")
        if (saved != null) {
            runCatching { json.decodeFromString<StoredSession>(saved) }.getOrNull()
        } else {
            val token = read("token")
            val snapshot =
                read("cache")?.let {
                    runCatching { json.decodeFromString<LocalSnapshot>(it) }.getOrNull()
                }
            if (token.isNullOrBlank() || snapshot == null) null else StoredSession(token, snapshot)
        }
    }

    suspend fun pending(): PendingVerification? = access {
        read("pending")?.let { saved ->
            runCatching { json.decodeFromString<PendingVerification>(saved) }.getOrNull()
                ?: PendingVerification(saved)
        }
    }

    suspend fun save(session: StoredSession, isCurrent: () -> Boolean) = access {
        if (isCurrent()) {
            write("session", json.encodeToString(session))
            for (name in listOf("token", "cache", "pending")) {
                AtomicFile(File(directory, name)).delete()
            }
        }
    }

    suspend fun savePending(pending: PendingVerification) = access {
        write("pending", json.encodeToString(pending))
    }

    suspend fun clear() = access {
        for (name in listOf("session", "token", "cache", "pending")) {
            AtomicFile(File(directory, name)).delete()
        }
    }

    private suspend fun <T> access(block: () -> T): T = mutex.withLock {
        withContext(Dispatchers.IO) { block() }
    }

    private fun read(name: String): String? = runCatching {
        val data = AtomicFile(File(directory, name)).readFully()
        require(data.size > IV_LENGTH)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(AUTHENTICATION_TAG_BITS, data.copyOfRange(0, IV_LENGTH)),
        )
        String(cipher.doFinal(data, IV_LENGTH, data.size - IV_LENGTH), Charsets.UTF_8)
    }
        .getOrNull()

    private fun write(name: String, text: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        val file = AtomicFile(File(directory, name))
        val output = file.startWrite()
        try {
            output.write(cipher.iv)
            output.write(encrypted)
            file.finishWrite(output)
        } catch (e: IOException) {
            file.failWrite(output)
            throw e
        }
    }
}
