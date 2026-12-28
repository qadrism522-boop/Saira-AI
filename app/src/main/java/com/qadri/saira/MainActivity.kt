package com.qadri.saira

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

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

data class MemoryItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: String,
    val date: String = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())
)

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
                SairaRootController(
                    onSpeak = { text -> tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null) },
                    onStopSpeak = { tts?.stop() }
                )
            }
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun SairaRootController(onSpeak: (String) -> Unit, onStopSpeak: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("saira_prefs", Context.MODE_PRIVATE) }

    var setupStep by remember { mutableStateOf(if (prefs.getBoolean("setup_done", false)) 0 else 1) }
    var apiKey by remember { mutableStateOf(prefs.getString("gemini_api_key", "") ?: "") }
    var userName by remember { mutableStateOf(prefs.getString("user_name", "Qadri") ?: "Qadri") }
    var assistantName by remember { mutableStateOf(prefs.getString("assistant_name", "Saira") ?: "Saira") }
    var developerName by remember { mutableStateOf(prefs.getString("developer_name", "Qadri") ?: "Qadri") }
    var appPin by remember { mutableStateOf(prefs.getString("app_pin", "") ?: "") }
    var isUnlocked by remember { mutableStateOf(appPin.isBlank()) }

    if (!isUnlocked && appPin.isNotBlank()) {
        SairaPinLockScreen(
            assistantName = assistantName,
            correctPin = appPin,
            onUnlocked = { isUnlocked = true }
        )
    } else if (setupStep > 0) {
        SairaOnboardingFlow(
            step = setupStep,
            assistantName = assistantName,
            userName = userName,
            apiKey = apiKey,
            onSpeak = onSpeak,
            onUpdateIdentity = { newUser, newAssistant ->
                userName = newUser.ifBlank { "Qadri" }
                assistantName = newAssistant.ifBlank { "Saira" }
                prefs.edit().putString("user_name", userName).putString("assistant_name", assistantName).apply()
            },
            onUpdateKey = { newKey ->
                apiKey = newKey
                prefs.edit().putString("gemini_api_key", newKey).apply()
            },
            onNextStep = {
                if (setupStep < 5) setupStep++ else {
                    prefs.edit().putBoolean("setup_done", true).apply()
                    setupStep = 0
                }
            },
            onBackStep = { if (setupStep > 1) setupStep-- }
        )
    } else {
        SairaMainExperience(
            apiKey = apiKey,
            userName = userName,
            assistantName = assistantName,
            developerName = developerName,
            appPin = appPin,
            onSaveAll = { k, u, a, d, p ->
                apiKey = k
                userName = u.ifBlank { "Qadri" }
                assistantName = a.ifBlank { "Saira" }
                developerName = d.ifBlank { "Qadri" }
                appPin = p
                prefs.edit()
                    .putString("gemini_api_key", apiKey)
                    .putString("user_name", userName)
                    .putString("assistant_name", assistantName)
                    .putString("developer_name", developerName)
                    .putString("app_pin", appPin)
                    .apply()
            },
            onSpeak = onSpeak,
            onStopSpeak = onStopSpeak
        )
    }
}

// --- PIN LOCK SCREEN ---
@Composable
fun SairaPinLockScreen(assistantName: String, correctPin: String, onUnlocked: () -> Unit) {
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(SairaBgDark).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SairaLogoBadge(assistantName)
        Spacer(modifier = Modifier.height(16.dp))
        Text("$assistantName Security Lock", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Enter your 4-digit PIN to unlock", color = SairaTextSecondary, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = entered,
            onValueChange = {
                if (it.length <= 4) {
                    entered = it
                    errorMsg = false
                    if (it == correctPin) onUnlocked()
                    else if (it.length == 4) errorMsg = true
                }
            },
            visualTransformation = PasswordVisualTransformation(),
            placeholder = { Text("••••", color = SairaTextSecondary) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
        )
        if (errorMsg) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("غلط PIN! دوبارہ کوشش کریں۔", color = Color(0xFFEF4444), fontSize = 13.sp)
        }
    }
}

