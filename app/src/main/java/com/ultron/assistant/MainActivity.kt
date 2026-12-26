package com.ultron.assistant

import android.os.Bundle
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Black = Color(0xFF000000)
private val White = Color(0xFFFFFFFF)
private val Gray = Color(0xFF808080)

class MainActivity : ComponentActivity() {
    private lateinit var keyStore: SecureKeyStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keyStore = SecureKeyStore(this)
        setContent {
            var showSettings by remember { mutableStateOf(false) }
            var savedKey by remember { mutableStateOf(keyStore.read().orEmpty()) }
            var voice by remember { mutableStateOf("Kore") }
            var wakeWord by remember { mutableStateOf(true) }
            var clapWake by remember { mutableStateOf(false) }
            var whiteTheme by remember { mutableStateOf(false) }

            MaterialTheme {
                val bg = if (whiteTheme) White else Black
                val fg = if (whiteTheme) Black else White
                Box(Modifier.fillMaxSize().background(bg)) {
                    if (showSettings) {
                        SettingsScreen(
                            foreground = fg,
                            background = bg,
                            initialKey = savedKey,
                            voice = voice,
                            onVoice = { voice = it },
                            wakeWord = wakeWord,
                            onWakeWord = { wakeWord = it },
                            clapWake = clapWake,
                            onClapWake = { clapWake = it },
                            whiteTheme = whiteTheme,
                            onTheme = { whiteTheme = it },
                            onSaveKey = {
                                keyStore.save(it)
                                savedKey = it
                            },
                            onBack = { showSettings = false }
                        )
                    } else {
                        HomeScreen(
                            foreground = fg,
                            onSettings = { showSettings = true },
                            apiKeyPresent = savedKey.isNotBlank()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    foreground: Color,
    onSettings: () -> Unit,
    apiKeyPresent: Boolean
) {
    val transition = rememberInfiniteTransition(label = "orb")
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasingCompat), RepeatMode.Restart),
        label = "rotation"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.94f, targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.weight(1f))
        Canvas(Modifier.size(280.dp)) {
            drawFibonacciOrb(rotation, breathe, foreground)
        }
        Spacer(Modifier.height(30.dp))
        Text(
            text = if (apiKeyPresent) "STANDBY" else "MISSING API KEY",
            color = foreground,
            fontSize = 11.sp,
            letterSpacing = 3.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.weight(1f))
        Text(
            "SETTINGS",
            color = foreground,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            modifier = Modifier.clickable(onClick = onSettings).padding(18.dp)
        )
    }
}

private val LinearEasingCompat = androidx.compose.animation.core.LinearEasing

private fun DrawScope.drawFibonacciOrb(rotation: Float, scale: Float, foreground: Color) {
    val count = 700
    val goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0))
    val radius = size.minDimension * 0.43f * scale
    val cx = size.width / 2f
    val cy = size.height / 2f
    val cosY = kotlin.math.cos(rotation)
    val sinY = kotlin.math.sin(rotation)
    val tilt = 0.28
    for (i in 0 until count) {
        val y = 1.0 - (i.toDouble() / (count - 1)) * 2.0
        val ring = kotlin.math.sqrt(1.0 - y * y)
        val theta = goldenAngle * i
        val x0 = kotlin.math.cos(theta) * ring
        val z0 = kotlin.math.sin(theta) * ring
        val x1 = x0 * cosY - z0 * sinY
        val z1 = x0 * sinY + z0 * cosY
        val y1 = y * kotlin.math.cos(tilt) - z1 * kotlin.math.sin(tilt)
        val z2 = y * kotlin.math.sin(tilt) + z1 * kotlin.math.cos(tilt)
        val perspective = 1.0 / (1.0 + z2 * 0.30)
        val px = cx + (x1 * radius * perspective).toFloat()
        val py = cy + (y1 * radius * perspective).toFloat()
        val depth = ((z2 + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)
        val dotRadius = (0.65f + depth * 1.05f)
        val alpha = (0.24f + depth * 0.76f).coerceIn(0f, 1f)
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
    background: Color,
    initialKey: String,
    voice: String,
    onVoice: (String) -> Unit,
    wakeWord: Boolean,
    onWakeWord: (Boolean) -> Unit,
    clapWake: Boolean,
    onClapWake: (Boolean) -> Unit,
    whiteTheme: Boolean,
    onTheme: (Boolean) -> Unit,
    onSaveKey: (String) -> Unit,
    onBack: () -> Unit
) {
    var keyText by remember(initialKey) { mutableStateOf(initialKey) }
    var showKeyEditor by remember { mutableStateOf(false) }
    val voices = listOf("Aoede", "Charon", "Kore", "Fenrir", "Puck", "Leda", "Orus", "Zephyr")
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text("ULTRON", color = foreground, fontSize = 18.sp, letterSpacing = 4.sp)
        Spacer(Modifier.height(10.dp))
        Text("SETTINGS", color = foreground.copy(alpha = .6f), fontSize = 10.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(24.dp))
        SettingDivider(foreground)
        SettingRow("API KEY", if (initialKey.isBlank()) "NOT SET" else "••••${initialKey.takeLast(4)}", foreground) {
            showKeyEditor = !showKeyEditor
        }
        if (showKeyEditor) {
            BasicTextField(
                value = keyText,
                onValueChange = { keyText = it },
                textStyle = TextStyle(color = foreground, fontSize = 14.sp),
                singleLine = true,
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                        if (keyText.isEmpty()) Text("Paste Gemini API key", color = foreground.copy(alpha = .45f))
                        inner()
                    }
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("CLEAR", color = foreground, modifier = Modifier.clickable {
                    keyText = ""; onSaveKey("")
                }.padding(12.dp))
                Text("SAVE", color = foreground, modifier = Modifier.clickable {
                    onSaveKey(keyText.trim()); showKeyEditor = false
                }.padding(12.dp))
            }
        }
        SettingDivider(foreground)
        SettingRow("VOICE", voice, foreground) {
            val next = (voices.indexOf(voice) + 1) % voices.size
            onVoice(voices[next])
        }
        SettingDivider(foreground)
        ToggleRow("WAKE WORD", wakeWord, foreground, onWakeWord)
        SettingDivider(foreground)
        ToggleRow("THEME — WHITE", whiteTheme, foreground, onTheme)
        SettingDivider(foreground)
        SettingRow("PHONE CONTROL", "NOT IMPLEMENTED", foreground) { }
        SettingDivider(foreground)
        ToggleRow("WAKEUP BY CLAP", clapWake, foreground, onClapWake)
        SettingDivider(foreground)
        Spacer(Modifier.height(24.dp))
        Text("BACK", color = foreground, fontSize = 12.sp, letterSpacing = 2.sp,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 16.dp))
        Text(
            "Voice preview, connection test, wake detection and device automation are not active in this foundation build.",
            color = foreground.copy(alpha = .55f), fontSize = 11.sp, lineHeight = 17.sp
        )
    }
}

@Composable
private fun SettingRow(title: String, value: String, foreground: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = foreground, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Text(value, color = foreground.copy(alpha = .6f), fontSize = 11.sp)
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, foreground: Color, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = foreground, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingDivider(foreground: Color) {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(foreground.copy(alpha = .16f)))
}
