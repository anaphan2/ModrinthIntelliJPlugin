package dev.modrinthkt.util

import dev.modrinthkt.model.HashAlgorithm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat

/**
 * Computes the file hashes Modrinth uses as identifiers (`sha1`, `sha512`, lowercase hex).
 *
 * ```kotlin
 * val hash = FileHashes.of(Path.of("mods/sodium.jar"))
 * val version = client.versionFiles.fromHash(hash)
 * ```
 */
object FileHashes {
    /** Hashes [bytes]. */
    fun of(bytes: ByteArray, algorithm: HashAlgorithm = HashAlgorithm.SHA512): String {
        val digest = MessageDigest.getInstance(algorithm.javaName)
        return HexFormat.of().formatHex(digest.digest(bytes))
    }

    /** Hashes the file at [path], streaming it from disk on [Dispatchers.IO]. */
    suspend fun of(path: Path, algorithm: HashAlgorithm = HashAlgorithm.SHA512): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance(algorithm.javaName)
        Files.newInputStream(path).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        HexFormat.of().formatHex(digest.digest())
    }
}