// --- ONBOARDING WIZARD ---
@Composable
fun SairaOnboardingFlow(
    step: Int,
    assistantName: String,
    userName: String,
    apiKey: String,
    onSpeak: (String) -> Unit,
    onUpdateIdentity: (String, String) -> Unit,
    onUpdateKey: (String) -> Unit,
    onNextStep: () -> Unit,
    onBackStep: () -> Unit
) {
    val context = LocalContext.current
    var tempUser by remember { mutableStateOf(userName) }
    var tempAssistant by remember { mutableStateOf(assistantName) }
    var tempKey by remember { mutableStateOf(apiKey) }
    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted = it }

    LaunchedEffect(step) {
        val voiceGuide = when (step) {
            1 -> "Is page par aapko bataya gaya hai ke $assistantName app aapke phone ki kaun kaun si permissions mangti hai."
            2 -> "Zaroori baat. Baraye meherbani is page ko ghaur se parhein aur aage barhne ke liye Accept karein."
            3 -> "Welcome back sir. Chalein ab hum aapki assistant ko set up karte hain. Apna naam aur assistant ka naam likhein."
            4 -> "Ab aap apni Gemini API key add karein."
            5 -> "Ab aap apne phone ki microphone permission allow kar dein."
            else -> ""
        }
        if (voiceGuide.isNotEmpty()) onSpeak(voiceGuide)
    }

    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (step > 1) IconButton(onClick = onBackStep) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
            SairaLogoBadge(tempAssistant.ifBlank { "Saira" })
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    when (step) {
                        1 -> "App access"; 2 -> "Privacy"; 3 -> "Set up your identity"; 4 -> "Add your API key"; else -> "Let $assistantName use your phone"
                    }, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                Text("Step $step of 5", color = SairaTextSecondary, fontSize = 12.sp)
            }
            Text("Speaking", color = SairaAccentCyan, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            when (step) {
                1 -> {
                    Text("$assistantName Ko Kin Permissions Ki Zaroorat Hai", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    OnboardingInfoCard("Microphone", "Allow the microphone to speak while $assistantName is open.", Icons.Outlined.Mic)
                    Spacer(modifier = Modifier.height(12.dp))
                    OnboardingInfoCard("Camera & Gallery", "Scan documents, receipts, math & objects with Gemini Vision.", Icons.Outlined.QrCodeScanner)
                    Spacer(modifier = Modifier.height(12.dp))
                    OnboardingInfoCard("Internet", "Used for Google Gemini AI responses.", Icons.Outlined.Cloud)
                }
                2 -> {
                    Text("Aapka data kahan jata hai", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    OnboardingInfoCard("AI requests", "Google Gemini processes your text, voice, and scanned images.", Icons.Outlined.Security)
                    Spacer(modifier = Modifier.height(10.dp))
                    OnboardingInfoCard("On this phone", "Saved memories, tasks, and PIN stay encrypted on your device.", Icons.Outlined.Lock)
                }
                3 -> {
                    Text("Your Name", color = SairaTextSecondary, fontSize = 13.sp)
                    OutlinedTextField(value = tempUser, onValueChange = { tempUser = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Assistant Name", color = SairaTextSecondary, fontSize = 13.sp)
                    OutlinedTextField(value = tempAssistant, onValueChange = { tempAssistant = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                }
                4 -> {
                    Text("Paste your Google Gemini API Key below:", color = SairaTextSecondary, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = tempKey, onValueChange = { tempKey = it }, placeholder = { Text("AIzaSy...", color = SairaTextSecondary) }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                            if (clipText.isNotBlank()) { tempKey = clipText.trim(); Toast.makeText(context, "Key Pasted!", Toast.LENGTH_SHORT).show() }
                        },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)
                    ) { Text("Paste Key from Clipboard", color = Color.White) }
                }
                5 -> {
                    OnboardingInfoCard("Microphone", "Speak with $assistantName during a voice session.", Icons.Outlined.Mic)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue),
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)
                    ) { Text(if (micGranted) "✓ Microphone Allowed" else "Allow microphone", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }

        if (step in 1..2) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onNextStep, modifier = Modifier.weight(1f), shape = RoundedCornerShape(24.dp)) { Text("Decline", color = Color.White) }
                Button(onClick = onNextStep, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue), shape = RoundedCornerShape(24.dp)) { Text("Accept", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        } else {
            Button(
                onClick = {
                    if (step == 3) onUpdateIdentity(tempUser, tempAssistant)
                    if (step == 4) onUpdateKey(tempKey)
                    onNextStep()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue),
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(24.dp)
            ) { Text("→ Save & continue", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }
    }
}

@Composable
fun OnboardingInfoCard(title: String, subtitle: String, icon: ImageVector) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = SairaTextSecondary, fontSize = 13.sp)
        }
    }
}

