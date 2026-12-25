package com.example.ui.apps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.DesktopUiState
import com.example.ui.DesktopViewModel
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextMuted

@Composable
fun PdfStudioWindow(
    ui: DesktopUiState,
    vm: DesktopViewModel,
) {
    val pdf = ui.pdfState
    var searchText by remember { mutableStateOf(pdf.searchQuery) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showHighlightDialog by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }

    val openPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.openPdfFromUri(it) }
    }
    val mergePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.pdfMergeWithUri(it) }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { vm.pdfInsertImagePage(it) }
    }
    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri?.let { vm.pdfSaveToUri(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                modifier = Modifier.testTag("pdf_open_button"),
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open PDF")
            }
            if (pdf.localFilePath != null) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("Search text…") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { vm.pdfSearch(searchText) }) {
                            Icon(Icons.Default.Search, contentDescription = "Search PDF text")
                        }
                    },
                    modifier = Modifier.width(210.dp),
                )
                IconButton(onClick = { vm.pdfGoToPage(pdf.currentPageIndex - 1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                }
                Text("Page ${pdf.currentPageIndex + 1} / ${pdf.pageCount}", style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = { vm.pdfGoToPage(pdf.currentPageIndex + 1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                }
                IconButton(onClick = { vm.pdfSetZoom(pdf.zoom - 0.2f) }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
                }
                IconButton(onClick = { vm.pdfSetZoom(pdf.zoom + 0.2f) }) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
                }
                Spacer(Modifier.weight(1f))
                if (pdf.isDirty) {
                    Text("Unsaved", color = StatusAmber, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Left: Rendered PDF Page Preview
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1A2333))
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    ui.pdfLoading -> CircularProgressIndicator(color = FocusTeal)
                    ui.pdfError != null -> Text(ui.pdfError, color = StatusError, modifier = Modifier.padding(16.dp))
                    pdf.localFilePath == null -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = TextMuted, modifier = Modifier.size(44.dp))
                        Text("Open a PDF to read, search, annotate, reorder, merge, or split.", color = TextMuted)
                    }
                    ui.pdfPageBitmap != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Image(
                                bitmap = ui.pdfPageBitmap.asImageBitmap(),
                                contentDescription = "PDF page ${pdf.currentPageIndex + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth(pdf.zoom.coerceIn(0.6f, 1.0f))
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White),
                            )
                        }
                    }
                }
            }

            // Right: Real PDFBox Editing Tools
            Column(
                modifier = Modifier
                    .width(235.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PanelGlassElevated)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text("PDFBox Editing Tools", style = MaterialTheme.typography.titleSmall)
                pdf.statusMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = FocusTeal)
                }
                val enabled = pdf.localFilePath != null && !ui.pdfLoading

                ToolButton("Rotate +90°", Icons.Default.RotateRight, enabled) { vm.pdfRotateCurrent(90) }
                ToolButton("Add Text Note", Icons.Default.NoteAdd, enabled) { showNoteDialog = true }
                ToolButton("Highlight Band", Icons.Default.Highlight, enabled) { showHighlightDialog = true }
                ToolButton("Insert Blank Page", Icons.AutoMirrored.Filled.NoteAdd, enabled) { vm.pdfAddBlankPage() }
                ToolButton("Insert Image Page", Icons.Default.AddPhotoAlternate, enabled) {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                ToolButton("Move Page Up", Icons.Default.ArrowUpward, enabled && pdf.currentPageIndex > 0) {
                    vm.pdfMoveCurrentPage(-1)
                }
                ToolButton("Move Page Down", Icons.Default.ArrowDownward, enabled && pdf.currentPageIndex < pdf.pageCount - 1) {
                    vm.pdfMoveCurrentPage(1)
                }
                ToolButton("Remove Page", Icons.Default.Delete, enabled && pdf.pageCount > 1) {
                    vm.pdfDeleteCurrentPage()
                }
                ToolButton("Merge PDF…", Icons.Default.MergeType, enabled) {
                    mergePdfLauncher.launch(arrayOf("application/pdf"))
                }
                ToolButton("Split Range…", Icons.AutoMirrored.Filled.CallSplit, enabled) {
                    showSplitDialog = true
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { savePdfLauncher.launch("edited_${pdf.fileName.ifBlank { "document.pdf" }}") },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth().testTag("pdf_save_saf"),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save As (SAF)")
                }
                OutlinedButton(
                    onClick = vm::pdfSaveToWorkspace,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Save to Workspace")
                }

                if (pdf.searchHits.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Search Hits (${pdf.searchHits.size})", style = MaterialTheme.typography.labelMedium)
                    pdf.searchHits.take(6).forEach { hit ->
                        TextButton(onClick = { vm.pdfGoToPage(hit.pageIndex) }) {
                            Text("p.${hit.pageIndex + 1}: ${hit.snippet.take(40)}…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        var title by remember { mutableStateOf("Note") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Add PDF Text Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Annotation text") }, minLines = 3)
                }
            },
            confirmButton = { Button(onClick = { showNoteDialog = false; vm.pdfAddTextNote(title, body) }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") } },
        )
    }

    if (showHighlightDialog) {
        TextInputDialog("Add Highlight Callout", "Optional label on highlight", "", "Apply", { showHighlightDialog = false }) {
            showHighlightDialog = false
            vm.pdfAddHighlight(it)
        }
    }

    if (showSplitDialog) {
        var fromTxt by remember { mutableStateOf("1") }
        var toTxt by remember { mutableStateOf(pdf.pageCount.coerceAtLeast(1).toString()) }
        AlertDialog(
            onDismissRequest = { showSplitDialog = false },
            title = { Text("Split PDF to Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fromTxt, onValueChange = { fromTxt = it }, label = { Text("From page (1–${pdf.pageCount})") }, singleLine = true)
                    OutlinedTextField(value = toTxt, onValueChange = { toTxt = it }, label = { Text("To page") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showSplitDialog = false
                    val from = fromTxt.toIntOrNull() ?: 1
                    val to = toTxt.toIntOrNull() ?: pdf.pageCount
                    vm.pdfSplitToWorkspace(from, to)
                }) { Text("Extract") }
            },
            dismissButton = { TextButton(onClick = { showSplitDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ToolButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
    }
}
