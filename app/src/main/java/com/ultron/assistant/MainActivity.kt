package com.ultron.assistant

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val Black = Color(0xFF000000)
private val White = Color(0xFFFFFFFF)

private const val CHAT_URL =
    "https://ultron-ai-backend-eq38.vercel.app/api/chat"

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            var showSettings by remember { mutableStateOf(false) }
            var voice by remember { mutableStateOf("") }
            var ttsReady by remember { mutableStateOf(false) }

            var availableVoiceNames by remember {
                mutableStateOf<List<String>>(emptyList())
            }

            val textToSpeech = remember {
                TextToSpeech(this@MainActivity) { result ->
                    ttsReady = result == TextToSpeech.SUCCESS
                }
            }

            DisposableEffect(textToSpeech) {
                onDispose {
                    textToSpeech.stop()
                    textToSpeech.shutdown()
                }
            }

            LaunchedEffect(ttsReady) {
                if (ttsReady) {
                    availableVoiceNames = textToSpeech.voices
                        ?.filter { it.locale.language == "en" }
                        ?.map { it.name }
                        ?.distinct()
                        ?.sorted()
                        ?: emptyList()

                    if (voice.isBlank()) {
                        voice = textToSpeech.defaultVoice?.name
                            ?: availableVoiceNames.firstOrNull().orEmpty()
                    }
                }
            }

            var wakeWord by remember { mutableStateOf(true) }
            var clapWake by remember { mutableStateOf(false) }
            var whiteTheme by remember { mutableStateOf(false) }
            var voiceOutputEnabled by remember { mutableStateOf(true) }

            MaterialTheme {
                val bg = if (whiteTheme) White else Black
                val fg = if (whiteTheme) Black else White

                Box(
                    Modifier
                        .fillMaxSize()
                        .background(bg)
                ) {
                    if (showSettings) {
                        SettingsScreen(
                            foreground = fg,
                            voice = voice,
                            onVoice = { voice = it },
                            availableVoiceNames = availableVoiceNames,
                            textToSpeech = textToSpeech,
                            ttsReady = ttsReady,
                            wakeWord = wakeWord,
                            onWakeWord = { wakeWord = it },
                            clapWake = clapWake,
                            onClapWake = { clapWake = it },
                            whiteTheme = whiteTheme,
                            onTheme = { whiteTheme = it },
                            voiceOutputEnabled = voiceOutputEnabled,
                            onVoiceOutput = { voiceOutputEnabled = it },
                            onBack = { showSettings = false }
                        )
                    } else {
                        HomeScreen(
                            activity = this@MainActivity,
                            foreground = fg,
                            voiceOutputEnabled = voiceOutputEnabled,
                            textToSpeech = textToSpeech,
                            ttsReady = ttsReady,
                            selectedVoice = voice,
                            wakeWordEnabled = wakeWord,
                            onSettings = { showSettings = true }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    activity: MainActivity,
    foreground: Color,
    voiceOutputEnabled: Boolean,
    textToSpeech: TextToSpeech,
    ttsReady: Boolean,
    selectedVoice: String,
    wakeWordEnabled: Boolean,
    onSettings: () -> Unit
) {
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("READY") }
    var loading by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var wakeRestartCounter by remember { mutableStateOf(0) }

    LaunchedEffect(ttsReady, selectedVoice) {
        if (ttsReady) {
            val selected = textToSpeech.voices
                ?.firstOrNull { it.name == selectedVoice }

            if (selected != null) {
                textToSpeech.voice = selected
            } else {
                textToSpeech.language = Locale("en", "IN")
            }
        }
    }

    DisposableEffect(textToSpeech) {
        textToSpeech.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {
                    isSpeaking = true
                    status = "SPEAKING"
                }

                override fun onDone(utteranceId: String?) {
                    isSpeaking = false
                    status = "ONLINE"
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isSpeaking = false
                    status = "VOICE OUTPUT ERROR"
                }
            }
        )
        onDispose { }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()

            if (!spokenText.isNullOrBlank()) {
                message = spokenText
                status = "VOICE INPUT READY"
            }
        }
        wakeRestartCounter++
    }

    fun startVoiceInput() {
        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "Speak to ULTRON"
            )
        }

        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            status = "VOICE INPUT UNAVAILABLE"
        }
    }

    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startVoiceInput()
            } else {
                status = "MICROPHONE PERMISSION DENIED"
            }
        }

    fun requestVoiceInput() {
        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startVoiceInput()
        } else {
            microphonePermissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    DisposableEffect(wakeWordEnabled, wakeRestartCounter) {
        if (!wakeWordEnabled) {
            onDispose { }
        } else if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            status = "SPEECH RECOGNITION UNAVAILABLE"
            onDispose { }
        } else if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            status = "ENABLE MIC PERMISSION FIRST"
            onDispose { }
        } else {
            val recognizer =
                SpeechRecognizer.createSpeechRecognizer(context)

            val handler = Handler(Looper.getMainLooper())
            var disposed = false
            var wakeTriggered = false

            val listenIntent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }

            fun listenAgain() {
                if (!disposed) {
                    handler.postDelayed({
                        if (!disposed) {
                            try {
                                recognizer.startListening(listenIntent)
                                status = "LISTENING FOR HEY ULTRON"
                            } catch (_: Exception) {
                                status = "WAKE WORD LISTENING ERROR"
                            }
                        }
                    }, 700)
                }
            }

            recognizer.setRecognitionListener(
                object : RecognitionListener {

                    override fun onReadyForSpeech(params: Bundle?) {
                        status = "LISTENING FOR HEY ULTRON"
                    }

                    override fun onBeginningOfSpeech() {
                        status = "HEARING YOU"
                    }

                    override fun onRmsChanged(rmsdB: Float) {}

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        status = "PROCESSING WAKE WORD"
                    }

                    override fun onError(error: Int) {
                        if (!wakeTriggered) {
                            listenAgain()
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val phrases = results?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        ).orEmpty()

                        val wakeDetected = phrases.any { phrase ->
                            val normalized = phrase.lowercase(Locale.ROOT)

                            normalized.contains("hey ultron") ||
                                normalized.contains("hey ultra") ||
                                normalized == "ultron"
                        }

                        if (wakeDetected && !disposed) {
                            wakeTriggered = true

                            try {
                                recognizer.cancel()
                            } catch (_: Exception) {
                            }

                            status = "ULTRON ACTIVATED"
                            startVoiceInput()
                        } else {
                            listenAgain()
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) {}
                }
            )

            listenAgain()

            onDispose {
                disposed = true
                handler.removeCallbacksAndMessages(null)

                try {
                    recognizer.cancel()
                    recognizer.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    val messages = remember {
        mutableStateListOf<Pair<String, String>>()
    }

    val transition = rememberInfiniteTransition(label = "orb")

    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(
                18000,
                easing = LinearEasingCompat
            ),
            RepeatMode.Restart
        ),
        label = "rotation"
    )

    val breathe by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            tween(
                2200,
                easing = FastOutSlowInEasing
            ),
            RepeatMode.Reverse
        ),
        label = "breathe"
    )

    fun sendMessage() {
        val userMessage = message.trim()

        if (userMessage.isEmpty() || loading) return

        messages.add("YOU" to userMessage)
        message = ""
        loading = true
        status = "CONNECTING"

        Thread {
            var result = ""
            var error: String? = null
            var connection: HttpURLConnection? = null

            try {
                connection =
                    (URL(CHAT_URL).openConnection()
                        as HttpURLConnection).apply {

                        requestMethod = "POST"
                        connectTimeout = 15000
                        readTimeout = 60000
                        doOutput = true

                        setRequestProperty(
                            "Content-Type",
                            "application/json"
                        )

                        setRequestProperty(
                            "Accept",
                            "application/json"
                        )
                    }

                val payload = JSONObject()
                    .put("message", userMessage)
                    .toString()

                connection.outputStream.use { output ->
                    output.write(
                        payload.toByteArray(Charsets.UTF_8)
                    )
                }

                val responseCode = connection.responseCode

                val responseStream =
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val responseText =
                    responseStream?.bufferedReader()?.use {
                        it.readText()
                    } ?: ""

                val json = JSONObject(responseText)

                if (responseCode in 200..299) {
                    result = json.optString(
                        "reply",
                        "No response received."
                    )
                } else {
                    error = json.optString(
                        "error",
                        "Server error: $responseCode"
                    )
                }

            } catch (e: Exception) {
                error = e.message ?: "Connection failed."
            } finally {
                connection?.disconnect()
            }

            activity.runOnUiThread {
                loading = false

                if (error == null) {
                    messages.add("ULTRON" to result)
                    status = "ONLINE"

                    if (
                        voiceOutputEnabled &&
                        ttsReady &&
                        result.isNotBlank()
                    ) {
                        textToSpeech.speak(
                            result,
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "ultron_reply_${System.currentTimeMillis()}"
                        )
                    }
                } else {
                    messages.add("SYSTEM" to error!!)
                    status = "CONNECTION ERROR"
                }
            }
        }.start()
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(
                horizontal = 20.dp,
                vertical = 12.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))

        Canvas(Modifier.size(180.dp)) {
            drawFibonacciOrb(
                rotation,
                breathe,
                foreground
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            "ULTRON",
            color = foreground,
            fontSize = 18.sp,
            letterSpacing = 5.sp,
            fontFamily = FontFamily.Monospace
        )

        Spacer(Modifier.height(8.dp))

        Text(
            status,
            color = foreground.copy(alpha = 0.7f),
            fontSize = 10.sp,
            letterSpacing = 3.sp,
            fontFamily = FontFamily.Monospace
        )

        Spacer(Modifier.height(12.dp))

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (messages.isEmpty()) {
                Text(
                    "ULTRON SYSTEM READY.\nSEND A MESSAGE TO BEGIN.",
                    color = foreground.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    lineHeight = 19.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            messages.forEach { item ->
                Column {
                    Text(
                        item.first,
                        color = foreground.copy(alpha = 0.55f),
                        fontSize = 9.sp,
                        letterSpacing = 2.sp
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        item.second,
                        color = foreground,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                }
            }

            if (loading) {
                Text(
                    "ULTRON IS THINKING...",
                    color = foreground.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(
                    foreground.copy(alpha = 0.08f)
                )
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = message,
                onValueChange = { message = it },
                modifier = Modifier
                    .weight(1f)
                    .padding(8.dp),
                textStyle = TextStyle(
                    color = foreground,
                    fontSize = 14.sp
                ),
                singleLine = true,
                decorationBox = { inner ->
                    Box {
                        if (message.isEmpty()) {
                            Text(
                                "Message ULTRON...",
                                color = foreground.copy(alpha = 0.4f),
                                fontSize = 13.sp
                            )
                        }
                        inner()
                    }
                }
            )

            Text(
                "MIC",
                color = foreground,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                modifier = Modifier
                    .clickable {
                        requestVoiceInput()
                    }
                    .padding(10.dp)
            )

            if (isSpeaking) {
                Text(
                    "STOP",
                    color = foreground,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    modifier = Modifier
                        .clickable {
                            textToSpeech.stop()
                            isSpeaking = false
                            status = "ONLINE"
                        }
                        .padding(10.dp)
                )
            }

            Text(
                "SEND",
                color = foreground,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                modifier = Modifier
                    .clickable {
                        sendMessage()
                    }
                    .padding(10.dp)
            )
        }

        Text(
            "SETTINGS",
            color = foreground,
            fontSize = 11.sp,
            letterSpacing = 3.sp,
            modifier = Modifier
                .clickable(onClick = onSettings)
                .padding(16.dp)
        )
    }
}

private val LinearEasingCompat =
    androidx.compose.animation.core.LinearEasing

private fun DrawScope.drawFibonacciOrb(
    rotation: Float,
    scale: Float,
    foreground: Color
) {
    val count = 700
    val goldenAngle =
        Math.PI * (3.0 - Math.sqrt(5.0))

    val radius =
        size.minDimension * 0.43f * scale

    val cx = size.width / 2f
    val cy = size.height / 2f

    val cosY = kotlin.math.cos(rotation)
    val sinY = kotlin.math.sin(rotation)
    val tilt = 0.28

    for (i in 0 until count) {
        val y =
            1.0 - (i.toDouble() / (count - 1)) * 2.0

        val ring =
            kotlin.math.sqrt(1.0 - y * y)

        val theta = goldenAngle * i

        val x0 = kotlin.math.cos(theta) * ring
        val z0 = kotlin.math.sin(theta) * ring

        val x1 = x0 * cosY - z0 * sinY
        val z1 = x0 * sinY + z0 * cosY

        val y1 =
            y * kotlin.math.cos(tilt) -
            z1 * kotlin.math.sin(tilt)

        val z2 =
            y * kotlin.math.sin(tilt) +
            z1 * kotlin.math.cos(tilt)

        val perspective =
            1.0 / (1.0 + z2 * 0.30)

        val px =
            cx + (x1 * radius * perspective).toFloat()

        val py =
            cy + (y1 * radius * perspective).toFloat()

        val depth =
            ((z2 + 1.0) / 2.0)
                .toFloat()
                .coerceIn(0f, 1f)

        val dotRadius = 0.65f + depth * 1.05f
        val alpha =
            (0.24f + depth * 0.76f).coerceIn(0f, 1f)

        drawCircle(
            color = foreground.copy(alpha = alpha),
            radius = dotRadius,
            center = Offset(px, py)
        )
    }
}

@Composable
private fun SettingsScreen(
    foreground: Color,
    voice: String,
    onVoice: (String) -> Unit,
    availableVoiceNames: List<String>,
    textToSpeech: TextToSpeech,
    ttsReady: Boolean,
    wakeWord: Boolean,
    onWakeWord: (Boolean) -> Unit,
    clapWake: Boolean,
    onClapWake: (Boolean) -> Unit,
    whiteTheme: Boolean,
    onTheme: (Boolean) -> Unit,
    voiceOutputEnabled: Boolean,
    onVoiceOutput: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = 24.dp,
                vertical = 28.dp
            )
    ) {
        Text(
            "ULTRON",
            color = foreground,
            fontSize = 18.sp,
            letterSpacing = 4.sp
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "SETTINGS",
            color = foreground.copy(alpha = 0.6f),
            fontSize = 11.sp,
            letterSpacing = 2.sp
        )

        Spacer(Modifier.height(24.dp))
        SettingDivider(foreground)

        SettingRow(
            title = "GEMINI API",
            value = "MANAGED ON SERVER",
            foreground = foreground
        ) {}

        SettingDivider(foreground)

        Text(
            "ANDROID TTS VOICES",
            color = foreground,
            fontSize = 12.sp,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(
                top = 18.dp,
                bottom = 8.dp
            )
        )

        Text(
            "SELECTED: ${voice.ifBlank { "LOADING..." }}",
            color = foreground.copy(alpha = 0.65f),
            fontSize = 10.sp,
            lineHeight = 16.sp
        )

        Spacer(Modifier.height(8.dp))

        if (availableVoiceNames.isEmpty()) {
            Text(
                "No English Android voices found. Check your phone's Text-to-speech settings.",
                color = foreground.copy(alpha = 0.55f),
                fontSize = 10.sp,
                lineHeight = 16.sp
            )
        } else {
            availableVoiceNames.forEach { voiceName ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (voiceName == voice) {
                            "✓  $voiceName"
                        } else {
                            voiceName
                        },
                        color = if (voiceName == voice) {
                            foreground
                        } else {
                            foreground.copy(alpha = 0.7f)
                        },
                        fontSize = 11.sp,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                textToSpeech.stop()
                                onVoice(voiceName)
                            }
                            .padding(vertical = 8.dp)
                    )

                    Text(
                        text = "PREVIEW",
                        color = foreground,
                        fontSize = 9.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clickable {
                                if (ttsReady) {
                                    val previewVoice =
                                        textToSpeech.voices
                                            ?.firstOrNull {
                                                it.name == voiceName
                                            }

                                    if (previewVoice != null) {
                                        textToSpeech.stop()
                                        textToSpeech.voice = previewVoice

                                        textToSpeech.speak(
                                            "Hello. This is how I sound as ULTRON.",
                                            TextToSpeech.QUEUE_FLUSH,
                                            null,
                                            "ultron_preview_${System.currentTimeMillis()}"
                                        )
                                    }
                                }
                            }
                            .padding(
                                start = 12.dp,
                                top = 8.dp,
                                bottom = 8.dp
                            )
                    )
                }
            }

            Text(
                "Tap a voice name to select it. Tap PREVIEW to hear it before choosing.",
                color = foreground.copy(alpha = 0.55f),
                fontSize = 10.sp,
                lineHeight = 16.sp
            )
        }

        SettingDivider(foreground)

        ToggleRow(
            "WAKE WORD",
            wakeWord,
            foreground,
            onWakeWord
        )

        Text(
            "When enabled, ULTRON listens for “Hey ULTRON” while this screen is open. After activation, speak your command. Microphone permission is required.",
            color = foreground.copy(alpha = 0.55f),
            fontSize = 10.sp,
            lineHeight = 16.sp
        )

        SettingDivider(foreground)

        ToggleRow(
            "THEME — WHITE",
            whiteTheme,
            foreground,
            onTheme
        )

        SettingDivider(foreground)

        ToggleRow(
            "VOICE OUTPUT",
            voiceOutputEnabled,
            foreground,
            onVoiceOutput
        )

        SettingDivider(foreground)

        SettingRow(
            title = "PHONE CONTROL",
            value = "NOT IMPLEMENTED",
            foreground = foreground
        ) {}

        SettingDivider(foreground)

        ToggleRow(
            "WAKEUP BY CLAP",
            clapWake,
            foreground,
            onClapWake
        )

        SettingDivider(foreground)

        Spacer(Modifier.height(24.dp))

        Text(
            "BACK",
            color = foreground,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            modifier = Modifier
                .clickable(onClick = onBack)
                .padding(vertical = 16.dp)
        )

        Text(
            "Wake detection and phone automation are not active yet. Android system voice is used for spoken replies.",
            color = foreground.copy(alpha = 0.55f),
            fontSize = 11.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    foreground: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            title,
            color = foreground,
            fontSize = 12.sp,
            letterSpacing = 1.5.sp
        )

        Text(
            value,
            color = foreground.copy(alpha = 0.6f),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    foreground: Color,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            title,
            color = foreground,
            fontSize = 12.sp,
            letterSpacing = 1.5.sp
        )

        Switch(
            checked = checked,
            onCheckedChange = onChange
        )
    }
}

@Composable
private fun SettingDivider(foreground: Color) {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                foreground.copy(alpha = 0.16f)
            )
    )
}
