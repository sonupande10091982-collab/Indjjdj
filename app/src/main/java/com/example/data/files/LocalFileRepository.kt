package com.example.data.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.FileEntry
import com.example.data.model.FileSortMode
import com.example.data.model.StorageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Unified local + Android Storage Access Framework (SAF) / USB storage repository.
 * Enforces path-traversal confinement on filesystem directories and never bypasses Android storage rules.
 */
class LocalFileRepository(private val context: Context) {

    val workspaceRoot: File by lazy {
        File(context.filesDir, "workspace").apply { mkdirs() }
    }

    val deviceAppFilesRoot: File by lazy {
        (context.getExternalFilesDir(null) ?: File(context.filesDir, "external")).apply { mkdirs() }
    }

    fun countWorkspaceFiles(): Int =
        workspaceRoot.walkTopDown().count { it.isFile }

    fun workspaceBytesUsed(): Long =
        workspaceRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    suspend fun listFilesystem(
        rootDir: File,
        currentDir: File,
        source: StorageSource,
        sortMode: FileSortMode,
        query: String = "",
    ): Result<List<FileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeDir = confineToRoot(rootDir, currentDir)
            val raw = safeDir.listFiles()?.toList().orEmpty()
            val mapped = raw.map { file ->
                FileEntry(
                    id = file.absolutePath,
                    name = file.name,
                    pathOrUri = file.absolutePath,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isDirectory) 0L else file.length(),
                    lastModifiedMs = file.lastModified(),
                    mimeType = if (file.isDirectory) "vnd.android.document/directory" else guessMime(file.name),
                    source = source,
                    canWrite = file.canWrite(),
                )
            }
            filterAndSort(mapped, query, sortMode)
        }
    }

    suspend fun listSafTree(
        folderUriString: String,
        sortMode: FileSortMode,
        query: String = "",
    ): Result<List<FileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = DocumentFile.fromTreeUri(context, folderUriString.toUri())
                ?: throw IllegalStateException("Cannot access selected folder. Re-grant permission via Add USB / Folder.")
            if (!doc.canRead()) {
                throw SecurityException("Read permission denied for selected folder.")
            }
            val mapped = doc.listFiles().map { child ->
                val name = child.name ?: "Unnamed"
                FileEntry(
                    id = child.uri.toString(),
                    name = name,
                    pathOrUri = child.uri.toString(),
                    isDirectory = child.isDirectory,
                    sizeBytes = if (child.isDirectory) 0L else child.length(),
                    lastModifiedMs = child.lastModified(),
                    mimeType = child.type ?: if (child.isDirectory) "vnd.android.document/directory" else guessMime(name),
                    source = StorageSource.SAF_TREE,
                    canWrite = child.canWrite(),
                )
            }
            filterAndSort(mapped, query, sortMode)
        }
    }

    fun getSafFolderDisplayName(treeUriString: String): String {
        val doc = DocumentFile.fromTreeUri(context, treeUriString.toUri())
        return doc?.name ?: treeUriString.toUri().lastPathSegment ?: "External Folder"
    }

    suspend fun createFolder(parent: FileEntry?, rootDir: File, source: StorageSource, name: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeName(name)
                if (source == StorageSource.SAF_TREE && parent != null) {
                    val doc = DocumentFile.fromTreeUri(context, parent.pathOrUri.toUri())
                        ?: throw IllegalStateException("Folder unavailable.")
                    doc.createDirectory(safeName) ?: throw IllegalStateException("Could not create folder in SAF location.")
                } else {
                    val base = if (parent != null) File(parent.pathOrUri) else rootDir
                    val target = confineToRoot(rootDir, File(base, safeName))
                    if (!target.mkdirs() && !target.exists()) throw IllegalStateException("Could not create folder.")
                }
                Unit
            }
        }

    suspend fun createTextFile(parentDir: File, rootDir: File, name: String, content: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeName(name)
                val target = confineToRoot(rootDir, File(parentDir, safeName))
                target.writeText(content)
                target
            }
        }

    suspend fun readTextFile(entry: FileEntry): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (entry.source == StorageSource.SAF_TREE) {
                context.contentResolver.openInputStream(entry.pathOrUri.toUri())?.use {
                    it.bufferedReader().readText()
                } ?: throw IllegalStateException("Unable to open file stream.")
            } else {
                File(entry.pathOrUri).readText()
            }
        }
    }

    suspend fun writeTextFile(entry: FileEntry, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (entry.source == StorageSource.SAF_TREE) {
                context.contentResolver.openOutputStream(entry.pathOrUri.toUri(), "wt")?.use {
                    it.write(content.toByteArray())
                } ?: throw IllegalStateException("Unable to write to SAF file.")
            } else {
                File(entry.pathOrUri).writeText(content)
            }
        }
    }

    suspend fun rename(entry: FileEntry, rootDir: File?, newName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeName(newName)
                if (entry.source == StorageSource.SAF_TREE) {
                    val doc = DocumentFile.fromSingleUri(context, entry.pathOrUri.toUri())
                        ?: DocumentFile.fromTreeUri(context, entry.pathOrUri.toUri())
                        ?: throw IllegalStateException("Document not found.")
                    if (!doc.renameTo(safeName)) throw IllegalStateException("Rename is not permitted here.")
                } else {
                    val sourceFile = File(entry.pathOrUri)
                    val parent = sourceFile.parentFile ?: throw IllegalStateException("No parent directory.")
                    val dest = File(parent, safeName)
                    if (rootDir != null) confineToRoot(rootDir, dest)
                    if (!sourceFile.renameTo(dest)) throw IllegalStateException("Could not rename item.")
                }
            }
        }

    suspend fun delete(entry: FileEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (entry.source == StorageSource.SAF_TREE) {
                val doc = DocumentFile.fromSingleUri(context, entry.pathOrUri.toUri())
                    ?: DocumentFile.fromTreeUri(context, entry.pathOrUri.toUri())
                    ?: throw IllegalStateException("Document not found.")
                if (!doc.delete()) throw IllegalStateException("Delete failed or not permitted.")
            } else {
                val file = File(entry.pathOrUri)
                if (!file.deleteRecursively()) throw IllegalStateException("Could not delete item.")
            }
        }
    }

    suspend fun copyOrMoveToFilesystem(
        entry: FileEntry,
        targetDir: File,
        rootDir: File,
        isMove: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeTargetDir = confineToRoot(rootDir, targetDir)
            val dest = confineToRoot(rootDir, File(safeTargetDir, sanitizeName(entry.name)))
            if (entry.source == StorageSource.SAF_TREE) {
                openInputStream(entry).use { input ->
                    FileOutputStream(dest).use { out -> input.copyTo(out) }
                }
                if (isMove) delete(entry).getOrThrow()
            } else {
                val src = File(entry.pathOrUri)
                if (src.absolutePath == dest.absolutePath) return@runCatching
                if (src.isDirectory) {
                    src.copyRecursively(dest, overwrite = true)
                    if (isMove) src.deleteRecursively()
                } else {
                    src.copyTo(dest, overwrite = true)
                    if (isMove) src.delete()
                }
            }
        }
    }

    suspend fun importUriIntoWorkspace(uri: Uri, suggestedName: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dest = confineToRoot(workspaceRoot, File(workspaceRoot, sanitizeName(suggestedName)))
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { out -> input.copyTo(out) }
                } ?: throw IllegalStateException("Unable to read selected document.")
                dest
            }
        }

    fun openInputStream(entry: FileEntry): InputStream {
        return if (entry.source == StorageSource.SAF_TREE) {
            context.contentResolver.openInputStream(entry.pathOrUri.toUri())
                ?: throw IllegalStateException("Cannot open SAF document.")
        } else {
            FileInputStream(File(entry.pathOrUri))
        }
    }

    fun takePersistablePermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }.onFailure {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
    }

    private fun filterAndSort(items: List<FileEntry>, query: String, sortMode: FileSortMode): List<FileEntry> {
        val trimmed = query.trim().lowercase()
        val filtered = if (trimmed.isEmpty()) items else items.filter { it.name.lowercase().contains(trimmed) }
        val comparator = when (sortMode) {
            FileSortMode.NAME_ASC -> compareBy<FileEntry>({ !it.isDirectory }, { it.name.lowercase() })
            FileSortMode.NAME_DESC -> compareBy<FileEntry>({ !it.isDirectory }).thenByDescending { it.name.lowercase() }
            FileSortMode.DATE_DESC -> compareBy<FileEntry>({ !it.isDirectory }).thenByDescending { it.lastModifiedMs }
            FileSortMode.SIZE_DESC -> compareBy<FileEntry>({ !it.isDirectory }).thenByDescending { it.sizeBytes }
            FileSortMode.TYPE -> compareBy<FileEntry>({ !it.isDirectory }, { it.mimeType }, { it.name.lowercase() })
        }
        return filtered.sortedWith(comparator)
    }

    private fun confineToRoot(root: File, candidate: File): File {
        val canonicalRoot = root.canonicalFile
        val canonicalTarget = candidate.canonicalFile
        val rootPath = canonicalRoot.path.trimEnd(File.separatorChar)
        val targetPath = canonicalTarget.path
        require(targetPath == rootPath || targetPath.startsWith("$rootPath${File.separatorChar}")) {
            "Access outside the permitted directory is blocked."
        }
        return canonicalTarget
    }

    private fun sanitizeName(name: String): String {
        val cleaned = name.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
        require(cleaned.isNotEmpty() && cleaned != "." && cleaned != "..") { "Invalid file name." }
        return cleaned
    }

    companion object {
        fun guessMime(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: when (ext) {
                    "pdf" -> "application/pdf"
                    "txt", "md", "log", "json", "xml", "csv" -> "text/plain"
                    "mp4", "mkv", "webm" -> "video/$ext"
                    "mp3", "m4a", "wav", "flac" -> "audio/$ext"
                    else -> "application/octet-stream"
                }
        }
    }
}
