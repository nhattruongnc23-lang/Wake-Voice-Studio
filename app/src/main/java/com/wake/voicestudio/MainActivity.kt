package com.wake.voicestudio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.math.log10
import kotlin.math.roundToInt

private val Background = Color(0xFF090B12)
private val Panel = Color(0xFF141827)
private val Accent = Color(0xFF9B7BFF)
private val Cyan = Color(0xFF54D9E8)
private val Muted = Color(0xFF9299AD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WakeVoiceApp() }
    }
}

@Composable
fun WakeVoiceApp() {
    var selectedTab by remember { mutableStateOf("Studio") }
    var monitoring by remember { mutableStateOf(false) }
    var localMonitor by remember { mutableStateOf(false) }
    var inputLevel by remember { mutableFloatStateOf(0f) }
    var micStatus by remember { mutableStateOf("Chưa thu âm") }
    var bass by remember { mutableFloatStateOf(0f) }
    var treble by remember { mutableFloatStateOf(0f) }
    var gate by remember { mutableFloatStateOf(-48f) }

    val context = LocalContext.current
    val engine = remember { AudioDspEngine() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) monitoring = true
        else {
            monitoring = false
            micStatus = "Bạn chưa cấp quyền microphone."
        }
    }

    LaunchedEffect(bass) { engine.bassDb = bass }
    LaunchedEffect(treble) { engine.trebleDb = treble }
    LaunchedEffect(gate) { engine.gateThresholdDb = gate }
    LaunchedEffect(localMonitor) { engine.setMonitorEnabled(localMonitor) }

    LaunchedEffect(monitoring) {
        if (monitoring) {
            micStatus = "Đang khởi động Audio Engine..."
            engine.start(
                onLevel = { level -> mainHandler.post { inputLevel = level } },
                onError = { message ->
                    mainHandler.post {
                        monitoring = false
                        localMonitor = false
                        inputLevel = 0f
                        micStatus = message
                    }
                }
            )
            micStatus = "Đang xử lý microphone · EQ + Noise Gate"
        } else {
            engine.stop()
            localMonitor = false
            inputLevel = 0f
            micStatus = "Microphone đang tắt"
        }
    }

    DisposableEffect(engine) {
        onDispose { engine.stop() }
    }

    val levelDb = if (inputLevel < 0.00001f) "-∞ dBFS"
        else "${(20 * log10(inputLevel)).roundToInt()} dBFS"

    MaterialTheme(colorScheme = darkColorScheme(
        background = Background, surface = Panel, primary = Accent, secondary = Cyan
    )) {
        Surface(Modifier.fillMaxSize(), color = Background) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GraphicEq, null, tint = Cyan, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("WAKE", color = Color.White, fontSize = 12.sp, letterSpacing = 3.sp)
                        Text("VOICE STUDIO", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(color = Panel, shape = RoundedCornerShape(50)) {
                        Text(" BETA 0.3 ", color = Cyan, modifier = Modifier.padding(9.dp), fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(28.dp))
                Text("AUDIO WORKSPACE", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                Text("Shape your voice.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Bộ công cụ xử lý âm thanh cá nhân.", color = Muted, fontSize = 13.sp)

                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Studio", "Voice FX").forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Accent.copy(alpha = 0.22f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                if (selectedTab == "Studio") {
                    SectionCard("INPUT MONITOR", "Microphone signal") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Mic, null, tint = Cyan)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Microphone", color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(if (monitoring) "Audio Engine đang hoạt động" else "Audio input đang tắt",
                                    color = Muted, fontSize = 12.sp)
                            }
                            Switch(checked = monitoring, onCheckedChange = { enabled ->
                                if (enabled) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) monitoring = true
                                    else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else monitoring = false
                            })
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("INPUT LEVEL", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
                            Spacer(Modifier.weight(1f))
                            Text(levelDb, color = Cyan, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { inputLevel }, modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Cyan, trackColor = Color(0xFF34384A)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(micStatus, color = if (monitoring) Cyan else Muted, fontSize = 11.sp)
                        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Color(0xFF303548))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Nghe thử âm thanh đã xử lý", color = Color.White, fontWeight = FontWeight.Medium)
                                Text("Chỉ phát trong ứng dụng", color = Muted, fontSize = 11.sp)
                            }
                            Switch(
                                checked = localMonitor,
                                enabled = monitoring,
                                onCheckedChange = { localMonitor = it }
                            )
                        }
                        Text(
                            "Nên dùng tai nghe để tránh tiếng hú. Âm thanh chưa được gửi vào Discord.",
                            color = Muted, fontSize = 10.sp
                        )
                    }

                    SectionCard("TONE CONTROL", "EQ thời gian thực · thay đổi âm sắc") {
                        ValueSlider("Bass", bass, -12f, 12f, "dB") { bass = it }
                        ValueSlider("Treble", treble, -12f, 12f, "dB") { treble = it }
                        Text("Bộ lọc EQ đang sẵn sàng khi microphone bật.", color = Muted, fontSize = 10.sp)
                    }

                    SectionCard("NOISE CONTROL", "Noise Gate thời gian thực") {
                        ValueSlider("Gate threshold", gate, -60f, -20f, "dB") { gate = it }
                        Text("Ngưỡng cao hơn sẽ đóng gate với âm thanh nhỏ nhiều hơn. Điều chỉnh nhẹ để tránh cắt mất đầu/cuối câu nói.",
                            color = Muted, fontSize = 11.sp)
                    }
                } else {
                    SectionCard("VOICE PRESETS", "Các preset sẽ được kết nối với DSP sau") {
                        listOf("Deep Voice", "High Pitch", "Robot", "Echo", "Alien", "Custom Voice").forEach {
                            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(it, color = Color.White, modifier = Modifier.weight(1f))
                                Text("SOON", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
                Text("WAKE / AUDIO LAB", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "v0.3 · Real-time Bass/Treble EQ và Noise Gate với microphone input. Nghe thử chỉ phát cục bộ; chưa có virtual microphone hoặc Discord routing.",
                    color = Muted, fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun ValueSlider(
    label: String, value: Float, min: Float, max: Float, unit: String,
    onValueChange: (Float) -> Unit
) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, modifier = Modifier.weight(1f))
            Text("${value.roundToInt()} $unit", color = Muted, fontSize = 12.sp)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = min..max)
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 7.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Cyan, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}
