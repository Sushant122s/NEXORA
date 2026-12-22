package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun NexoraSelectionFrame(
    selected: Boolean,
    offsetX: Float,
    offsetY: Float,
    sizeDp: Float,
    rotationDeg: Float = 0f,
    accentCyan: Color = Color(0xFF00E5FF),
    onTransform: (panX: Float, panY: Float, zoom: Float, rot: Float) -> Unit,
    onToggleSelect: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(sizeDp.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotationDeg }
                .clip(RoundedCornerShape(6.dp))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) Color.White else accentCyan.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(6.dp)
                )
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, rot ->
                        onTransform(pan.x, pan.y, zoom, rot)
                    }
                }
                .clickable(onClick = onToggleSelect),
            content = content
        )

        if (selected) {
            // Corner Handles
            SelectionHandleDot(Modifier.align(Alignment.TopStart).offset((-4).dp, (-4).dp))
            SelectionHandleDot(Modifier.align(Alignment.BottomStart).offset((-4).dp, 4.dp))
            SelectionHandleDot(Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp))

            // Top-Right Delete Badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(8.dp, (-8).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xEE181A22))
                    .border(1.dp, Color.White, CircleShape)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            // Live Rotation Degree Badge
            if (abs(rotationDeg) > 0.5f) {
                val degInt = (((rotationDeg % 360f) + 360f) % 360f).roundToInt()
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-24).dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xDD11131A))
                        .border(1.dp, accentCyan, RoundedCornerShape(10.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${degInt}°",
                        color = accentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionHandleDot(modifier: Modifier) {
    Box(
        modifier = modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, Color(0xFF11131A), CircleShape)
    )
}