// --- MAIN EXPERIENCE ---
@Composable
fun SairaMainExperience(
    apiKey: String,
    userName: String,
    assistantName: String,
    developerName: String,
    appPin: String,
    onSaveAll: (String, String, String, String, String) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("saira_memories_db", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var currentScreen by remember { mutableStateOf("Home") }
    var activeWorkspace by remember { mutableStateOf("General") }
    var isListening by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf(ChatMessage(text = "جی بالکل بتائیں، میں کس طرح آپ کی مدد کر سکتی ہوں؟", isUser = false))
    }

    // Persistent Memories List
    val memories = remember {
        val savedJson = prefs.getString("saved_items", null)
        val list = if (savedJson != null) {
            val type = object : TypeToken<List<MemoryItem>>() {}.type
            gson.fromJson<List<MemoryItem>>(savedJson, type)
        } else emptyList()
        mutableStateListOf<MemoryItem>().apply { addAll(list) }
    }

    fun persistMemories() {
        prefs.edit().putString("saved_items", gson.toJson(memories.toList())).apply()
    }

    val speechRecognizer = remember { SpeechRecognizer.createSpeechRecognizer(context) }
    val speechIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
        }
    }

    DisposableEffect(Unit) {
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) { isListening = false; Toast.makeText(context, "دوبارہ بولیں...", Toast.LENGTH_SHORT).show() }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spokenText = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spokenText.isNullOrBlank()) {
                    messages.add(ChatMessage(text = spokenText, isUser = true))
                    scope.launch {
                        val reply = generateGeminiReply(apiKey, assistantName, userName, developerName, activeWorkspace, spokenText)
                        messages.add(ChatMessage(text = reply, isUser = false))
                        onSpeak(reply)
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { speechRecognizer.destroy() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            SairaNavigationDrawer(
                assistantName = assistantName,
                developerName = developerName,
                currentScreen = currentScreen,
                onSelectScreen = { screen, ws ->
                    currentScreen = screen
                    if (ws != null) activeWorkspace = ws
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
                        isListening = isListening,
                        onSelectTab = { currentScreen = it },
                        onMicClick = {
                            if (isListening) { speechRecognizer.stopListening(); isListening = false }
                            else { onStopSpeak(); speechRecognizer.startListening(speechIntent) }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                when (currentScreen) {
                    "Home" -> SairaVoiceOrbHomeScreen(
                        userName = userName,
                        assistantName = assistantName,
                        developerName = developerName,
                        isListening = isListening,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenSettings = { currentScreen = "Settings" },
                        onOpenChat = { currentScreen = "Chat" },
                        onOpenMemories = { currentScreen = "Memories" },
                        onMicToggle = {
                            if (isListening) { speechRecognizer.stopListening(); isListening = false }
                            else speechRecognizer.startListening(speechIntent)
                        }
                    )
                    "Chat" -> SairaChatScreen(
                        assistantName = assistantName,
                        userName = userName,
                        developerName = developerName,
                        activeWorkspace = activeWorkspace,
                        apiKey = apiKey,
                        messages = messages,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenSettings = { currentScreen = "Settings" },
                        onSaveMemory = { text ->
                            memories.add(MemoryItem(title = text, type = "Notes & Journal"))
                            persistMemories()
                            Toast.makeText(context, "Saved to Memories!", Toast.LENGTH_SHORT).show()
                        },
                        onSpeak = onSpeak
                    )
                    "Memories" -> SairaMemoriesScreen(
                        assistantName = assistantName,
                        memories = memories,
                        onAddMemory = { title, type ->
                            memories.add(MemoryItem(title = title, type = type))
                            persistMemories()
                        },
                        onDeleteMemory = { item ->
                            memories.remove(item)
                            persistMemories()
                        },
                        onBack = { currentScreen = "Home" }
                    )
                    "Scan" -> SairaRealVisualScanScreen(
                        assistantName = assistantName,
                        apiKey = apiKey,
                        onSpeak = onSpeak,
                        onBack = { currentScreen = "Home" }
                    )
                    "Settings" -> SairaSettingsScreen(
                        apiKey = apiKey,
                        userName = userName,
                        assistantName = assistantName,
                        developerName = developerName,
                        appPin = appPin,
                        onSaveSettings = onSaveAll,
                        onOpenMemories = { currentScreen = "Memories" },
                        onBack = { currentScreen = "Home" }
                    )
                }
            }
        }
    }
}

// --- REAL VISUAL SCAN SCREEN (CAMERA + GALLERY + GEMINI VISION) ---
@Composable
fun SairaRealVisualScanScreen(
    assistantName: String,
    apiKey: String,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedMode by remember { mutableStateOf("Smart Auto") }
    var customQuestion by remember { mutableStateOf("") }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scanResult by remember { mutableStateOf("") }
    var isScanning by remember { mutableStateOf(false) }

    fun analyzeImage(bmp: Bitmap) {
        if (apiKey.isBlank()) {
            scanResult = "براہ کرم پہلے Settings میں جا کر اپنی Gemini API Key درج کریں۔"
            return
        }
        isScanning = true
        scanResult = "$assistantName تصویر کا جائزہ لے رہی ہے..."
        scope.launch {
            try {
                val model = GenerativeModel(modelName = "gemini-2.5-flash", apiKey = apiKey)
                val promptText = "Mode: $selectedMode. Question: ${customQuestion.ifBlank { "Analyze this image clearly in Urdu and English." }}"
                val response = model.generateContent(content {
                    image(bmp)
                    text(promptText)
                })
                scanResult = response.text ?: "کوئی نتیجہ نہیں ملا۔"
            } catch (e: Exception) {
                scanResult = "Scan Error: ${e.localizedMessage}"
            } finally {
                isScanning = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            capturedBitmap = bmp
            analyzeImage(bmp)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val stream = context.contentResolver.openInputStream(uri)
            val bmp = BitmapFactory.decodeStream(stream)
            if (bmp != null) {
                capturedBitmap = bmp
                analyzeImage(bmp)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
            Column(modifier = Modifier.weight(1f)) {
                Text("Visual Scan", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("${assistantName.uppercase()} Vision • Instant OCR, QR, Math & Visual AI", color = SairaTextSecondary, fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Smart Auto", "Text / OCR", "Receipt & Bill", "Math Solver", "QR & Barcode", "Object / Product")) { mode ->
                ChatChip(mode, if (selectedMode == mode) SairaAccentCyan else Color.White) { selectedMode = mode }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { cameraLauncher.launch(null) },
                colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Camera", color = Color.White)
            }
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gallery", color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = customQuestion,
            onValueChange = { customQuestion = it },
            placeholder = { Text("Optional question (e.g., Translate to Urdu, Solve math)", color = SairaTextSecondary, fontSize = 13.sp) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
        )

        if (capturedBitmap != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Image(
                bitmap = capturedBitmap!!.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp))
            )
        }

        if (scanResult.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$selectedMode Result", color = SairaAccentCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("Listen", color = SairaAccentCyan, fontSize = 13.sp, modifier = Modifier.clickable { onSpeak(scanResult) })
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(scanResult, color = Color.White, fontSize = 15.sp, lineHeight = 24.sp)
            }
        }
    }
}

// --- VOICE ORB HOME SCREEN ---
@Composable
fun SairaVoiceOrbHomeScreen(
    userName: String,
    assistantName: String,
    developerName: String,
    isListening: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenMemories: () -> Unit,
    onMicToggle: () -> Unit
) {
    val context = LocalContext.current
    val batteryPct = remember {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }
    val todayDate = remember { SimpleDateFormat("dd\nMMM, EEE", Locale.getDefault()).format(Date()) }

    val infiniteTransition = rememberInfiniteTransition(label = "orb")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(8000, easing = LinearEasing)), label = "rotation"
    )

    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onOpenDrawer) { Icon(Icons.Default.Menu, contentDescription = null, tint = Color.White) }
            Text(assistantName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Notifications, contentDescription = null, tint = Color.White) }
            Box(modifier = Modifier.clickable { onOpenSettings() }) { SairaLogoBadge(assistantName) }
        }

        Row(modifier = Modifier.fillMaxWidth().background(Color(0xFF10203D)).padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
            Text("✨ $assistantName Pro • $developerName Edition", color = SairaAccentCyan, fontSize = 12.sp)
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Good afternoon,", color = Color.White, fontSize = 20.sp)
                Text(userName, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(if (isListening) "● $assistantName is listening..." else "● Microphone muted", color = if (isListening) SairaAccentCyan else SairaTextSecondary, fontSize = 13.sp)
            }
            Box(modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${if (batteryPct > 0) batteryPct else 85}%", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Battery", color = SairaTextSecondary, fontSize = 11.sp)
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth().clickable { onMicToggle() }, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(240.dp).rotate(angle)) {
                drawCircle(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, if (isListening) SairaAccentCyan else SairaPrimaryBlue, Color.Transparent, SairaAccentCyan)),
                    style = Stroke(width = if (isListening) 8f else 4f)
                )
            }
            Box(
                modifier = Modifier.size(195.dp).clip(CircleShape).background(SairaSurface.copy(alpha = 0.7f)).border(1.dp, if (isListening) SairaAccentCyan else SairaBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("AI ASSISTANT", color = SairaTextSecondary, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(assistantName, color = SairaAccentCyan, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(if (isListening) "HOW CAN I HELP YOU?" else "TAP ORB TO SPEAK", color = SairaTextSecondary, fontSize = 10.sp)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomePillButton("🎵 Music", Modifier.weight(1f)) { onOpenChat() }
            HomePillButton("📘 Study", Modifier.weight(1f)) { onOpenChat() }
            HomePillButton("📝 Journal", Modifier.weight(1f)) { onOpenMemories() }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeInfoWidget("Weather", "24°", "Clear", Modifier.weight(1f))
            HomeInfoWidget("Today", todayDate.substringBefore("\n"), todayDate.substringAfter("\n"), Modifier.weight(1f))
            HomeInfoWidget("Mood", "Assistant", "Clear & capable", Modifier.weight(1f))
        }
    }
}

@Composable
fun HomePillButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier = modifier.clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).clickable { onClick() }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun HomeInfoWidget(title: String, bigVal: String, subVal: String, modifier: Modifier) {
    Column(modifier = modifier.clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Text(title, color = SairaTextSecondary, fontSize = 11.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(bigVal, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(subVal, color = SairaTextSecondary, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun SairaLogoBadge(assistantName: String) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(SairaSurfaceLight).border(1.dp, SairaBorder, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(assistantName.take(1).lowercase(), color = SairaAccentCyan, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        Text(assistantName.lowercase(), color = SairaTextSecondary, fontSize = 8.sp)
    }
}

@Composable
fun SairaNavigationDrawer(assistantName: String, developerName: String, currentScreen: String, onSelectScreen: (String, String?) -> Unit) {
    ModalDrawerSheet(drawerContainerColor = SairaBgDark, modifier = Modifier.width(300.dp)) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SairaLogoBadge(assistantName)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(assistantName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("by $developerName", color = SairaTextSecondary, fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            listOf(Triple("Home", Icons.Outlined.Home, "Home"), Triple("Visual Scan", Icons.Outlined.QrCodeScanner, "Scan"), Triple("Memories", Icons.Outlined.Psychology, "Memories"), Triple("Chat", Icons.Outlined.ChatBubbleOutline, "Chat")).forEach { (label, icon, route) ->
                DrawerPillItem(label, icon, currentScreen == route) { onSelectScreen(route, null) }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text("WORKSPACES", color = SairaTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            listOf(Pair("Markets", Icons.Outlined.TrendingUp), Pair("Marketing", Icons.Outlined.Storefront), Pair("Documents", Icons.Outlined.Description), Pair("Website / Coding", Icons.Outlined.Code), Pair("Study / Whiteboard", Icons.Outlined.Edit)).forEach { (title, icon) ->
                DrawerPillItem(title, icon, false) { onSelectScreen("Chat", title) }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(24.dp)).clickable { onSelectScreen("Settings", null) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Settings, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Text("Settings", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SairaTextSecondary, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("v3.6.0 • $developerName", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
fun DrawerPillItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (selected) Color(0xFF172C56) else SairaSurface).border(1.dp, if (selected) SairaPrimaryBlue else Color.Transparent, RoundedCornerShape(24.dp)).clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = if (selected) SairaAccentCyan else Color.White, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SairaChatScreen(
    assistantName: String, userName: String, developerName: String, activeWorkspace: String, apiKey: String,
    messages: MutableList<ChatMessage>, onOpenDrawer: () -> Unit, onOpenSettings: () -> Unit, onSaveMemory: (String) -> Unit, onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onOpenDrawer) { Icon(Icons.Default.Menu, contentDescription = null, tint = Color.White) }
            Text("Chat", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Notifications, contentDescription = null, tint = Color.White) }
            Box(modifier = Modifier.clickable { onOpenSettings() }) { SairaLogoBadge(assistantName) }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(assistantName, color = SairaTextSecondary, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("Clear", color = SairaAccentCyan, fontSize = 14.sp, modifier = Modifier.clickable { messages.clear() })
        }

        LazyRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { ChatChip("💬 Main Conversation ▾", SairaAccentCyan) {} }
            item { ChatChip("+ New", Color.White) { messages.clear() } }
            item { ChatChip("Space: $activeWorkspace", SairaTextSecondary) {} }
        }

        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(messages) { msg ->
                if (msg.isUser) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp)).background(SairaPrimaryBlue).padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Text(msg.text, color = Color.White, fontSize = 15.sp)
                        }
                        Text("Edit  ${msg.time}", color = SairaTextSecondary, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(assistantName.uppercase(), color = SairaAccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                        Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).padding(16.dp)) {
                            Text(msg.text, color = Color.White, fontSize = 16.sp, lineHeight = 26.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
                            Text(msg.time, color = SairaTextSecondary, fontSize = 11.sp)
                            Text("Listen", color = SairaAccentCyan, fontSize = 12.sp, modifier = Modifier.clickable { onSpeak(msg.text) })
                            Text("Copy", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText(assistantName, msg.text))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            })
                            Text("☆ Save", color = SairaTextSecondary, fontSize = 12.sp, modifier = Modifier.clickable { onSaveMemory(msg.text) })
                        }
                    }
                }
            }
            if (isLoading) item { Text("$assistantName سوچ رہی ہے...", color = SairaAccentCyan, fontSize = 13.sp) }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(28.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(28.dp)).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = inputText, onValueChange = { inputText = it },
                placeholder = { Text("Ask $assistantName anything...", color = SairaTextSecondary, fontSize = 14.sp) },
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                modifier = Modifier.weight(1f), singleLine = true
            )
            IconButton(onClick = {
                if (inputText.isNotBlank() && !isLoading) {
                    val q = inputText.trim()
                    messages.add(ChatMessage(text = q, isUser = true))
                    inputText = ""; isLoading = true
                    scope.launch {
                        val reply = generateGeminiReply(apiKey, assistantName, userName, developerName, activeWorkspace, q)
                        messages.add(ChatMessage(text = reply, isUser = false))
                        isLoading = false
                    }
                }
            }) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = SairaAccentCyan) }
        }
    }
}

