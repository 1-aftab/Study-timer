package com.studytimer.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.studytimer.data.Keys
import com.studytimer.data.Store
import com.studytimer.timer.TimerEngine
import com.studytimer.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val dark = darkColorScheme(primary = Color.White, onPrimary = Color.Black, background = Color.Black, onBackground = Color.White, surface = Color(0xff171717), onSurface = Color.White, surfaceVariant = Color(0xff292929), onSurfaceVariant = Color(0xffb2b2b2), outlineVariant = Color(0xff454545))
private val light = lightColorScheme(primary = Color.Black, onPrimary = Color.White, background = Color.White, onBackground = Color.Black, surface = Color(0xfff5f5f5), onSurface = Color.Black, surfaceVariant = Color(0xffe8e8e8), onSurfaceVariant = Color(0xff606060), outlineVariant = Color(0xffd2d2d2))

private data class Destination(val name: String, val icon: ImageVector)
private val destinations = listOf(
    Destination("Home", Icons.Outlined.Home), Destination("Timer", Icons.Outlined.Timer),
    Destination("Study", Icons.Outlined.School), Destination("History", Icons.Outlined.History), Destination("Settings", Icons.Outlined.Settings)
)

@Composable fun StudyApp() {
    val context = LocalContext.current
    val store = remember { Store(context) }
    val p by store.data.collectAsState(initial = null)
    val prefs = p ?: return
    val scope = rememberCoroutineScope()
    val autoRotate = prefs[Keys.autoRotate] ?: true
    LaunchedEffect(autoRotate) {
        (context as? Activity)?.requestedOrientation = if (autoRotate) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    val isLight = prefs[Keys.theme] == "white"
    LaunchedEffect(isLight) {
        (context as? ComponentActivity)?.enableEdgeToEdge(
            statusBarStyle = if (isLight) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = if (isLight) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
    }
    MaterialTheme(colorScheme = if (isLight) light else dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            if (prefs[Keys.setup] != true) {
                var choice by rememberSaveable { mutableStateOf("black") }
                Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
                    Spacer(Modifier.height(32.dp))
                    StatusPill("WELCOME TO STUDY TIMER")
                    Spacer(Modifier.height(22.dp))
                    Text("A little space\nto focus.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Text("Choose a look that feels right. You can always change it later in settings.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(30.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ThemeChoice("Black", true, choice == "black", Modifier.weight(1f)) { choice = "black" }
                        ThemeChoice("White", false, choice == "white", Modifier.weight(1f)) { choice = "white" }
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { scope.launch { store.edit { it[Keys.theme] = choice; it[Keys.setup] = true } } }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Continue") }
                    Spacer(Modifier.height(32.dp))
                }
            } else {
                var tab by rememberSaveable { mutableStateOf("Home") }
                var now by remember { mutableLongStateOf(0) }
                LaunchedEffect(Unit) { while (true) { now = SystemClock.elapsedRealtime(); delay(100) } }
                val remaining = remember(prefs, now) { Store.remaining(prefs) }
                LaunchedEffect(prefs, remaining) { if (prefs[Keys.running] == true && remaining <= 0) TimerEngine.finish(context) }
                val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
                val content: @Composable (Modifier) -> Unit = { modifier ->
                    Box(modifier.background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                        Column(Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            when (tab) {
                                "Home" -> HomeScreen(prefs, remaining, onNavigate = { tab = it })
                                "Stopwatch" -> StopwatchScreen(store, prefs, now)
                                "Timer" -> CountdownScreen(store, prefs, remaining, false)
                                "Study" -> CountdownScreen(store, prefs, remaining, true)
                                "History" -> HistoryScreen(store, prefs)
                                "Settings" -> SettingsScreen(store, prefs)
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                if (landscape) {
                    Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            destinations.forEach { item -> NavigationRailItem(selected = tab == item.name || (tab == "Stopwatch" && item.name == "Home"), onClick = { tab = item.name }, icon = { Icon(item.icon, null) }, label = { Text(item.name) }) }
                        }
                        content(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        content(Modifier.weight(1f).fillMaxWidth())
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                            destinations.forEach { item -> NavigationBarItem(selected = tab == item.name || (tab == "Stopwatch" && item.name == "Home"), onClick = { tab = item.name }, icon = { Icon(item.icon, null) }, label = { Text(item.name, maxLines = 1) }, alwaysShowLabel = true) }
                        }
                    }
                }
            }
            }
        }
    }
}
