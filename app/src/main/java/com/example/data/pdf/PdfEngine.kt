package com.example.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.data.model.PdfSearchHit
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Full PDF Studio engine backed by PDFBox-Android for document edits and native PdfRenderer
 * for crisp, hardware-friendly page previews on Android TV.
 * Works on a working copy inside cacheDir so original files are never corrupted.
 */
class PdfEngine(private val context: Context) {

    private val workDir: File by lazy {
        File(context.cacheDir, "pdf_studio").apply { mkdirs() }
    }

    suspend fun loadFromUri(uri: Uri, displayName: String): Result<Pair<File, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = displayName.ifBlank { "document.pdf" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val workingCopy = File(workDir, "active_${System.currentTimeMillis()}_$safeName")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(workingCopy).use { out -> input.copyTo(out) }
                } ?: throw IllegalStateException("Cannot open selected PDF stream.")
                val pages = getPageCount(workingCopy)
                workingCopy to pages
            }
        }

    suspend fun loadFromFile(source: File): Result<Pair<File, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val workingCopy = File(workDir, "active_${System.currentTimeMillis()}_${source.name}")
                source.copyTo(workingCopy, overwrite = true)
                val pages = getPageCount(workingCopy)
                workingCopy to pages
            }
        }

    suspend fun renderPage(file: File, pageIndex: Int, targetWidthPx: Int = 1280): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val safeIdx = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        renderer.openPage(safeIdx).use { page ->
                            val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                            val height = (page.height * scale).toInt().coerceIn(200, 2200)
                            val bitmap = Bitmap.createBitmap(targetWidthPx.coerceIn(200, 2000), height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                }
            }
        }

    suspend fun searchText(file: File, query: String): Result<List<PdfSearchHit>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val q = query.trim()
                if (q.isEmpty()) return@runCatching emptyList()
                val hits = mutableListOf<PdfSearchHit>()
                PDDocument.load(file).use { doc ->
                    val stripper = PDFTextStripper()
                    for (i in 1..doc.numberOfPages) {
                        stripper.startPage = i
                        stripper.endPage = i
                        val text = stripper.getText(doc) ?: ""
                        val idx = text.lowercase().indexOf(q.lowercase())
                        if (idx >= 0) {
                            val start = (idx - 32).coerceAtLeast(0)
                            val end = (idx + q.length + 52).coerceAtMost(text.length)
                            val snippet = text.substring(start, end).replace('\n', ' ').trim()
                            hits.add(PdfSearchHit(pageIndex = i - 1, snippet = snippet))
                        }
                    }
                }
                hits
            }
        }

    suspend fun rotatePage(file: File, pageIndex: Int, deltaDegrees: Int = 90): Result<Int> =
        mutate(file) { doc ->
            val page = doc.getPage(pageIndex.coerceIn(0, doc.numberOfPages - 1))
            val next = ((page.rotation + deltaDegrees) % 360 + 360) % 360
            page.rotation = next
            doc.numberOfPages
        }

    suspend fun addTextNote(file: File, pageIndex: Int, noteTitle: String, noteBody: String): Result<Int> =
        mutate(file) { doc ->
            val page = doc.getPage(pageIndex.coerceIn(0, doc.numberOfPages - 1))
            val box = page.cropBox ?: page.mediaBox
            val annotation = PDAnnotationText().apply {
                titlePopup = noteTitle.ifBlank { "DeskOS Note" }
                contents = noteBody
                name = PDAnnotationText.NAME_NOTE
                rectangle = PDRectangle(box.lowerLeftX + 48f, box.upperRightY - 72f, 28f, 28f)
            }
            page.annotations.add(annotation)
            doc.numberOfPages
        }

    suspend fun addHighlightBand(file: File, pageIndex: Int, caption: String, yFractionFromTop: Float = 0.2f): Result<Int> =
        mutate(file) { doc ->
            val page = doc.getPage(pageIndex.coerceIn(0, doc.numberOfPages - 1))
            val box = page.cropBox ?: page.mediaBox
            val bandHeight = 32f
            val y = box.upperRightY - (box.height * yFractionFromTop.coerceIn(0.08f, 0.9f))
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.35f }
                cs.setGraphicsStateParameters(gs)
                cs.setNonStrokingColor(0.98f, 0.85f, 0.25f)
                cs.addRect(box.lowerLeftX + 36f, y, (box.width - 72f).coerceAtLeast(40f), bandHeight)
                cs.fill()
                if (caption.isNotBlank()) {
                    val gsSolid = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 1.0f }
                    cs.setGraphicsStateParameters(gsSolid)
                    cs.setNonStrokingColor(0.05f, 0.08f, 0.14f)
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 11f)
                    cs.newLineAtOffset(box.lowerLeftX + 44f, y + 10f)
                    cs.showText(caption.take(90).replace(Regex("[^\\x20-\\x7E]"), " "))
                    cs.endText()
                }
            }
            doc.numberOfPages
        }

    suspend fun addBlankPage(file: File, afterIndex: Int): Result<Int> =
        mutate(file) { doc ->
            val refBox = if (doc.numberOfPages > 0) {
                doc.getPage(afterIndex.coerceIn(0, doc.numberOfPages - 1)).mediaBox
            } else {
                PDRectangle.A4
            }
            val newPage = PDPage(refBox)
            if (afterIndex + 1 >= doc.numberOfPages) {
                doc.addPage(newPage)
            } else {
                doc.pages.insertBefore(newPage, doc.getPage(afterIndex + 1))
            }
            doc.numberOfPages
        }

    suspend fun insertImagePage(file: File, imageUri: Uri, afterIndex: Int): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: throw IllegalStateException("Could not decode selected image.")
                val scaled = scaleBitmapIfNeeded(bitmap, 1600)
                PDDocument.load(file).use { doc ->
                    val pageBox = PDRectangle(scaled.width.toFloat(), scaled.height.toFloat())
                    val newPage = PDPage(pageBox)
                    if (afterIndex + 1 >= doc.numberOfPages) {
                        doc.addPage(newPage)
                    } else {
                        doc.pages.insertBefore(newPage, doc.getPage(afterIndex + 1))
                    }
                    val pdImage = runCatching {
                        JPEGFactory.createFromImage(doc, scaled, 0.85f)
                    }.getOrElse {
                        LosslessFactory.createFromImage(doc, scaled)
                    }
                    PDPageContentStream(doc, newPage).use { cs ->
                        cs.drawImage(pdImage, 0f, 0f, pageBox.width, pageBox.height)
                    }
                    val tmp = File(workDir, "tmp_${System.nanoTime()}.pdf")
                    doc.save(tmp)
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                    doc.numberOfPages
                }
            }
        }

    suspend fun deletePage(file: File, pageIndex: Int): Result<Int> =
        mutate(file) { doc ->
            require(doc.numberOfPages > 1) { "Cannot delete the last remaining page of a PDF." }
            doc.removePage(pageIndex.coerceIn(0, doc.numberOfPages - 1))
            doc.numberOfPages
        }

    suspend fun movePage(file: File, fromIndex: Int, toIndex: Int): Result<Int> =
        mutate(file) { doc ->
            val count = doc.numberOfPages
            require(fromIndex in 0 until count && toIndex in 0 until count) { "Page index out of bounds." }
            if (fromIndex == toIndex) return@mutate count
            val targetPage = doc.getPage(fromIndex)
            doc.pages.remove(targetPage)
            if (toIndex >= doc.numberOfPages) {
                doc.pages.add(targetPage)
            } else {
                doc.pages.insertBefore(targetPage, doc.getPage(toIndex))
            }
            doc.numberOfPages
        }

    suspend fun mergeWithUri(baseFile: File, otherUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val otherTmp = File(workDir, "merge_in_${System.nanoTime()}.pdf")
                context.contentResolver.openInputStream(otherUri)?.use { input ->
                    FileOutputStream(otherTmp).use { out -> input.copyTo(out) }
                } ?: throw IllegalStateException("Cannot read second PDF.")
                val mergedTmp = File(workDir, "merged_${System.nanoTime()}.pdf")
                val merger = PDFMergerUtility().apply {
                    addSource(baseFile)
                    addSource(otherTmp)
                    destinationFileName = mergedTmp.absolutePath
                }
                merger.mergeDocuments(MemoryUsageSetting.setupMixed(16 * 1024 * 1024))
                otherTmp.delete()
                mergedTmp.copyTo(baseFile, overwrite = true)
                mergedTmp.delete()
                getPageCount(baseFile)
            }
        }

    suspend fun splitRangeToFile(sourceFile: File, fromPage1Based: Int, toPage1Based: Int, destFile: File): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(sourceFile).use { src ->
                    val max = src.numberOfPages
                    val start = fromPage1Based.coerceIn(1, max)
                    val end = toPage1Based.coerceIn(start, max)
                    PDDocument().use { outDoc ->
                        for (i in start..end) {
                            outDoc.importPage(src.getPage(i - 1))
                        }
                        outDoc.save(destFile)
                        outDoc.numberOfPages
                    }
                }
            }
        }

    suspend fun saveToUri(workingFile: File, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                    workingFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not open destination document for writing.")
                Unit
            }
        }

    suspend fun saveCopyToFile(workingFile: File, destFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                workingFile.copyTo(destFile, overwrite = true)
                destFile
            }
        }

    private suspend fun mutate(file: File, block: (PDDocument) -> Int): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(file).use { doc ->
                    val count = block(doc)
                    val tmp = File(workDir, "tmp_${System.nanoTime()}.pdf")
                    doc.save(tmp)
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                    count
                }
            }
        }

    private fun getPageCount(file: File): Int =
        PDDocument.load(file).use { it.numberOfPages }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h)
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }
}
