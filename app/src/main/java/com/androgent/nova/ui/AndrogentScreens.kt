package com.androgent.nova.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.androgent.nova.AndrogentAppContainer
import com.androgent.nova.adapters.AppAdapterRegistry
import com.androgent.nova.agent.PendingConfirmation
import com.androgent.nova.inference.PerformanceProfile
import com.androgent.nova.ui.theme.NovaCyan
import com.androgent.nova.ui.theme.NovaEmerald
import com.androgent.nova.ui.theme.NovaIndigo
import kotlinx.coroutines.launch

data class ChatUiMessage(
    val isUser: Boolean,
    val text: String,
    val trace: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndrogentRootApp(
    container: AndrogentAppContainer,
    initialRoute: String,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"
    val engineStatus by container.inferenceEngine.status.collectAsState()

    LaunchedEffect(initialRoute) {
        if (initialRoute != "home" && initialRoute != currentRoute) {
            navController.navigate(initialRoute) { launchSingleTop = true }
        }
    }

    val navItems = listOf(
        Triple("home", "Home", Icons.Default.Home),
        Triple("chat", "Agent", Icons.AutoMirrored.Filled.Chat),
        Triple("voice", "Voice", Icons.Default.Mic),
        Triple("models", "Models", Icons.Default.ModelTraining),
        Triple("settings", "More", Icons.Default.Settings)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ANDROGENT", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "OFFLINE · ${engineStatus.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NovaCyan
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                navItems.forEach { (route, label, icon) ->
                    NavigationBarItem(
                        selected = currentRoute == route,
                        onClick = {
                            navController.navigate(route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") { HomeScreen(container) { navController.navigate(it) } }
            composable("chat") { ConversationScreen(container) }
            composable("voice") { VoiceAssistantScreen(container) }
            composable("models") { ModelManagerScreen(container) }
            composable("integrations") { IntegrationsScreen() }
            composable("tools") { ToolManagerScreen(container) }
            composable("memory") { MemoryScreen(container) }
            composable("permissions") { PermissionsScreen() }
            composable("diagnostics") { DiagnosticsScreen(container) }
            composable("settings") {
                SettingsScreen(
                    container = container,
                    darkTheme = darkTheme,
                    onToggleTheme = onToggleTheme,
                    onNavigate = { navController.navigate(it) }
                )
            }
        }
    }
}

@Composable
private fun AnimatedNovaOrb(isActive: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "orb")
    val scale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (isActive) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "orbScale"
    )
    Box(
        modifier = Modifier
            .size(136.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(NovaCyan.copy(alpha = 0.95f), NovaIndigo.copy(alpha = 0.55f), Color.Transparent)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            Text("N", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = NovaCyan)
        }
    }
}

@Composable
private fun HomeScreen(container: AndrogentAppContainer, onNavigate: (String) -> Unit) {
    val caps = container.capabilities
    val activeProfile by container.inferenceEngine.activeProfile.collectAsState()
    val installedCount = remember { container.applicationManager.listLaunchableApps().size }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedNovaOrb()
                    Spacer(Modifier.height(10.dp))
                    Text("ANDROGENT", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "NOVA — Fully Offline Android AI Agent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onNavigate("chat") }) { Text("Ask Agent") }
                        OutlinedButton(onClick = { onNavigate("voice") }) { Text("Voice Mode") }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Offline Status", fontWeight = FontWeight.SemiBold, color = NovaEmerald)
                    Text("No INTERNET permission in manifest · Airplane-mode ready", style = MaterialTheme.typography.bodySmall)
                    Text("Profile: ${activeProfile.displayName} (rec: ${caps.recommendedProfile.displayName})", style = MaterialTheme.typography.bodySmall)
                    Text("RAM: ${caps.availableRamMb} MB free / ${caps.totalRamMb} MB total · Apps visible: $installedCount", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Text("Command Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        val tiles = listOf(
            Triple("Model Manager", "Qwen3, Gemma 4 & GGUF import", "models" to Icons.Default.ModelTraining),
            Triple("Tool Manager", "${container.toolRegistry.listDefinitions().size} typed local tools", "tools" to Icons.Default.Build),
            Triple("App Integrations", "${AppAdapterRegistry.defaultAdapters.size} adapters", "integrations" to Icons.Default.Apps),
            Triple("Local Memory", "Notes, reminders & privacy export", "memory" to Icons.Default.Memory),
            Triple("Permissions & Privacy", "Zero cloud · Inspect access", "permissions" to Icons.Default.Security),
            Triple("System Diagnostics", "Benchmarks & native status", "diagnostics" to Icons.Default.Speed)
        )
        items(tiles) { (title, subtitle, pair) ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onNavigate(pair.first) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(pair.second, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(title, fontWeight = FontWeight.Medium)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationScreen(container: AndrogentAppContainer) {
    val scope = rememberCoroutineScope()
    val messages = remember {
        mutableStateListOf(
            ChatUiMessage(
                isUser = false,
                text = "Welcome to ANDROGENT (NOVA). I run 100% offline. Try: 'Open YouTube', 'Set alarm 7 am', 'Create a tea cup 3d model', 'Take note Buy milk', or 'Calculate (12 + 8) * 3'."
            )
        )
    }
    var input by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<PendingConfirmation?>(null) }

    pending?.let { conf ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Confirm Action") },
            text = { Text(conf.prompt) },
            confirmButton = {
                Button(onClick = {
                    val call = conf.toolCall
                    pending = null
                    scope.launch {
                        val resp = container.agentOrchestrator.process("", call)
                        messages += ChatUiMessage(false, resp.message, resp.trace.joinToString(" → ") { it.component })
                    }
                }) { Text("Proceed") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pending = null
                    messages += ChatUiMessage(false, "Action cancelled by user.")
                }) { Text("Cancel") }
            }
        )
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            listOf("Open YouTube", "Create a tea cup 3d model", "Calculate 25*4").forEach { chip ->
                AssistChip(onClick = { input = chip }, label = { Text(chip, style = MaterialTheme.typography.labelSmall) })
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.isUser) NovaIndigo else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(msg.text, color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface)
                            if (!msg.trace.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(msg.trace, style = MaterialTheme.typography.labelSmall, color = NovaCyan)
                            }
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask ANDROGENT (EN / ML / Manglish)…") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            IconButton(onClick = {
                val prompt = input.trim()
                if (prompt.isNotBlank()) {
                    input = ""
                    messages += ChatUiMessage(true, prompt)
                    scope.launch {
                        val resp = container.agentOrchestrator.process(prompt)
                        val traceText = resp.trace.joinToString(" → ") { it.component }
                        if (resp.pendingConfirmation != null) {
                            pending = resp.pendingConfirmation
                        }
                        messages += ChatUiMessage(false, resp.message, traceText)
                    }
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = NovaCyan)
            }
        }
    }
}

@Composable
private fun VoiceAssistantScreen(container: AndrogentAppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val asrState by container.asrManager.state.collectAsState()
    var lastReply by remember { mutableStateOf("Tap the microphone to issue an offline voice command.") }
    var selectedLang by remember { mutableStateOf("en-IN") }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            container.asrManager.startListening(selectedLang) { spoken ->
                scope.launch {
                    val resp = container.agentOrchestrator.process(spoken)
                    lastReply = resp.message
                    container.ttsManager.speak(resp.message, selectedLang)
                }
            }
        } else {
            lastReply = "Microphone permission is required for push-to-talk."
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedNovaOrb(isActive = asrState.isListening)
        Spacer(Modifier.height(18.dp))
        Text(asrState.statusMessage, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Malayalam offline TTS available: ${container.ttsManager.malayalamOfflineSupported}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { selectedLang = "en-IN" }, label = { Text(if (selectedLang == "en-IN") "✓ English (IN)" else "English (IN)") })
            AssistChip(onClick = { selectedLang = "ml-IN" }, label = { Text(if (selectedLang == "ml-IN") "✓ മലയാളം" else "മലയാളം") })
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            if (asrState.isListening) {
                container.asrManager.stopListening()
            } else {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    container.asrManager.startListening(selectedLang) { spoken ->
                        scope.launch {
                            val resp = container.agentOrchestrator.process(spoken)
                            lastReply = resp.message
                            container.ttsManager.speak(resp.message, selectedLang)
                        }
                    }
                } else {
                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }) {
            Icon(Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (asrState.isListening) "Stop" else "Push to Talk")
        }
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                if (asrState.finalText.isNotBlank()) Text("Heard: \"${asrState.finalText}\"", fontWeight = FontWeight.Medium)
                Text(lastReply, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ModelManagerScreen(container: AndrogentAppContainer) {
    val scope = rememberCoroutineScope()
    val status by container.inferenceEngine.status.collectAsState()
    val profile by container.inferenceEngine.activeProfile.collectAsState()
    val installed = remember { container.modelManager.listInstalledModelFiles() }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Performance Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PerformanceProfile.entries.forEach { p ->
                    AssistChip(
                        onClick = {
                            scope.launch {
                                val path = container.inferenceEngine.activeModelPath.value ?: ""
                                if (path.isNotBlank()) container.inferenceEngine.loadModel(path, p)
                            }
                        },
                        label = { Text(if (p == profile) "✓ ${p.displayName.substringBefore(" Mode")}" else p.displayName.substringBefore(" Mode")) }
                    )
                }
            }
            Text("Engine: $status · Native llama.cpp compiled: ${container.inferenceEngine.isNativeBackendAvailable()}", style = MaterialTheme.typography.bodySmall)
        }
        item {
            Text("Installed Local Weights (${installed.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (installed.isEmpty()) {
                Text(
                    "No .gguf files found in ${container.modelManager.getModelsDirectory().absolutePath}. Copy verified weights locally using scripts/download_model_instructions.sh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(installed) { file ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(file.name, fontWeight = FontWeight.Medium)
                        Text("${file.length() / (1024 * 1024)} MB", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = { scope.launch { container.inferenceEngine.loadModel(file.absolutePath, profile) } }) {
                        Text("Load")
                    }
                }
            }
        }
        item {
            Text("Recommended Open-Weight Catalog", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(container.modelManager.catalog) { m ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${m.displayName} · ${m.role}", fontWeight = FontWeight.SemiBold)
                    Text("Source: ${m.sourceRepo} · License: ${m.license}", style = MaterialTheme.typography.bodySmall, color = NovaCyan)
                    Text("Size: ~${m.approxSizeMb} MB · Min RAM: ${m.minRamMb} MB · ${m.languages}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun IntegrationsScreen() {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(AppAdapterRegistry.defaultAdapters) { adapter ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(adapter.appName, fontWeight = FontWeight.SemiBold)
                    Text("Method: ${adapter.integrationMethod}", style = MaterialTheme.typography.bodySmall, color = NovaCyan)
                    Text("Actions: ${adapter.supportedActions.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                    Text("Limitation: ${adapter.limitations}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ToolManagerScreen(container: AndrogentAppContainer) {
    val tools = remember { container.toolRegistry.listDefinitions() }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(tools) { tool ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tool.name, fontWeight = FontWeight.SemiBold, color = NovaCyan)
                        Text(if (tool.requiresConfirmation) "Confirmed" else "Direct", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(tool.description, style = MaterialTheme.typography.bodySmall)
                    Text("Category: ${tool.category.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MemoryScreen(container: AndrogentAppContainer) {
    val scope = rememberCoroutineScope()
    val notes by container.memoryRepository.notes.collectAsState(initial = emptyList())
    val reminders by container.memoryRepository.reminders.collectAsState(initial = emptyList())
    var exportedPreview by remember { mutableStateOf<String?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { scope.launch { exportedPreview = container.memoryRepository.exportSummaryJson() } }) {
                    Text("Export JSON")
                }
                OutlinedButton(onClick = { scope.launch { container.memoryRepository.clearConversationHistory() } }) {
                    Text("Clear Chat")
                }
                OutlinedButton(onClick = { scope.launch { container.memoryRepository.wipeAllMemory(); exportedPreview = null } }) {
                    Text("Wipe All")
                }
            }
        }
        exportedPreview?.let { json ->
            item {
                Card(Modifier.fillMaxWidth()) { Text(json, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall) }
            }
        }
        item { Text("Local Notes (${notes.size})", fontWeight = FontWeight.SemiBold) }
        items(notes) { n ->
            Card(Modifier.fillMaxWidth()) { Text(n.content, Modifier.padding(12.dp)) }
        }
        item { Text("Local Reminders (${reminders.size})", fontWeight = FontWeight.SemiBold) }
        items(reminders) { r ->
            Card(Modifier.fillMaxWidth()) { Text(r.title, Modifier.padding(12.dp)) }
        }
    }
}

@Composable
private fun PermissionsScreen() {
    val context = LocalContext.current
    val perms = listOf(
        "android.permission.RECORD_AUDIO" to "Push-to-talk offline voice input",
        "android.permission.CAMERA" to "Optional camera launch",
        "com.android.alarm.permission.SET_ALARM" to "Create alarms and timers"
    )
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("Offline Privacy Guarantee", fontWeight = FontWeight.Bold, color = NovaEmerald)
                    Text("• INTERNET permission: NOT REQUESTED", style = MaterialTheme.typography.bodySmall)
                    Text("• Cloud analytics / telemetry: NONE", style = MaterialTheme.typography.bodySmall)
                    Text("• Background microphone: OFF (explicit push-to-talk only)", style = MaterialTheme.typography.bodySmall)
                    Text("• Arbitrary shell execution: BLOCKED by ToolRegistry", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        items(perms) { (perm, reason) ->
            val granted = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(perm.substringAfterLast('.'), fontWeight = FontWeight.Medium)
                        Text(reason, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(if (granted) "GRANTED" else "DENIED", color = if (granted) NovaEmerald else Color.Gray, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(container: AndrogentAppContainer) {
    val caps = container.capabilities
    val metrics by container.inferenceEngine.lastMetrics.collectAsState()
    val status by container.inferenceEngine.status.collectAsState()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Device Hardware", fontWeight = FontWeight.SemiBold, color = NovaCyan)
                    Text("Primary ABI: ${caps.primaryAbi}")
                    Text("CPU Cores: ${caps.cpuCores}")
                    Text("Total RAM: ${caps.totalRamMb} MB")
                    Text("Available RAM: ${caps.availableRamMb} MB")
                    Text("Android API: ${caps.androidVersion}")
                    Text("Recommended Profile: ${caps.recommendedProfile.displayName}")
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Inference Engine & Benchmarks", fontWeight = FontWeight.SemiBold, color = NovaCyan)
                    Text("Status: $status")
                    Text("Native llama.cpp compiled: ${container.inferenceEngine.isNativeBackendAvailable()}")
                    Text("Model load time: ${metrics.modelLoadTimeMs} ms")
                    Text("First-token latency: ${metrics.firstTokenLatencyMs} ms")
                    Text("Tokens/sec: ${"%.2f".format(metrics.tokensPerSecond)}")
                    Text("Peak JVM RAM delta: ${metrics.peakRamMb} MB")
                    Text("Wake-word status: ${container.wakeWordController.config.engine}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    container: AndrogentAppContainer,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onNavigate: (String) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dark Theme", fontWeight = FontWeight.Medium)
                    Switch(checked = darkTheme, onCheckedChange = { onToggleTheme() })
                }
            }
        }
        val links = listOf(
            "App Integrations" to "integrations",
            "Tool Manager" to "tools",
            "Local Memory & Export" to "memory",
            "Permissions & Privacy Dashboard" to "permissions",
            "System Diagnostics" to "diagnostics"
        )
        items(links) { (label, route) ->
            Card(Modifier.fillMaxWidth().clickable { onNavigate(route) }) {
                Text(label, Modifier.padding(14.dp), fontWeight = FontWeight.Medium)
            }
        }
        item {
            Text(
                "ANDROGENT v0.1.0-alpha · Apache-2.0\nOffline ASR available: ${container.asrManager.isAvailable()} · Malayalam TTS: ${container.ttsManager.malayalamOfflineSupported}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