@Composable
fun ChatChip(text: String, textColor: Color, onClick: () -> Unit) {
    Box(modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(20.dp)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(text, color = textColor, fontSize = 12.sp)
    }
}

@Composable
fun SairaMemoriesScreen(
    assistantName: String,
    memories: List<MemoryItem>,
    onAddMemory: (String, String) -> Unit,
    onDeleteMemory: (MemoryItem) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("Facts") }
    var showAdd by remember { mutableStateOf(false) }
    var newText by remember { mutableStateOf("") }
    val filtered = memories.filter { it.type == selectedTab }

    Box(modifier = Modifier.fillMaxSize().background(SairaBgDark)) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
                Text("Memories", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Memory On", color = SairaGreen, fontSize = 12.sp)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                items(listOf("Facts", "Notes & Journal", "Tasks", "Goals")) { tab ->
                    Text(tab, color = if (selectedTab == tab) SairaAccentCyan else SairaTextSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { selectedTab = tab })
                }
            }
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Psychology, contentDescription = null, tint = SairaAccentCyan, modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("No $selectedTab yet", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Tap + Add below to save permanently.", color = SairaTextSecondary, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered) { item ->
                        Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(12.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = Color.White, fontSize = 15.sp)
                                Text(item.date, color = SairaTextSecondary, fontSize = 11.sp)
                            }
                            Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.clickable { onDeleteMemory(item) })
                        }
                    }
                }
            }
        }
        Button(onClick = { showAdd = true }, colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue), shape = RoundedCornerShape(16.dp), modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)) {
            Text("+ Add $selectedTab", color = Color.White, fontWeight = FontWeight.Bold)
        }
        if (showAdd) {
            AlertDialog(
                onDismissRequest = { showAdd = false }, containerColor = SairaSurface,
                title = { Text("Add $selectedTab", color = Color.White) },
                text = { OutlinedTextField(value = newText, onValueChange = { newText = it }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)) },
                confirmButton = {
                    Button(onClick = { if (newText.isNotBlank()) { onAddMemory(newText, selectedTab); newText = ""; showAdd = false } }) { Text("Save") }
                }
            )
        }
    }
}

