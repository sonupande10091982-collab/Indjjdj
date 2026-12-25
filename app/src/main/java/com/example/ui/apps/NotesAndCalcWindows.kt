package com.example.ui.apps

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.storage.NoteEntity
import com.example.ui.DesktopUiState
import com.example.ui.DesktopViewModel
import com.example.ui.components.tvFocusable
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusTeal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PanelGlassElevated
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import java.text.DateFormat
import java.util.Date

@Composable
fun NotesWindow(
    notes: List<NoteEntity>,
    vm: DesktopViewModel,
) {
    var editingId by remember { mutableLongStateOf(0L) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier = Modifier
                .width(260.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(PanelGlassElevated)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Saved Notes", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(
                    onClick = { editingId = 0L; title = ""; body = "" },
                    modifier = Modifier.testTag("notes_new_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New note")
                }
            }
            Spacer(Modifier.height(8.dp))
            if (notes.isEmpty()) {
                Text("No saved notes yet.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(notes, key = { it.id }) { note ->
                        val active = editingId == note.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusable(
                                    shape = RoundedCornerShape(10.dp),
                                    focusedBorderColor = FocusTeal,
                                    unfocusedBorderColor = if (active) AccentBlue else OutlineSubtle,
                                    onClick = {
                                        editingId = note.id
                                        title = note.title
                                        body = note.content
                                    },
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                        .format(Date(note.updatedAtMs)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                )
                            }
                            IconButton(onClick = {
                                vm.deleteNote(note)
                                if (editingId == note.id) { editingId = 0L; title = ""; body = "" }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = StatusError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Note title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("notes_title_input"),
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Write your note (stored locally in Room)…") },
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("notes_body_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { vm.saveNote(editingId, title, body) },
                    modifier = Modifier.testTag("notes_save_button"),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Note")
                }
                OutlinedButton(onClick = { editingId = 0L; title = ""; body = "" }) {
                    Text("New Blank")
                }
            }
        }
    }
}

@Composable
fun CalculatorWindow(
    ui: DesktopUiState,
    vm: DesktopViewModel,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PanelGlassElevated)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                .padding(16.dp),
        ) {
            OutlinedTextField(
                value = ui.calcExpression,
                onValueChange = vm::updateCalcExpression,
                label = { Text("Expression") },
                placeholder = { Text("e.g. (24 * 3) + 18") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("calc_input"),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = ui.calcResult,
                fontFamily = MonoFontFamily,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = if (ui.calcIsError) StatusError else FocusTeal,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth().testTag("calc_result"),
            )
        }

        val rows = listOf(
            listOf("7", "8", "9", "÷", "("),
            listOf("4", "5", "6", "×", ")"),
            listOf("1", "2", "3", "-", "%"),
            listOf("0", ".", "C", "+", "="),
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .tvFocusable(
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    when (key) {
                                        "C" -> vm.clearCalc()
                                        "=" -> vm.evaluateCalc()
                                        else -> vm.appendCalcToken(key)
                                    }
                                },
                            )
                            .background(
                                if (key == "=") AccentBlue.copy(alpha = 0.28f)
                                else if (key == "C") StatusError.copy(alpha = 0.2f)
                                else PanelGlassElevated
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = key,
                            fontFamily = MonoFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (key == "C") StatusError else TextPrimary,
                        )
                    }
                }
            }
        }
    }
}
