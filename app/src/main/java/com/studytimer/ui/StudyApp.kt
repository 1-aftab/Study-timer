package com.studytimer.ui

import android.app.Activity
import android.app.AlarmManager
import android.content.pm.ActivityInfo
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.*
import com.studytimer.data.*
import com.studytimer.timer.TimerEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val blackScheme = darkColorScheme(primary = Color.White, onPrimary = Color.Black, background = Color.Black, surface = Color(0xff191919), onSurface = Color.White)
private val whiteScheme = lightColorScheme(primary = Color.Black, onPrimary = Color.White, background = Color.White, surface = Color(0xfff3f3f3), onSurface = Color.Black)
private fun clock(ms: Long): String { val s = ms.coerceAtLeast(0) / 1000; return "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) }
private fun records(raw: String): List<org.json.JSONObject> = try { val a = JSONArray(raw); (0 until a.length()).map { a.getJSONObject(it) }.reversed() } catch (_: Exception) { emptyList() }

@Composable fun StudyApp() {
    val context = LocalContext.current; val store = remember { Store(context) }; val scope = rememberCoroutineScope()
    val p by store.data.collectAsState(initial = null)
    val prefs = p ?: return
    val dark = prefs[Keys.theme] != "white"
    val activity = context as? Activity
    val autoRotate = prefs[Keys.autoRotate] ?: true
    LaunchedEffect(activity, autoRotate) {
        activity?.requestedOrientation = if (autoRotate) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    MaterialTheme(colorScheme = if (dark) blackScheme else whiteScheme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (prefs[Keys.setup] != true) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                    Text("Welcome to Study Timer", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp)); Text("Choose a theme to get started.")
                    Spacer(Modifier.height(24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("black" to Color.Black, "white" to Color.White).forEach { (name, color) ->
                            Column(Modifier.weight(1f).border(1.dp, Color.Gray, RoundedCornerShape(8.dp)).clickable { scope.launch { store.edit { it[Keys.theme] = name; it[Keys.setup] = true } } }.background(color, RoundedCornerShape(8.dp)).padding(20.dp)) {
                                Text(if (name == "black") "Black" else "White", color = if (name == "black") Color.White else Color.Black)
                                Spacer(Modifier.height(24.dp)); Text("00:25:00", color = if (name == "black") Color.White else Color.Black)
                            }
                        }
                    }
                }
            } else MainContent(store, prefs)
        }
    }
}