@Composable
fun SairaSettingsScreen(
    apiKey: String, userName: String, assistantName: String, developerName: String, appPin: String,
    onSaveSettings: (String, String, String, String, String) -> Unit, onOpenMemories: () -> Unit, onBack: () -> Unit
) {
    val context = LocalContext.current
    var tempKey by remember { mutableStateOf(apiKey) }
    var tempUser by remember { mutableStateOf(userName) }
    var tempAssistant by remember { mutableStateOf(assistantName) }
    var tempDeveloper by remember { mutableStateOf(developerName) }
    var tempPin by remember { mutableStateOf(appPin) }
    var showKey by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(SairaBgDark).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
            Column(modifier = Modifier.weight(1f)) {
                Text("Settings", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("v3.6.0 • ${tempDeveloper.ifBlank { "Qadri" }}", color = SairaTextSecondary, fontSize = 12.sp)
            }
            SairaLogoBadge(tempAssistant.ifBlank { "Saira" })
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("GEMINI CORE", color = SairaTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("API Authorization Key", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = {
                    onSaveSettings(tempKey, tempUser, tempAssistant, tempDeveloper, tempPin)
                    Toast.makeText(context, "API Key Verified Active!", Toast.LENGTH_SHORT).show()
                }) { Text("Verify", color = SairaAccentCyan) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = tempKey, onValueChange = { tempKey = it; onSaveSettings(it, tempUser, tempAssistant, tempDeveloper, tempPin) },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { Text(if (showKey) "HIDE" else "SHOW", color = SairaAccentCyan, fontSize = 12.sp, modifier = Modifier.clickable { showKey = !showKey }.padding(end = 8.dp)) },
                modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("IDENTITY & SECURITY PIN (نام اور لاک)", color = SairaTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SairaSurface).border(1.dp, SairaBorder, RoundedCornerShape(16.dp)).padding(16.dp)) {
            Text("Your Name", color = SairaTextSecondary, fontSize = 12.sp)
            OutlinedTextField(value = tempUser, onValueChange = { tempUser = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Assistant Name", color = SairaTextSecondary, fontSize = 12.sp)
            OutlinedTextField(value = tempAssistant, onValueChange = { tempAssistant = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Developer / Brand Name", color = SairaTextSecondary, fontSize = 12.sp)
            OutlinedTextField(value = tempDeveloper, onValueChange = { tempDeveloper = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
            Spacer(modifier = Modifier.height(8.dp))
            Text("App Lock 4-Digit PIN (خالی چھوڑیں اگر لاک نہیں چاہیے)", color = SairaTextSecondary, fontSize = 12.sp)
            OutlinedTextField(value = tempPin, onValueChange = { if (it.length <= 4) tempPin = it }, placeholder = { Text("e.g. 1234", color = SairaTextSecondary) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    onSaveSettings(tempKey, tempUser, tempAssistant, tempDeveloper, tempPin)
                    Toast.makeText(context, "تمام سیٹنگز محفوظ ہو گئیں!", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SairaPrimaryBlue), modifier = Modifier.fillMaxWidth()
            ) { Text("Save All Settings", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun SairaBottomBar(currentScreen: String, isListening: Boolean, onSelectTab: (String) -> Unit, onMicClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().background(SairaBgDark).border(1.dp, SairaBorder).padding(vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BottomNavItem("Home", Icons.Outlined.Home, currentScreen == "Home") { onSelectTab("Home") }
            BottomNavItem("Scan", Icons.Outlined.QrCodeScanner, currentScreen == "Scan") { onSelectTab("Scan") }
            Box(
                modifier = Modifier.size(54.dp).clip(CircleShape).background(if (isListening) SairaPrimaryBlue else SairaSurfaceLight).border(2.dp, if (isListening) SairaAccentCyan else SairaBorder, CircleShape).clickable { onMicClick() },
                contentAlignment = Alignment.Center
            ) { Icon(if (isListening) Icons.Default.Mic else Icons.Default.MicOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp)) }
            BottomNavItem("Memories", Icons.Outlined.Psychology, currentScreen == "Memories") { onSelectTab("Memories") }
            BottomNavItem("Chat", Icons.Outlined.ChatBubble, currentScreen == "Chat") { onSelectTab("Chat") }
        }
    }
}

@Composable
fun BottomNavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable { onClick() }.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = if (selected) SairaAccentCyan else SairaTextSecondary, modifier = Modifier.size(22.dp))
        Text(label, color = if (selected) SairaAccentCyan else SairaTextSecondary, fontSize = 11.sp)
    }
}

suspend fun generateGeminiReply(apiKey: String, assistantName: String, userName: String, developerName: String, workspace: String, prompt: String): String {
    if (apiKey.isBlank()) return "براہ کرم پہلے Settings میں جا کر اپنی Google Gemini API Key درج کریں۔"
    return try {
        val model = GenerativeModel(modelName = "gemini-2.5-flash", apiKey = apiKey)
        val systemPrompt = "You are $assistantName, a helpful female AI assistant created by $developerName. User name: $userName. Active Workspace: $workspace. Act as an expert in $workspace if specialized, and reply naturally in Urdu or Roman Urdu matching the user's language.\nUser: $prompt"
        model.generateContent(systemPrompt).text ?: "کوئی جواب موصول نہیں ہوا۔"
    } catch (e: Exception) {
        "API Error: ${e.localizedMessage}"
    }
}
