package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import kotlin.math.roundToInt

data class NexoraStickerLayerItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val emoji: String,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = 60000L
)

@Composable
fun NexoraPinnedStickersOverlay(
    layers: List<NexoraStickerLayerItem>,
    playheadMs: Long,
    onMove: (String, Float, Float) -> Unit
) {
    layers.forEach { item ->
        if (playheadMs in item.startMs..item.endMs) {
            Text(
                text = item.emoji,
                fontSize = (36f * item.scale).coerceIn(20f, 96f).sp,
                modifier = Modifier
                    .offset { IntOffset(item.offsetX.roundToInt(), item.offsetY.roundToInt()) }
                    .graphicsLayer { rotationZ = item.rotationDeg }
                    .pointerInput(item.id) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            onMove(item.id, item.offsetX + drag.x, item.offsetY + drag.y)
                        }
                    }
            )
        }
    }
}

@Composable
fun NexoraPinnedStickersBar(
    activeSticker: String,
    layers: List<NexoraStickerLayerItem>,
    onPinCurrent: () -> Unit,
    onRemoveLayer: (String) -> Unit,
    onClearAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeSticker.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF00E5FF).copy(alpha = 0.20f))
                    .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(10.dp))
                    .clickable { onPinCurrent() }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text("+ Pin Layer", color = Color(0xFF00E5FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        layers.forEach { item ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E222E))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                    .clickable { onRemoveLayer(item.id) }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(item.emoji, fontSize = 13.sp)
                Text("×", color = Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (layers.isNotEmpty()) {
            Text(
                "Clear (${layers.size})",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onClearAll() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}