@Composable private fun MainContent(store: Store, p: Preferences) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); var tab by rememberSaveable { mutableStateOf("Home") }; var now by remember { mutableLongStateOf(0) }
    LaunchedEffect(Unit) { while (true) { now = SystemClock.elapsedRealtime(); delay(100) } }
    val remaining = remember(p, now) { Store.remaining(p) }
    LaunchedEffect(p, remaining) { if (p[Keys.running] == true && remaining <= 0) TimerEngine.finish(context) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Home", "Stopwatch", "Timer", "Study", "History", "Settings").forEach { item -> TextButton(onClick = { tab = item }) { Text(item, fontWeight = if (tab == item) FontWeight.Bold else FontWeight.Normal) } }
        }
        HorizontalDivider()
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (tab) {
                "Home" -> {
                    Title("Study Timer"); Text(if (p[Keys.running] == true) "Timer running · ${clock(remaining)}" else if (remaining > 0) "Timer paused · ${clock(remaining)}" else "No active timer")
                    Text("Stopwatch · ${clock(Store.elapsed(p))}")
                    val today = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                    val total = records(p[Keys.history] ?: "[]").filter { it.optLong("date") >= today }.sumOf { it.optLong("duration") }
                    Text("Studied today · ${clock(total)}")
                    Button(onClick = { tab = "Study" }) { Text("Start a study session") }
                    Text("Quick start", style = MaterialTheme.typography.titleMedium)
                    Presets { minutes -> scope.launch { TimerEngine.start(context, minutes * 60_000L, false, "") } }
                    if (Build.VERSION.SDK_INT >= 31 && !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
                        Text("Exact alarms are off. Completion may be delayed by battery restrictions.")
                        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }) { Text("Allow exact alarms") }
                    }
                }
                "Stopwatch" -> {
                    Title("Stopwatch"); Text(clock(Store.elapsed(p)) + ".%02d".format((Store.elapsed(p) % 1000) / 10), fontSize = 38.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { scope.launch { store.edit { x -> if (x[Keys.swRunning] == true) { x[Keys.swAccum] = Store.elapsed(x); x[Keys.swRunning] = false } else { x[Keys.swBase] = SystemClock.elapsedRealtime(); x[Keys.swBoot] = Store.bootId(); x[Keys.swRunning] = true } } } }) { Text(if (p[Keys.swRunning] == true) "Pause" else "Start / Resume") }
                        OutlinedButton(onClick = { scope.launch { store.edit { x -> x[Keys.swAccum] = 0; x[Keys.swRunning] = false; x[Keys.laps] = "" } } }) { Text("Reset") }
                        OutlinedButton(onClick = { scope.launch { store.edit { x -> x[Keys.laps] = (x[Keys.laps] ?: "") + Store.elapsed(x).toString() + "," } } }, enabled = p[Keys.swRunning] == true) { Text("Lap") }
                    }
                    (p[Keys.laps] ?: "").split(',').mapNotNull { it.toLongOrNull() }.reversed().forEachIndexed { i, lap -> Text("Lap ${i + 1}   ${clock(lap)}.${"%02d".format(lap % 1000 / 10)}") }
                }
                "Timer", "Study" -> {
                    val study = tab == "Study"; Title(if (study) "Study session" else "Countdown timer")
                    Text(clock(remaining), fontSize = 42.sp)
                    val duration = p[Keys.duration] ?: 0L
                    LinearProgressIndicator(progress = { if (duration > 0) (remaining.toFloat() / duration).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth())
                    Text(if (p[Keys.running] == true) "Running" else if (remaining > 0) "Paused" else "Ready")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (remaining > 0) Button(onClick = { scope.launch { if (p[Keys.running] == true) TimerEngine.pause(context) else TimerEngine.resume(context) } }) { Text(if (p[Keys.running] == true) "Pause" else "Resume") }
                        OutlinedButton(onClick = { scope.launch { TimerEngine.cancel(context) } }, enabled = remaining > 0) { Text(if (study) "End session" else "Cancel") }
                    }
                    var hours by rememberSaveable(tab) { mutableStateOf("0") }; var minutes by rememberSaveable(tab) { mutableStateOf((if (study) p[Keys.studyDefault] ?: 25 else p[Keys.timerDefault] ?: 25).toString()) }; var seconds by rememberSaveable(tab) { mutableStateOf("0") }; var label by rememberSaveable(tab) { mutableStateOf("") }
                    if (study) OutlinedTextField(label, { label = it }, label = { Text("Subject (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Hours", hours, { hours = it }, Modifier.weight(1f)); NumberField("Minutes", minutes, { minutes = it }, Modifier.weight(1f)); NumberField("Seconds", seconds, { seconds = it }, Modifier.weight(1f))
                    }
                    val ms = ((hours.toLongOrNull() ?: 0).coerceIn(0, 999) * 3600 + (minutes.toLongOrNull() ?: 0).coerceIn(0, 999) * 60 + (seconds.toLongOrNull() ?: 0).coerceIn(0, 999)) * 1000
                    Button(onClick = { scope.launch { TimerEngine.start(context, ms, study, label) } }, enabled = ms > 0) { Text(if (study) "Start session" else "Start timer") }
                    if (!study) { Text("Quick start", style = MaterialTheme.typography.titleMedium); Presets { scope.launch { TimerEngine.start(context, it * 60_000L, false, "") } } }
                }
                "History" -> {
                    Title("Session history"); val all = records(p[Keys.history] ?: "[]")
                    val startWeek = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, firstDayOfWeek); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                    val completed = all.filter { it.optBoolean("completed") }
                    Text("This week · ${clock(all.filter { it.optLong("date") >= startWeek }.sumOf { it.optLong("duration") })}")
                    Text("Completed · ${completed.size}   |   Average · ${clock(if (completed.isEmpty()) 0 else completed.sumOf { it.optLong("duration") } / completed.size)}")
                    if (all.isEmpty()) Text("No sessions yet.")
                    all.forEach { item ->
                        HorizontalDivider(); Text(item.optString("label").ifBlank { "General Study" }, style = MaterialTheme.typography.titleMedium)
                        Text("${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.optLong("date")))} · ${clock(item.optLong("duration"))}")
                        Text(if (item.optBoolean("completed")) "Completed" else "Ended early")
                        TextButton(onClick = { scope.launch { store.edit { x -> val a = JSONArray(); records(x[Keys.history] ?: "[]").asReversed().filter { it.optString("id") != item.optString("id") }.forEach { a.put(it) }; x[Keys.history] = a.toString() } } }) { Text("Delete") }
                    }
                    if (all.isNotEmpty()) OutlinedButton(onClick = { scope.launch { store.edit { it[Keys.history] = "[]" } } }) { Text("Clear history") }
                }
                "Settings" -> SettingsScreen(store, p)
            }
        }
    }
}
@Composable private fun Title(text: String) { Text(text, style = MaterialTheme.typography.headlineMedium) }
@Composable private fun NumberField(label: String, value: String, change: (String) -> Unit, modifier: Modifier = Modifier) { OutlinedTextField(value, { if (it.length <= 3 && it.all(Char::isDigit)) change(it) }, modifier = modifier, label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) }
@Composable private fun Presets(start: (Int) -> Unit) {
    listOf(listOf(5, 10, 15, 25), listOf(30, 45, 60)).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { row.forEach { n -> OutlinedButton(onClick = { start(n) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("$n min") } } } }
}
@Composable private fun SettingsScreen(store: Store, p: Preferences) {
    val scope = rememberCoroutineScope(); Title("Settings"); Text("Appearance", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("black", "white").forEach { theme -> OutlinedButton(onClick = { scope.launch { store.edit { it[Keys.theme] = theme } } }) { Text(theme.replaceFirstChar { it.uppercase() } + if (p[Keys.theme] == theme) " ✓" else "") } } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Allow screen rotation")
            Text("Show the timer in portrait or landscape", style = MaterialTheme.typography.bodySmall)
        }
        Switch(p[Keys.autoRotate] ?: true, { value -> scope.launch { store.edit { it[Keys.autoRotate] = value } } })
    }
    Text("Timer preferences", style = MaterialTheme.typography.titleMedium)
    var timer by remember { mutableStateOf((p[Keys.timerDefault] ?: 25).toString()) }; var study by remember { mutableStateOf((p[Keys.studyDefault] ?: 25).toString()) }
    NumberField("Default timer minutes", timer, { timer = it; it.toIntOrNull()?.takeIf { n -> n > 0 }?.let { n -> scope.launch { store.edit { x -> x[Keys.timerDefault] = n } } } })
    NumberField("Default study minutes", study, { study = it; it.toIntOrNull()?.takeIf { n -> n > 0 }?.let { n -> scope.launch { store.edit { x -> x[Keys.studyDefault] = n } } } })
    Row(verticalAlignment = Alignment.CenterVertically) { Text("Completion sound", Modifier.weight(1f)); Switch(p[Keys.sound] ?: true, { value -> scope.launch { store.edit { it[Keys.sound] = value } } }) }
    Row(verticalAlignment = Alignment.CenterVertically) { Text("Vibration", Modifier.weight(1f)); Switch(p[Keys.vibrate] ?: true, { value -> scope.launch { store.edit { it[Keys.vibrate] = value } } }) }
    Text("Alert sound and vibration are also controlled by Android notification settings.")
    OutlinedButton(onClick = { scope.launch { store.edit { x -> x.remove(Keys.theme); x.remove(Keys.setup); x.remove(Keys.autoRotate); x.remove(Keys.timerDefault); x.remove(Keys.studyDefault); x.remove(Keys.sound); x.remove(Keys.vibrate) } } }) { Text("Reset preferences") }
    Text("Study Timer · Version 1.0.1")
}
