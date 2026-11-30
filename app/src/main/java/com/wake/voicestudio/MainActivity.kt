package com.wake.voicestudio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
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
    var inputLevel by remember { mutableFloatStateOf(0f) }
    var micStatus by remember { mutableStateOf("Chưa thu âm · Chưa xử lý âm thanh") }

    val context = LocalContext.current
    val audioMonitor = remember { AudioInputMonitor() }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            monitoring = true
        } else {
            monitoring = false
            micStatus = "Bạn chưa cấp quyền microphone."
        }
    }

    LaunchedEffect(monitoring) {
        if (monitoring) {
            micStatus = "Đang khởi động microphone..."
            audioMonitor.start(
                onLevel = { level ->
                    inputLevel = level
                    micStatus = "Đang nhận tín hiệu microphone"
                },
                onError = { message ->
                    monitoring = false
                    inputLevel = 0f
                    micStatus = message
                }
            )
        } else {
            audioMonitor.stop()
            inputLevel = 0f
        }
    }

    DisposableEffect(audioMonitor) {
        onDispose { audioMonitor.stop() }
    }

    val levelDb = if (inputLevel < 0.00001f) {
        "-∞ dBFS"
    } else {
        "${(20 * log10(inputLevel)).roundToInt()} dBFS"
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = Panel,
            primary = Accent,
            secondary = Cyan
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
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
                        Text(" BETA 0.2 ", color = Cyan, modifier = Modifier.padding(9.dp), fontSize = 11.sp)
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
                                Text(
                                    if (monitoring) "Audio input đang hoạt động" else "Audio input đang tắt",
                                    color = Muted,
                                    fontSize = 12.sp
                                )
                            }
                            Switch(
                                checked = monitoring,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        val hasPermission = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPermission) {
                                            monitoring = true
                                        } else {
                                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    } else {
                                        monitoring = false
                                    }
                                }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("INPUT LEVEL", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
                            Spacer(Modifier.weight(1f))
                            Text(levelDb, color = Cyan, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { inputLevel },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Cyan,
                            trackColor = Color(0xFF34384A)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(micStatus, color = if (monitoring) Cyan else Muted, fontSize = 11.sp)
                    }
                    SectionCard("TONE CONTROL", "Điều chỉnh âm sắc · DSP chưa kích hoạt") {
                        SliderRow("Pitch", "0 st")
                        SliderRow("Bass", "0 dB")
                        SliderRow("Treble", "0 dB")
                    }
                    SectionCard("NOISE CONTROL", "Làm sạch tín hiệu") {
                        Text("Noise Reduction", color = Color.White)
                        Text("Noise Gate và khử ồn sẽ được phát triển ở bước tiếp theo.", color = Muted, fontSize = 12.sp)
                    }
                } else {
                    SectionCard("VOICE PRESETS", "Chọn màu giọng") {
                        listOf("Deep Voice", "High Pitch", "Robot", "Echo", "Alien", "Custom Voice").forEach {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                    "v0.2 · Microphone capture và đo mức tín hiệu đầu vào. Chưa xử lý hiệu ứng hoặc định tuyến âm thanh vào Discord.",
                    color = Muted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Cyan, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SliderRow(label: String, value: String) {
    var slider by remember { mutableFloatStateOf(0f) }
    Column(Modifier.padding(bottom = 7.dp)) {
        Row {
            Text(label, color = Color.White, modifier = Modifier.weight(1f))
            Text(value, color = Muted, fontSize = 12.sp)
        }
        Slider(value = slider, onValueChange = { slider = it }, valueRange = -1f..1f)
    }
}
