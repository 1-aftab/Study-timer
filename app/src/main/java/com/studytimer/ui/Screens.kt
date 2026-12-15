package com.studytimer.ui

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import com.studytimer.data.Keys
import com.studytimer.data.Store
import com.studytimer.timer.TimerEngine
import com.studytimer.ui.components.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private fun clock(ms: Long): String { val s = ms.coerceAtLeast(0) / 1000; return "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) }
private fun records(raw: String): List<JSONObject> = try { val a = JSONArray(raw); (0 until a.length()).map { a.getJSONObject(it) }.reversed() } catch (_: Exception) { emptyList() }
private fun dayStart(): Long = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
private fun weekStart(): Long = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, firstDayOfWeek); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

@Composable fun HomeScreen(p: Preferences, remaining: Long, onNavigate: (String) -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val all = records(p[Keys.history] ?: "[]")
    val today = all.filter { it.optLong("date") >= dayStart() }.sumOf { it.optLong("duration") }
    PageHeader("Make time to focus.", "A little progress adds up, one session at a time.")
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.AutoStories)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("TODAY'S STUDY TIME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(clock(today), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = { onNavigate("Study") }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Start a study session")
        }
    }
    SectionHeading("Your timers")
    Panel {
        SettingLink(Icons.Outlined.Timer, if (p[Keys.study] == true) "Study session" else "Countdown timer", if (p[Keys.running] == true) "Running · ${clock(remaining)} remaining" else if (remaining > 0) "Paused · ${clock(remaining)} remaining" else "Set a timer and get started") { onNavigate(if (p[Keys.study] == true) "Study" else "Timer") }
        HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
        SettingLink(Icons.Outlined.AvTimer, "Stopwatch", if (p[Keys.swRunning] == true) "Running · ${clock(Store.elapsed(p))}" else "Track time at your own pace") { onNavigate("Stopwatch") }
    }
    SectionHeading("Quick start")
    Text("Tap a duration to start a countdown.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Presets { scope.launch { TimerEngine.start(context, it * 60_000L, false, ""); onNavigate("Timer") } }
    if (Build.VERSION.SDK_INT >= 31 && !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
        Panel {
            Text("Keep your alerts on time", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(5.dp)); Text("Allow exact alarms to reduce delays when your device is idle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }) { Text("Allow exact alarms") }
        }
    }
}

@Composable private fun Presets(start: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(5, 10, 15, 25, 30, 45, 60).forEach { n ->
            Surface(onClick = { start(n) }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.width(72.dp).padding(vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$n", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    Text("MIN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable private fun ClockFace(time: String, status: String, progress: Float? = null) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            if (progress != null) CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(), strokeWidth = 5.dp, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            else Box(Modifier.fillMaxSize().border(5.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StatusPill(status.uppercase())
                Spacer(Modifier.height(14.dp))
                Text(time, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 37.sp), fontWeight = FontWeight.Medium, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text("HOURS  :  MIN  :  SEC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable fun StopwatchScreen(store: Store, p: Preferences, now: Long) {
    val scope = rememberCoroutineScope()
    val elapsed = remember(p, now) { Store.elapsed(p) }
    val running = p[Keys.swRunning] == true
    val laps = (p[Keys.laps] ?: "").split(',').mapNotNull { it.toLongOrNull() }
    PageHeader("Stopwatch", "Track time at your own pace.")
    ClockFace(clock(elapsed), if (running) "Running" else if (elapsed > 0) "Paused" else "Ready")
    Text(".%02d".format(elapsed % 1000 / 10), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { scope.launch { store.edit { it[Keys.swAccum] = 0; it[Keys.swRunning] = false; it[Keys.laps] = "" } } }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Reset") }
        Button(onClick = { scope.launch { store.edit { x -> if (x[Keys.swRunning] == true) { x[Keys.swAccum] = Store.elapsed(x); x[Keys.swRunning] = false } else { x[Keys.swBase] = SystemClock.elapsedRealtime(); x[Keys.swBoot] = Store.bootId(); x[Keys.swRunning] = true } } } }, modifier = Modifier.weight(1.3f).height(52.dp)) { Text(if (running) "Pause" else if (elapsed > 0) "Resume" else "Start") }
        OutlinedButton(onClick = { scope.launch { store.edit { x -> x[Keys.laps] = (x[Keys.laps] ?: "") + Store.elapsed(x).toString() + "," } } }, enabled = running, modifier = Modifier.weight(1f).height(52.dp)) { Text("Lap") }
    }
    SectionHeading("Laps")
    Panel {
        if (laps.isEmpty()) Text("Your recorded laps will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        else laps.withIndex().reversed().forEach { (index, lap) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Lap ${index + 1}", Modifier.weight(1f)); Text("${clock(lap)}.${"%02d".format(lap % 1000 / 10)}") }
        }
    }
}

@Composable fun CountdownScreen(store: Store, p: Preferences, remaining: Long, study: Boolean) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var hours by rememberSaveable(study) { mutableStateOf("0") }
    var minutes by rememberSaveable(study) { mutableStateOf((if (study) p[Keys.studyDefault] ?: 25 else p[Keys.timerDefault] ?: 25).toString()) }
    var seconds by rememberSaveable(study) { mutableStateOf("0") }
    var label by rememberSaveable(study) { mutableStateOf("") }
    val ms = ((hours.toLongOrNull() ?: 0).coerceIn(0, 999) * 3600 + (minutes.toLongOrNull() ?: 0).coerceIn(0, 999) * 60 + (seconds.toLongOrNull() ?: 0).coerceIn(0, 999)) * 1000
    val active = p[Keys.running] == true || remaining > 0
    val currentStudy = p[Keys.study] == true
    val duration = p[Keys.duration] ?: 0L
    PageHeader(if (study) "Study session" else "Countdown", if (study) "Set aside time for what matters." else "Set a duration and stay on track.")
    if (active && currentStudy != study) {
        Panel { Text("${if (currentStudy) "A study session" else "A countdown"} is already active.", fontWeight = FontWeight.Medium); Spacer(Modifier.height(6.dp)); Text("Starting another timer will replace it.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
    }
    ClockFace(clock(if (active) remaining else ms), if (p[Keys.running] == true) "Running" else if (active) "Paused" else "Ready", if (active && duration > 0) (remaining.toFloat() / duration).coerceIn(0f, 1f) else 1f)
    if (active) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { scope.launch { TimerEngine.cancel(context) } }, modifier = Modifier.weight(1f).height(52.dp)) { Text(if (currentStudy) "End session" else "Cancel") }
            Button(onClick = { scope.launch { if (p[Keys.running] == true) TimerEngine.pause(context) else TimerEngine.resume(context) } }, modifier = Modifier.weight(1f).height(52.dp)) { Text(if (p[Keys.running] == true) "Pause" else "Resume") }
        }
    }
    SectionHeading(if (active) "Start a new ${if (study) "session" else "timer"}" else "Set your duration")
    Panel {
        if (study) {
            OutlinedTextField(label, { label = it }, label = { Text("Subject or label (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(14.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Hours", hours, { hours = it }, Modifier.weight(1f))
            NumberField("Minutes", minutes, { minutes = it }, Modifier.weight(1f))
            NumberField("Seconds", seconds, { seconds = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = { scope.launch { TimerEngine.start(context, ms, study, label) } }, enabled = ms > 0, modifier = Modifier.fillMaxWidth().height(52.dp)) { Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(if (study) "Start study session" else "Start timer") }
    }
    if (!study) { SectionHeading("Quick start"); Presets { scope.launch { TimerEngine.start(context, it * 60_000L, false, "") } } }
}

@Composable private fun NumberField(label: String, value: String, change: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value, { if (it.length <= 3 && it.all(Char::isDigit)) change(it) }, modifier = modifier, label = { Text(label, maxLines = 1) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp))
}

@Composable fun HistoryScreen(store: Store, p: Preferences) {
    val scope = rememberCoroutineScope(); val all = records(p[Keys.history] ?: "[]")
    val completed = all.filter { it.optBoolean("completed") }
    var confirmClear by remember { mutableStateOf(false) }
    PageHeader("Your history", "A simple look at the time you've put in.")
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) { Text("THIS WEEK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(8.dp)); Text(clock(all.filter { it.optLong("date") >= weekStart() }.sumOf { it.optLong("duration") }), style = MaterialTheme.typography.titleLarge) }
            Column(Modifier.weight(1f)) { Text("COMPLETED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(8.dp)); Text("${completed.size} sessions", style = MaterialTheme.typography.titleLarge) }
        }
        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
        Text("Average session  ·  ${clock(if (completed.isEmpty()) 0 else completed.sumOf { it.optLong("duration") } / completed.size)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
    SectionHeading("Sessions", if (all.isNotEmpty()) "Clear all" else null) { confirmClear = true }
    if (all.isEmpty()) Panel { Text("No sessions yet", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(5.dp)); Text("Finished and ended sessions will show up here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    else all.forEach { item ->
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.MenuBook)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.optString("label").ifBlank { "General Study" }, style = MaterialTheme.typography.titleSmall)
                    Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.optLong("date"))), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { scope.launch { store.edit { x -> val a = JSONArray(); records(x[Keys.history] ?: "[]").asReversed().filter { it.optString("id") != item.optString("id") }.forEach { a.put(it) }; x[Keys.history] = a.toString() } } }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete session") }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(clock(item.optLong("duration")), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                StatusPill(if (item.optBoolean("completed")) "Completed" else "Ended early")
            }
        }
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false }, title = { Text("Clear session history?") }, text = { Text("This permanently deletes all saved sessions.") }, confirmButton = { TextButton(onClick = { scope.launch { store.edit { it[Keys.history] = "[]" } }; confirmClear = false }) { Text("Clear history") } }, dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
}

@Composable fun SettingsScreen(store: Store, p: Preferences) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var timer by rememberSaveable { mutableStateOf((p[Keys.timerDefault] ?: 25).toString()) }
    var study by rememberSaveable { mutableStateOf((p[Keys.studyDefault] ?: 25).toString()) }
    var confirmReset by remember { mutableStateOf(false) }
    PageHeader("Settings", "Make Study Timer work for you.")
    SectionHeading("Appearance")
    Panel {
        Text("Choose your theme", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp)); Text("A clear view, day or night.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ThemeChoice("Black", true, p[Keys.theme] != "white", Modifier.weight(1f)) { scope.launch { store.edit { it[Keys.theme] = "black" } } }
            ThemeChoice("White", false, p[Keys.theme] == "white", Modifier.weight(1f)) { scope.launch { store.edit { it[Keys.theme] = "white" } } }
        }
        HorizontalDivider(Modifier.padding(vertical = 18.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
        SettingSwitch(Icons.Outlined.ScreenRotation, "Screen rotation", "Allow portrait and landscape", p[Keys.autoRotate] ?: true) { value -> scope.launch { store.edit { it[Keys.autoRotate] = value } } }
    }
    SectionHeading("Timer defaults")
    Panel {
        Text("Starting durations", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp)); Text("Choose the default length for a new timer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField("Timer min", timer, { value -> timer = value; value.toIntOrNull()?.takeIf { it > 0 }?.let { n -> scope.launch { store.edit { it[Keys.timerDefault] = n } } } }, Modifier.weight(1f))
            NumberField("Study min", study, { value -> study = value; value.toIntOrNull()?.takeIf { it > 0 }?.let { n -> scope.launch { store.edit { it[Keys.studyDefault] = n } } } }, Modifier.weight(1f))
        }
    }
    SectionHeading("Completion alerts")
    Panel {
        SettingSwitch(Icons.Outlined.Notifications, "Sound", "Play a sound when time is up", p[Keys.sound] ?: true) { value -> scope.launch { store.edit { it[Keys.sound] = value } } }
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
        SettingSwitch(Icons.Outlined.Vibration, "Vibration", "Vibrate when time is up", p[Keys.vibrate] ?: true) { value -> scope.launch { store.edit { it[Keys.vibrate] = value } } }
        Spacer(Modifier.height(12.dp))
        Text("Device notification and Do Not Disturb settings can affect alerts.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text("Notification settings") }
    }
    SectionHeading("General")
    Panel {
        SettingLink(Icons.Outlined.RestartAlt, "Reset preferences", "Restore your default settings") { confirmReset = true }
        HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(Icons.Outlined.Info)
            Column { Text("About Study Timer", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium); Spacer(Modifier.height(3.dp)); Text("A quiet space to focus · Version 1.0.3", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text("Reset preferences?") }, text = { Text("Theme, rotation, durations and alert preferences will be reset. Your session history will stay.") }, confirmButton = { TextButton(onClick = { scope.launch { store.edit { x -> x.remove(Keys.theme); x.remove(Keys.setup); x.remove(Keys.autoRotate); x.remove(Keys.timerDefault); x.remove(Keys.studyDefault); x.remove(Keys.sound); x.remove(Keys.vibrate) } }; confirmReset = false }) { Text("Reset") } }, dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } })
}
