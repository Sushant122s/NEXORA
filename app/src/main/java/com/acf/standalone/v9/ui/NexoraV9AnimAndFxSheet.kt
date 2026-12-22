package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog
import com.acf.standalone.v9.engine.V9ProFxPreset50

@Composable
fun NexoraEffects50Dialog(
    activeFxId: String,
    previewThumb: android.graphics.Bitmap? = null,
    onApplyPreset: (V9ProFxPreset50) -> Unit,
    onOpenClassicProFx: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCat by remember { mutableStateOf("All") }
    val filtered = remember(selectedCat) {
        if (selectedCat == "All") NexoraV9AnimAndFxCatalog.PRO_FX_50
        else NexoraV9AnimAndFxCatalog.PRO_FX_50.filter { it.category == selectedCat }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.76f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF12141B)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "✨ Effects Studio (50 Presets)",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Manual FX",
                        color = Color(0xFF00E5FF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E2533))
                            .clickable { onOpenClassicProFx() }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexoraV9AnimAndFxCatalog.FX_CATEGORIES.forEach { cat ->
                        val sel = cat == selectedCat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) Color(0xFF00E5FF) else Color(0xFF1E222E))
                                .clickable { selectedCat = cat }
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = cat,
                                color = if (sel) Color.Black else Color(0xFFE2E8F0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { fx ->
                        val sel = activeFxId == fx.id
                        val cf = buildNexoraPreviewColorFilter(
                            brightness = fx.brightness + fx.exposure * 0.6f,
                            contrast = fx.contrast,
                            saturation = fx.saturation,
                            warmth = fx.warmth,
                            tint = fx.tint,
                            invertXray = fx.invertXray
                        )
                        val fxBadge = when {
                            fx.invertXray -> "X"
                            fx.rgbSplit > 0.1f -> "RGB"
                            fx.vhsAmount > 0.1f -> "VHS"
                            fx.comicMode -> "CMK"
                            fx.kaleidoscope -> "KAL"
                            fx.pixelate > 0.1f -> "PX"
                            fx.cinemaBars -> "CIN"
                            fx.filmGrain > 0.25f -> "GRN"
                            else -> null
                        }
                        NexoraMiniThumbCard(
                            thumb = previewThumb,
                            label = fx.label,
                            selected = sel,
                            colorFilter = cf,
                            badgeText = fxBadge,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onApplyPreset(fx) }
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
