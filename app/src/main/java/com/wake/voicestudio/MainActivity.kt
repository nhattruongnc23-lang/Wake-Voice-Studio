package com.wake.voicestudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                        Text(" BETA 0.1 ", color = Cyan, modifier = Modifier.padding(9.dp), fontSize = 11.sp)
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
                                Text("Audio input chưa được khởi tạo", color = Muted, fontSize = 12.sp)
                            }
                            Switch(checked = monitoring, onCheckedChange = { monitoring = it })
                        }
                        Text(
                            if (monitoring) "Monitor UI: ON · Audio engine đang chờ tích hợp"
                            else "Chưa thu âm · Chưa xử lý âm thanh",
                            color = if (monitoring) Cyan else Muted,
                            fontSize = 11.sp
                        )
                    }
                    SectionCard("TONE CONTROL", "Điều chỉnh âm sắc") {
                        SliderRow("Pitch", "0 st")
                        SliderRow("Bass", "0 dB")
                        SliderRow("Treble", "0 dB")
                    }
                    SectionCard("NOISE CONTROL", "Làm sạch tín hiệu") {
                        Text("Noise Reduction", color = Color.White)
                        Text("Noise Gate sẽ được tích hợp ở bản tiếp theo.", color = Muted, fontSize = 12.sp)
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
                    "Bản khung giao diện 0.1. Chưa có audio engine và chưa xuất âm thanh vào Discord.",
                    color = Muted, fontSize = 11.sp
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
