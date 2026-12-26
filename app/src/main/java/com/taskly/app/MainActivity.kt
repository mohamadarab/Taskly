package com.taskly.app

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Calendar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        setContent { TasklyApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasklyApp() {
    val context = LocalContext.current
    val db = remember { TaskDatabase.get(context) }
    val tasks by db.tasks().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    var dark by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text("Taskly", fontWeight = FontWeight.Bold) },
                    actions = { TextButton(onClick = { dark = !dark }) { Text(if (dark) "Light" else "Dark") } }
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { editing = null; showEditor = true }) { Icon(Icons.Default.Add, contentDescription = "Add task") }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                Text("Your tasks", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${tasks.count { it.done }} completed · ${tasks.count { !it.done }} remaining", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                if (tasks.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No tasks yet. Tap + to create one.") }
                } else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tasks, key = { it.id }) { task ->
                        TaskCard(task, onToggle = {
                            val changed = task.copy(done = !task.done)
                            if (changed.done) ReminderScheduler.cancel(context, task.id) else ReminderScheduler.schedule(context, changed)
                            kotlinx.coroutines.MainScope().launch { db.tasks().update(changed) }
                        }, onEdit = { editing = task; showEditor = true }, onDelete = {
                            ReminderScheduler.cancel(context, task.id)
                            kotlinx.coroutines.MainScope().launch { db.tasks().delete(task) }
                        })
                    }
                }
            }
        }
        if (showEditor) TaskEditor(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { title, notes, due, reminder ->
                kotlinx.coroutines.MainScope().launch {
                    val item = editing?.copy(title = title, notes = notes, dueAt = due, reminderAt = reminder)
                        ?: TaskEntity(title = title, notes = notes, dueAt = due, reminderAt = reminder)
                    val id = if (editing == null) db.tasks().insert(item) else { db.tasks().update(item); item.id }
                    ReminderScheduler.cancel(context, id)
                    ReminderScheduler.schedule(context, item.copy(id = id))
                    showEditor = false
                }
            }
        )
    }
}

@Composable
fun TaskCard(task: TaskEntity, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = task.done, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(task.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                if (task.notes.isNotBlank()) Text(task.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                task.dueAt?.let { Text("Due: " + formatDate(it), style = MaterialTheme.typography.labelSmall) }
                task.reminderAt?.let { Text("Reminder: " + formatDate(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
        }
    }
}

@Composable
fun TaskEditor(initial: TaskEntity?, onDismiss: () -> Unit, onSave: (String, String, Long?, Long?) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var due by remember { mutableStateOf(initial?.dueAt) }
    var reminder by remember { mutableStateOf(initial?.reminderAt) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New task" else "Edit task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, minLines = 2)
                OutlinedButton(onClick = { pickDateTime(context, due) { due = it } }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (due == null) "Set due date & time" else "Due: ${formatDate(due!!)}")
                }
                OutlinedButton(onClick = { pickDateTime(context, reminder) { reminder = it } }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (reminder == null) "Set reminder" else "Reminder: ${formatDate(reminder!!)}")
                }
                if (reminder != null) TextButton(onClick = { reminder = null }) { Text("Remove reminder") }
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { onSave(title.trim(), notes.trim(), due, reminder) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

fun pickDateTime(context: android.content.Context, current: Long?, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply { if (current != null) timeInMillis = current }
    DatePickerDialog(context, { _, y, m, d ->
        TimePickerDialog(context, { _, h, min ->
            cal.set(y, m, d, h, min, 0); cal.set(Calendar.MILLISECOND, 0); onPicked(cal.timeInMillis)
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
}

fun formatDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
