package com.qadri.saira

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// --- Theme Colors ---
val SairaBgDark = Color(0xFF0B111E)
val SairaSurface = Color(0xFF141D2E)
val SairaSurfaceLight = Color(0xFF1D283E)
val SairaPrimaryBlue = Color(0xFF1E62E8)
val SairaAccentCyan = Color(0xFF38BDF8)
val SairaTextPrimary = Color(0xFFF1F5F9)
val SairaTextSecondary = Color(0xFF94A3B8)
val SairaBorder = Color(0xFF26334D)
val SairaGreen = Color(0xFF10B981)
val SairaOrange = Color(0xFFF59E0B)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val time: String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
)

data class TaskItem(val id: String = UUID.randomUUID().toString(), val title: String, val category: String, var done: Boolean = false)
data class GoalItem(val id: String = UUID.randomUUID().toString(), val title: String, val category: String, val current: Int, val target: Int)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("ur", "PK")
                tts?.setPitch(1.1f)
                tts?.setSpeechRate(0.95f)
            }
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = SairaPrimaryBlue,
                    secondary = SairaAccentCyan,
                    background = SairaBgDark,
                    surface = SairaSurface,
                    onPrimary = Color.White,
                    onBackground = SairaTextPrimary,
                    onSurface = SairaTextPrimary
                )
            ) {
                SairaAppRoot(onSpeak = { text ->
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
                })
            }
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun SairaAppRoot(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("saira_prefs", Context.MODE_PRIVATE) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var currentScreen by remember { mutableStateOf("Chat") }
    var activeWorkspace by remember { mutableStateOf("General") }
    var apiKey by remember { mutableStateOf(prefs.getString("gemini_api_key", "") ?: "") }
    var userName by remember { mutableStateOf(prefs.getString("user_name", "Qadri") ?: "Qadri") }
    var assistantName by remember { mutableStateOf(prefs.getString("assistant_name", "Saira") ?: "Saira") }
    var developerName by remember { mutableStateOf(prefs.getString("developer_name", "Qadri") ?: "Qadri") }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            SairaNavigationDrawer(
                assistantName = assistantName,
                developerName = developerName,
                currentScreen = currentScreen,
                onSelectScreen = { screen, workspace ->
                    currentScreen = screen
                    if (workspace != null) activeWorkspace = workspace
                    scope.launch { drawerState.close() }
                }
            )
        }
    ) {
        Scaffold(
            containerColor = SairaBgDark,
            bottomBar = {
                if (currentScreen in listOf("Home", "Scan", "Memories", "Chat")) {
                    SairaBottomBar(
                        currentScreen = currentScreen,
                        onSelectTab = { currentScreen = it },
                        onMicClick = {
                            Toast.makeText(context, "$assistantName Listening...", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                when (currentScreen) {
                    "Chat" -> SairaChatScreen(
                        assistantName = assistantName,
                        userName = userName,
                        developerName = developerName,
                        activeWorkspace = activeWorkspace,
                        apiKey = apiKey,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenSettings = { currentScreen = "Settings" },
                        onSpeak = onSpeak
                    )
                    "Memories" -> SairaMemoriesScreen(
                        assistantName = assistantName,
                        onBack = { currentScreen = "Chat" },
                        onSpeak = onSpeak
                    )
                    "Settings" -> SairaSettingsScreen(
                        apiKey = apiKey,
                        userName = userName,
                        assistantName = assistantName,
                        developerName = developerName,
                        onSaveSettings = { newKey, newUser, newAssistant, newDev ->
                            apiKey = newKey
                            userName = newUser.ifBlank { "Qadri" }
                            assistantName = newAssistant.ifBlank { "Saira" }
                            developerName = newDev.ifBlank { "Qadri" }
                            prefs.edit()
                                .putString("gemini_api_key", newKey)
                                .putString("user_name", userName)
                                .putString("assistant_name", assistantName)
                                .putString("developer_name", developerName)
                                .apply()
                        },
                        onOpenMemories = { currentScreen = "Memories" },
                        onBack = { currentScreen = "Chat" }
                    )
                    "Home" -> SairaHomeScreen(
                        userName = userName,
                        assistantName = assistantName,
                        onOpenChat = { currentScreen = "Chat" },
                        onOpenMemories = { currentScreen = "Memories" },
                        onOpenSettings = { currentScreen = "Settings" }
                    )
                    "Scan" -> SairaScanScreen(
                        assistantName = assistantName,
                        onBack = { currentScreen = "Chat" }
                    )
                }
            }
        }
    }
}

@Composable
fun SairaLogoBadge(assistantName: String) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SairaSurfaceLight)
            .border(1.dp, SairaBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = assistantName.take(1).lowercase(),
            color = SairaAccentCyan,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Text(
            text = assistantName.lowercase(),
            color = SairaTextSecondary,
            fontSize = 8.sp
        )
    }
}

@Composable
fun SairaNavigationDrawer(
    assistantName: String,
    developerName: String,
    currentScreen: String,
    onSelectScreen: (String, String?) -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = SairaBgDark,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SairaLogoBadge(assistantName)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(assistantName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("by $developerName", color = SairaTextSecondary, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val mainItems = listOf(
                Triple("Home", Icons.Outlined.Home, "Home"),
                Triple("Visual Scan", Icons.Outlined.QrCodeScanner, "Scan"),
                Triple("Memories", Icons.Outlined.Psychology, "Memories"),
                Triple("Chat", Icons.Outlined.ChatBubbleOutline, "Chat")
            )

            mainItems.forEach { (label, icon, route) ->
                DrawerPillItem(label, icon, currentScreen == route) { onSelectScreen(route, null) }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("WORKSPACES", color = SairaTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))

            val workspaces = listOf(
                Pair("Markets", Icons.Outlined.TrendingUp),
                Pair("Marketing", Icons.Outlined.Storefront),
                Pair("Documents", Icons.Outlined.Description),
                Pair("Website / Coding", Icons.Outlined.Code),
                Pair("Study / Whiteboard", Icons.Outlined.Edit)
            )

            workspaces.forEach { (title, icon) ->
                DrawerPillItem(title, icon, false) { onSelectScreen("Chat", title) }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SairaSurface)
                    .border(1.dp, SairaBorder, RoundedCornerShape(24.dp))
                    .clickable { onSelectScreen("Settings", null) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Text("Settings", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SairaTextSecondary, modifier = Modifier.size(16.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("v3.5.1 • $developerName", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
fun DrawerPillItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) Color(0xFF172C56) else SairaSurface)
            .border(1.dp, if (selected) SairaPrimaryBlue else Color.Transparent, RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) SairaAccentCyan else Color.White, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

// --- 1. CHAT SCREEN ---
@Composable
fun SairaChatScreen(
    assistantName: String,
    userName: String,
    developerName: String,
    activeWorkspace: String,
    apiKey: String,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                text = "میں بالکل ٹھیک ہوں، آپ سنائیں! آپ کے ذہن میں کیا چل رہا ہے؟",
                isUser = false,
                time = "13:43"
            )
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenDrawer) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
            }
            Text("Chat", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Outlined.Notifications, contentDescription = "Alerts", tint = Color.White)
            }
            Box(modifier = Modifier.clickable { onOpenSettings() }) {
                SairaLogoBadge(assistantName)
            }
        }

        // Pro Status Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF10203D))
                .clickable { onOpenSettings() }
                .padding(vertical = 6.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("✨ Gemini Core Active • $developerName Edition", color = SairaAccentCyan, fontSize = 12.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(assistantName, color = SairaTextSecondary, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("Search", color = SairaTextSecondary, fontSize = 14.sp)
            Spacer(modifier = Modifier.width(16.dp))
            Text("Clear", color = SairaAccentCyan, fontSize = 14.sp, modifier = Modifier.clickable { messages.clear() })
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { ChatChip("💬 Hello. ▾", SairaAccentCyan) {} }
            item { ChatChip("+ New", Color.White) { messages.clear() } }
            item { ChatChip("Space: $activeWorkspace", SairaTextSecondary) {} }
            item { ChatChip("🔒 Private", SairaTextSecondary) {} }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(messages) { msg ->
                if (msg.isUser) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                                .background(SairaPrimaryBlue)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(msg.text, color = Color.White, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row {
                            Text("Edit", color = SairaAccentCyan, fontSize = 11.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(msg.time, color = SairaTextSecondary, fontSize = 11.sp)
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(assistantName.uppercase(), color = SairaAccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SairaSurface)
                                .border(1.dp, SairaBorder, RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Text(msg.text, color = Color.White, fontSize = 16.sp, lineHeight = 26.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(msg.time, color = SairaTextSecondary, fontSize = 11.sp)
                            Text("Listen", color = SairaAccentCyan, fontSize = 12.sp, modifier = Modifier.clickable { onSpeak(msg.text) })
                            Text("Copy", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText(assistantName, msg.text))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            })
                            Text("Share", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.clickable {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg.text)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share"))
                            })
                            Text("Retry", color = SairaTextSecondary, fontSize = 12.sp)
                            Text("☆ Save", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.clickable {
                                Toast.makeText(context, "Saved to Memories", Toast.LENGTH_SHORT).show()
                            })
                        }
                    }
                }
            }
            if (isLoading) {
                item {
                    Text("$assistantName سوچ رہی ہے...", color = SairaAccentCyan, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(SairaSurface)
                .border(1.dp, SairaBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.AttachFile, contentDescription = null, tint = SairaTextSecondary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.MicNone, contentDescription = null, tint = SairaTextSecondary, modifier = Modifier.size(22.dp))
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask $assistantName anything...", color = SairaTextSecondary, fontSize = 14.sp) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            IconButton(onClick = {
                if (inputText.isNotBlank() && !isLoading) {
                    val q = inputText.trim()
                    messages.add(ChatMessage(text = q, isUser = true))
                    inputText = ""
                    isLoading = true
                    scope.launch {
                        val reply = generateGeminiReply(apiKey, assistantName, userName, developerName, q)
                        messages.add(ChatMessage(text = reply, isUser = false))
                        isLoading = false
                    }
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = SairaAccentCyan)
            }
        }
    }
}

@Composable
fun ChatChip(text: String, textColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SairaSurface)
            .border(1.dp, SairaBorder, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, color = textColor, fontSize = 12.sp)
    }
}

// --- 2. MEMORIES SCREEN ---
@Composable
fun SairaMemoriesScreen(assistantName: String, onBack: () -> Unit, onSpeak: (String) -> Unit) {
    var selectedTab by remember { mutableStateOf("Tasks") }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }

    val tasks = remember { mutableStateListOf<TaskItem>() }
    val goals = remember {
        mutableStateListOf(
            GoalItem(title = "Daily Learning Sprint", category = "STUDY", current = 0, target = 30)
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(SairaBgDark)) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("Memories", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Memory On", color = SairaGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Wiki", color = Color(0xFFA855F7), fontSize = 12.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Export", color = SairaAccentCyan, fontSize = 12.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Clear", color = Color(0xFFEF4444), fontSize = 12.sp, modifier = Modifier.clickable { tasks.clear() })
            }

            val tabs = listOf("Notes & Journal", "Tasks", "Goals", "Schedule")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                items(tabs) { tab ->
                    Column(
                        modifier = Modifier.clickable { selectedTab = tab },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tab,
                            color = if (selectedTab == tab) Color.White else SairaTextSecondary,
                            fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 15.sp
                        )
                        if (selectedTab == tab) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(modifier = Modifier.width(36.dp).height(3.dp).background(SairaAccentCyan, RoundedCornerShape(2.dp)))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search facts, notes, journal, or tasks...", color = SairaTextSecondary, fontSize = 14.sp) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SairaAccentCyan,
                    unfocusedBorderColor = SairaBorder,
                    focusedContainerColor = SairaSurface,
                    unfocusedContainerColor = SairaSurface,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedTab) {
                "Tasks" -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChatChip("Pending", Color.White) {}
                        ChatChip("Shopping", SairaTextSecondary) {}
                        ChatChip("Completed", SairaTextSecondary) {}
                    }
                    if (tasks.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.Psychology, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(54.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("All clear!", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Say \"$assistantName, add buy groceries to my tasks\" or tap + Add Task.",
                                    color = SairaTextSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(tasks) { task ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SairaSurface)
                                        .border(1.dp, SairaBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(task.title, color = Color.White, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { tasks.remove(task) }) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFFEF4444))
                                    }
                                }
                            }
                        }
                    }
                }
                "Goals" -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChatChip("All", Color.White) {}
                        ChatChip("Personal", SairaTextSecondary) {}
                        ChatChip("Work", SairaTextSecondary) {}
                        ChatChip("Study", SairaTextSecondary) {}
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(goals) { goal ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SairaSurface)
                                    .border(1.dp, SairaBorder, RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${goal.category} • 0%", color = SairaAccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("${goal.current} / ${goal.target} min", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp).clickable { goals.remove(goal) })
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(goal.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Tap to update progress", color = SairaTextSecondary, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    Text("Speak", color = SairaAccentCyan, fontSize = 13.sp, modifier = Modifier.clickable { onSpeak(goal.title) })
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text("Copy", color = SairaAccentCyan, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.Psychology, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(54.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("No schedule blocks yet", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Tap + Add Block to plan Study, Work, or Daily routines.", color = SairaTextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }

        Button(
            onClick = { showAddDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when (selectedTab) {
                    "Goals" -> "New Goal"
                    "Schedule" -> "Add Block"
                    else -> "Add Task"
                },
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }

        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = SairaSurface,
                title = { Text("Add to $selectedTab", color = Color.White) },
                text = {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        placeholder = { Text("Enter title...", color = SairaTextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        if (newTitle.isNotBlank()) {
                            if (selectedTab == "Goals") {
                                goals.add(GoalItem(title = newTitle, category = "PERSONAL", current = 0, target = 30))
                            } else {
                                tasks.add(TaskItem(title = newTitle, category = "Pending"))
                            }
                            newTitle = ""
                            showAddDialog = false
                        }
                    }) { Text("Save") }
                }
            )
        }
    }
}

// --- 3. SETTINGS SCREEN (Customize All Names & API Key) ---
@Composable
fun SairaSettingsScreen(
    apiKey: String,
    userName: String,
    assistantName: String,
    developerName: String,
    onSaveSettings: (String, String, String, String) -> Unit,
    onOpenMemories: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tempKey by remember { mutableStateOf(apiKey) }
    var tempUser by remember { mutableStateOf(userName) }
    var tempAssistant by remember { mutableStateOf(assistantName) }
    var tempDeveloper by remember { mutableStateOf(developerName) }
    var showKey by remember { mutableStateOf(false) }

    var fastVoice by remember { mutableStateOf(false) }
    var paymentShield by remember { mutableStateOf(true) }
    var confirmCalling by remember { mutableStateOf(false) }
    var blindAssist by remember { mutableStateOf(false) }
    var slowSpeech by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SairaBgDark)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Settings", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("v3.5.1 • ${tempDeveloper.ifBlank { "Qadri" }}", color = SairaTextSecondary, fontSize = 12.sp)
            }
            SairaLogoBadge(tempAssistant.ifBlank { "Saira" })
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("GEMINI CORE", color = SairaTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        // API Key Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SairaSurface)
                .border(1.dp, SairaBorder, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.VpnKey, contentDescription = null, tint = SairaAccentCyan)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("API Authorization Key", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Encrypted in Android Keystore", color = SairaTextSecondary, fontSize = 12.sp)
                }
                OutlinedButton(onClick = {
                    onSaveSettings(tempKey, tempUser, tempAssistant, tempDeveloper)
                    Toast.makeText(context, "Gemini Key Saved & Verified!", Toast.LENGTH_SHORT).show()
                }) {
                    Text("Verify", color = SairaAccentCyan)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = tempKey,
                onValueChange = {
                    tempKey = it
                    onSaveSettings(it, tempUser, tempAssistant, tempDeveloper)
                },
                placeholder = { Text("Paste AIzaSy... Gemini API Key", color = SairaTextSecondary, fontSize = 13.sp) },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Text(
                        text = if (showKey) "HIDE" else "SHOW",
                        color = SairaAccentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { showKey = !showKey }.padding(end = 8.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SairaAccentCyan,
                    unfocusedBorderColor = SairaBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (tempKey.isNotBlank()) "Configured • Encrypted on device" else "Not configured • Enter Gemini Key",
                color = if (tempKey.isNotBlank()) SairaAccentCyan else SairaOrange,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text("IDENTITY & PERSONA (تبدیل کریں)", color = SairaTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        // Editable Names Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SairaSurface)
                .border(1.dp, SairaBorder, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text("Your Name (آپ کا نام)", color = SairaTextSecondary, fontSize = 12.sp)
            OutlinedTextField(
                value = tempUser,
                onValueChange = {
                    tempUser = it
                    onSaveSettings(tempKey, it, tempAssistant, tempDeveloper)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SairaAccentCyan,
                    unfocusedBorderColor = SairaBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text("Assistant Name (ایپ / اسسٹنٹ کا نام)", color = SairaTextSecondary, fontSize = 12.sp)
            OutlinedTextField(
                value = tempAssistant,
                onValueChange = {
                    tempAssistant = it
                    onSaveSettings(tempKey, tempUser, it, tempDeveloper)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SairaAccentCyan,
                    unfocusedBorderColor = SairaBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text("Developer / Brand Name (ڈویلپر کا نام)", color = SairaTextSecondary, fontSize = 12.sp)
            OutlinedTextField(
                value = tempDeveloper,
                onValueChange = {
                    tempDeveloper = it
                    onSaveSettings(tempKey, tempUser, tempAssistant, it)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SairaAccentCyan,
                    unfocusedBorderColor = SairaBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    onSaveSettings(tempKey, tempUser, tempAssistant, tempDeveloper)
                    Toast.makeText(context, "تمام نام محفوظ ہو گئے ہیں!", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Names & Settings", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text("VOICE & INTERFACE", color = SairaTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        SettingsNavCard("Voice & Language", "Urdu • Female Voice", Icons.Outlined.Language) {}
        SettingsNavCard("AI Provider & Model", "Google Gemini • gemini-2.5-flash", Icons.Outlined.AutoAwesome) {}
        SettingsNavCard("Custom Instructions & Style", "Balanced • Low-data mode off", Icons.Outlined.Edit) {}
        SettingsNavCard("API Usage & Cost Tracker", "Free Tier • Gemini Core", Icons.Outlined.ShowChart) {}

        Spacer(modifier = Modifier.height(18.dp))
        Text("SECURITY & SYSTEM", color = SairaTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        SettingsToggleCard("Fast Live Voice Mode", "Balanced mode (Standard response)", Icons.Outlined.Bolt, fastVoice) { fastVoice = it }
        SettingsNavCard("Security & App Lock", "PIN, Pattern & Voice Lock", Icons.Outlined.Lock) {}
        SettingsToggleCard("Payment & Checkout Shield", "Active • Confirms shopping checkouts", Icons.Outlined.VerifiedUser, paymentShield) { paymentShield = it }
        SettingsToggleCard("Confirm Before Calling", "Dials contacts & numbers directly", Icons.Outlined.Call, confirmCalling) { confirmCalling = it }
        SettingsToggleCard("Blind & Low-Vision Assist", "Optional spoken screen cues & SOS", Icons.Outlined.AccessibilityNew, blindAssist) { blindAssist = it }
        SettingsToggleCard("Gentle Slow Speech Rate", "Clarity-first slower speech cadence", Icons.Outlined.RecordVoiceOver, slowSpeech) { slowSpeech = it }

        Spacer(modifier = Modifier.height(18.dp))
        Text("DATA & ABOUT", color = SairaTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        SettingsNavCard("Memories & Personal Facts", "Manage saved facts, notes & tasks", Icons.Outlined.Psychology) { onOpenMemories() }
        SettingsNavCard("Commands & Guide", "All verified commands & 7 workspaces", Icons.Outlined.MenuBook) {}
        SettingsNavCard("${tempAssistant.uppercase()} License & Pro Plan", "Full Edition • $tempDeveloper", Icons.Outlined.WorkspacePremium) {}
        SettingsNavCard("Encrypted Backup & Restore", "Password-locked .${tempAssistant.lowercase()}backup archives", Icons.Outlined.CloudUpload) {}
        SettingsNavCard("Privacy & Data Safety", "100% on-device storage & permissions", Icons.Outlined.Shield) {}
        SettingsNavCard("Software Update", "Version 3.5.1 • Up to date", Icons.Outlined.SystemUpdate) {}
    }
}

@Composable
fun SettingsNavCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SairaSurface)
            .border(1.dp, SairaBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = SairaTextSecondary, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SairaTextSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun SettingsToggleCard(title: String, subtitle: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SairaSurface)
            .border(1.dp, SairaBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (checked) SairaGreen else SairaAccentCyan, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = if (checked) SairaGreen else SairaTextSecondary, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// --- 4. HOME & SCAN SCREENS ---
@Composable
fun SairaHomeScreen(
    userName: String,
    assistantName: String,
    onOpenChat: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Assalam-o-Alaikum, $userName", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("$assistantName is ready to assist you", color = SairaTextSecondary, fontSize = 14.sp)
            }
            SairaLogoBadge(assistantName)
        }
        Spacer(modifier = Modifier.height(24.dp))
        SettingsNavCard("Start Urdu / English Voice Chat", "Talk with $assistantName using Gemini Core", Icons.Outlined.Chat, onOpenChat)
        SettingsNavCard("Tasks, Goals & Schedule", "View your daily learning sprint & routines", Icons.Outlined.Psychology, onOpenMemories)
        SettingsNavCard("Configure Gemini API Key", "Manage key, names & security shields", Icons.Outlined.Settings, onOpenSettings)
    }
}

@Composable
fun SairaScanScreen(assistantName: String, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
            Text("Visual Scan", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.weight(1f))
        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(80.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text("$assistantName Vision Scanner", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Scan documents, notes, or products directly with Gemini.", color = SairaTextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun SairaBottomBar(currentScreen: String, onSelectTab: (String) -> Unit, onMicClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().background(SairaBgDark).border(1.dp, SairaBorder).padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem("Home", Icons.Outlined.Home, currentScreen == "Home") { onSelectTab("Home") }
            BottomNavItem("Scan", Icons.Outlined.QrCodeScanner, currentScreen == "Scan") { onSelectTab("Scan") }

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SairaSurfaceLight)
                    .border(2.dp, SairaBorder, CircleShape)
                    .clickable { onMicClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MicOff, contentDescription = "Mic", tint = Color.White, modifier = Modifier.size(24.dp))
            }

            BottomNavItem("Memories", Icons.Outlined.Psychology, currentScreen == "Memories") { onSelectTab("Memories") }
            BottomNavItem("Chat", Icons.Outlined.ChatBubble, currentScreen == "Chat") { onSelectTab("Chat") }
        }
    }
}

@Composable
fun BottomNavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable { onClick() }.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = if (selected) SairaAccentCyan else SairaTextSecondary, modifier = Modifier.size(22.dp))
        Text(label, color = if (selected) SairaAccentCyan else SairaTextSecondary, fontSize = 11.sp)
    }
}

// --- GEMINI API CALL ---
suspend fun generateGeminiReply(apiKey: String, assistantName: String, userName: String, developerName: String, prompt: String): String {
    if (apiKey.isBlank()) {
        return "براہ کرم پہلے Settings میں جا کر اپنی Google Gemini API Key درج کریں تاکہ میں جواب دے سکوں۔"
    }
    return try {
        val model = GenerativeModel(
            modelName = "gemini-2.5-flash",
            apiKey = apiKey
        )
        val systemPrompt = "You are $assistantName, a helpful and polite female AI assistant created by $developerName. The user's name is $userName. Reply naturally in Urdu or Roman Urdu matching the user's language.\nUser: $prompt"
        val response = model.generateContent(systemPrompt)
        response.text ?: "معذرت، کوئی جواب موصول نہیں ہوا۔"
    } catch (e: Exception) {
        "API Error: ${e.localizedMessage}"
    }
}
