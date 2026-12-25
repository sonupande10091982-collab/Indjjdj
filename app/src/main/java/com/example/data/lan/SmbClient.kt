package com.example.data.lan

import com.example.data.model.LanEntry
import com.example.data.model.LanServerConfig
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2Dialect
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.EnumSet
import java.util.concurrent.TimeUnit

/**
 * Real SMB2/SMB3 LAN share client powered by SMBJ.
 * Supports SMB 2.0.2 through SMB 3.1.1 with strict resource cleanup.
 */
class SmbClient {

    private fun createClient(): SMBClient {
        val config = SmbConfig.builder()
            .withDialects(
                SMB2Dialect.SMB_3_1_1,
                SMB2Dialect.SMB_3_0_2,
                SMB2Dialect.SMB_3_0,
                SMB2Dialect.SMB_2_1,
                SMB2Dialect.SMB_2_0_2,
            )
            .withTimeout(15, TimeUnit.SECONDS)
            .withSoTimeout(20, TimeUnit.SECONDS)
            .build()
        return SMBClient(config)
    }

    suspend fun list(
        config: LanServerConfig,
        password: String,
        subPath: String = "",
    ): Result<List<LanEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            withShare(config, password) { share ->
                val cleanPath = subPath.trim('\\', '/').replace('/', '\\')
                val items = share.list(cleanPath)
                    .filter { it.fileName != "." && it.fileName != ".." }
                    .map { info ->
                        val isDir = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                        val nextPath = if (cleanPath.isEmpty()) info.fileName else "$cleanPath\\${info.fileName}"
                        LanEntry(
                            name = info.fileName,
                            path = nextPath,
                            isDirectory = isDir,
                            sizeBytes = info.endOfFile,
                            lastModifiedMs = info.lastWriteTime.toEpochMillis(),
                        )
                    }
                items.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            }
        }
    }

    suspend fun createFolder(config: LanServerConfig, password: String, path: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                withShare(config, password) { share ->
                    share.mkdir(path.trim('\\', '/').replace('/', '\\'))
                }
            }
        }

    suspend fun delete(config: LanServerConfig, password: String, path: String, isDir: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                withShare(config, password) { share ->
                    val clean = path.trim('\\', '/').replace('/', '\\')
                    if (isDir) share.rmdir(clean, true) else share.rm(clean)
                }
            }
        }

    suspend fun download(
        config: LanServerConfig,
        password: String,
        remotePath: String,
        output: OutputStream,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            withShare(config, password) { share ->
                val clean = remotePath.trim('\\', '/').replace('/', '\\')
                share.openFile(
                    clean,
                    EnumSet.of(AccessMask.GENERIC_READ),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null,
                ).use { file ->
                    file.inputStream.use { it.copyTo(output) }
                }
            }
        }
    }

    suspend fun upload(
        config: LanServerConfig,
        password: String,
        remotePath: String,
        input: InputStream,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            withShare(config, password) { share ->
                val clean = remotePath.trim('\\', '/').replace('/', '\\')
                share.openFile(
                    clean,
                    EnumSet.of(AccessMask.GENERIC_WRITE),
                    EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OVERWRITE_IF,
                    null,
                ).use { file ->
                    file.outputStream.use { out -> input.copyTo(out) }
                }
            }
        }
    }

    private fun <T> withShare(config: LanServerConfig, password: String, block: (DiskShare) -> T): T {
        require(config.hostOrUrl.isNotBlank() && config.shareName.isNotBlank()) {
            "SMB server host and share name are required."
        }
        createClient().use { smbClient ->
            smbClient.connect(config.hostOrUrl.trim()).use { connection ->
                val auth = if (config.username.isBlank()) {
                    AuthenticationContext.guest()
                } else {
                    AuthenticationContext(config.username.trim(), password.toCharArray(), config.domain.trim())
                }
                connection.authenticate(auth).use { session ->
                    val share = session.connectShare(config.shareName.trim()) as? DiskShare
                        ?: throw IllegalStateException("Share '${config.shareName}' is not a disk share.")
                    return share.use(block)
                }
            }
        }
    }
}
