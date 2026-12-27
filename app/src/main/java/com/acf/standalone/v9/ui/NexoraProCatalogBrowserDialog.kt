package com.acf.standalone.v9.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.acf.standalone.v9.engine.NexoraTransitionPreset
import com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog
import com.acf.standalone.v9.engine.NexoraV9LutLoader
import com.acf.standalone.v9.engine.NexoraV9TransitionCatalog
import com.acf.standalone.v9.engine.V9ClipAnimPreset
import com.acf.standalone.v9.engine.V9ParsedLut
import com.acf.standalone.v9.engine.V9ProFxPreset50
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CatalogTab(val label: String) {
    FX("Effects"),
    ANIM("Animations"),
    TRANS("Transitions")
}

/**
 * Searchable, category-filtered browser exposing all 450 engine presets
 * (150 FX · 150 Animations · 150 Transitions) plus real .cube LUT file import.
 */
@Composable
fun NexoraProCatalogBrowserDialog(
    browseOnly: Boolean = false,
    onApplyFx: ((V9ProFxPreset50) -> Unit)? = null,
    onApplyAnimation: ((V9ClipAnimPreset) -> Unit)? = null,
    onApplyTransition: ((NexoraTransitionPreset) -> Unit)? = null,
    onApplyLut: ((V9ParsedLut) -> Unit)? = null,
    onApplyLutFile: ((String, V9ParsedLut) -> Unit)? = null,
    onPickVideoFromHome: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    var activeTab by remember { mutableStateOf(CatalogTab.FX) }
    var query by remember { mutableStateOf("") }
    var fxCategory by remember { mutableStateOf("All") }
    var animMode by remember { mutableStateOf("All") }
    var transCategory by remember { mutableStateOf("All") }
    var lutStatus by remember { mutableStateOf<String?>(null) }

    val allFx = remember { NexoraV9AnimAndFxCatalog.ALL_FX }
    val allAnims = remember { NexoraV9AnimAndFxCatalog.ALL_ANIMATIONS }
    val allTrans = remember { NexoraV9TransitionCatalog.ALL_PRESETS }
    val animModes = remember { listOf("All", "In", "Out", "Combo") }
    val transCategories = remember(allTrans) {
        listOf("All") + allTrans.map { it.category }.distinct()
    }

    val lutLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        lutStatus = "Parsing .cube LUT..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (onApplyLutFile != null) {
                    NexoraV9LutLoader.cacheCubeToAppStorage(context, uri)
                } else {
                    NexoraV9LutLoader.parseCubeLut(context, uri).map { "" to it }
                }
            }
            result.onSuccess { (cachedPath, lut) ->
                if (onApplyLutFile != null && cachedPath.isNotBlank()) {
                    onApplyLutFile(cachedPath, lut)
                } else {
                    onApplyLut?.invoke(lut)
                }
                val dims = if (lut.is3D) "3D ${lut.size}³" else "1D ${lut.size}"
                val shaderTag = if (cachedPath.isNotBlank()) " · 3D GL shader export active" else ""
                val msg = "Applied $dims LUT: ${lut.title}$shaderTag"
                lutStatus = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                val msg = "LUT error: ${err.localizedMessage ?: "invalid .cube file"}"
                lutStatus = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val filteredFx = remember(allFx, query, fxCategory) {
        val q = query.trim().lowercase()
        allFx.filter { fx ->
            (fxCategory == "All" || fx.category.equals(fxCategory, true)) &&
                (q.isEmpty() || fx.label.lowercase().contains(q) || fx.category.lowercase().contains(q) || fx.id.lowercase().contains(q))
        }
    }

    val filteredAnims = remember(allAnims, query, animMode) {
        val q = query.trim().lowercase()
        allAnims.filter { a ->
            (animMode == "All" || a.mode.equals(animMode, true)) &&
                (q.isEmpty() || a.label.lowercase().contains(q) || a.mode.lowercase().contains(q) || a.id.lowercase().contains(q))
        }
    }

    val filteredTrans = remember(allTrans, query, transCategory) {
        val q = query.trim().lowercase()
        allTrans.filter { t ->
            (transCategory == "All" || t.category.equals(transCategory, true)) &&
                (q.isEmpty() || t.name.lowercase().contains(q) || t.category.lowercase().contains(q) || t.id.lowercase().contains(q))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(18.dp),
            color = scheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pro Catalog · ${allFx.size + allAnims.size + allTrans.size} Presets",
                            color = scheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${allFx.size} FX · ${allAnims.size} Anim · ${allTrans.size} Trans",
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!browseOnly && (onApplyLutFile != null || onApplyLut != null)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(scheme.primary.copy(alpha = 0.16f))
                                    .border(1.dp, scheme.primary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .clickable { lutLauncher.launch(arrayOf("*/*")) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(".cube LUT", color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(scheme.surfaceVariant)
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Close", color = scheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (!lutStatus.isNullOrBlank()) {
                    Text(
                        text = lutStatus!!,
                        color = if (lutStatus!!.startsWith("LUT error")) scheme.error else scheme.primary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogTab.entries.forEach { tab ->
                        val count = when (tab) {
                            CatalogTab.FX -> filteredFx.size
                            CatalogTab.ANIM -> filteredAnims.size
                            CatalogTab.TRANS -> filteredTrans.size
                        }
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) scheme.primary else scheme.surfaceVariant)
                                .clickable { activeTab = tab }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${tab.label} ($count)",
                                color = if (selected) scheme.onPrimary else scheme.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Search
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search presets by name or category...", fontSize = 12.sp) }
                )

                // Category chips
                val chips = when (activeTab) {
                    CatalogTab.FX -> NexoraV9AnimAndFxCatalog.FX_CATEGORIES
                    CatalogTab.ANIM -> animModes
                    CatalogTab.TRANS -> transCategories
                }
                val selectedChip = when (activeTab) {
                    CatalogTab.FX -> fxCategory
                    CatalogTab.ANIM -> animMode
                    CatalogTab.TRANS -> transCategory
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chips.forEach { chip ->
                        val isSel = chip.equals(selectedChip, true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) scheme.primary.copy(alpha = 0.22f) else scheme.surfaceVariant)
                                .border(
                                    width = 1.dp,
                                    color = if (isSel) scheme.primary else scheme.outlineVariant,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable {
                                    when (activeTab) {
                                        CatalogTab.FX -> fxCategory = chip
                                        CatalogTab.ANIM -> animMode = chip
                                        CatalogTab.TRANS -> transCategory = chip
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = chip,
                                color = if (isSel) scheme.primary else scheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (activeTab) {
                        CatalogTab.FX -> items(filteredFx, key = { it.id }) { fx ->
                            CatalogPresetRow(
                                title = fx.label,
                                badge = fx.category,
                                subtitle = "${NexoraProCatalogMapper.summarizeFx(fx)} · id: ${fx.id}",
                                actionLabel = if (browseOnly) "Open" else "Apply",
                                leading = { NexoraFxThumbnail(fx) },
                                onClick = {
                                    if (browseOnly) {
                                        Toast.makeText(context, "Pick a video to apply '${fx.label}'", Toast.LENGTH_SHORT).show()
                                        onPickVideoFromHome?.invoke()
                                    } else {
                                        onApplyFx?.invoke(fx)
                                        onDismiss()
                                    }
                                }
                            )
                        }
                        CatalogTab.ANIM -> items(filteredAnims, key = { it.id }) { anim ->
                            CatalogPresetRow(
                                title = anim.label,
                                badge = anim.mode,
                                subtitle = "Exact ${anim.mode} curve · id: ${anim.id}",
                                actionLabel = if (browseOnly) "Open" else "Apply",
                                leading = { NexoraAnimThumbnail(anim) },
                                onClick = {
                                    if (browseOnly) {
                                        Toast.makeText(context, "Pick a video to apply '${anim.label}'", Toast.LENGTH_SHORT).show()
                                        onPickVideoFromHome?.invoke()
                                    } else {
                                        onApplyAnimation?.invoke(anim)
                                        onDismiss()
                                    }
                                }
                            )
                        }
                        CatalogTab.TRANS -> items(filteredTrans, key = { it.id }) { tr ->
                            val shared = com.acf.standalone.v9.engine.NexoraProCatalogEngineBridge.isLegacySharedFormulaTransition(tr.id)
                            val note = if (shared) " · shared legacy fade formula" else ""
                            CatalogPresetRow(
                                title = tr.name,
                                badge = tr.category,
                                subtitle = "Exact A/B curve (500 ms) · id: ${tr.id}$note",
                                actionLabel = if (browseOnly) "Open" else "Apply",
                                leading = { NexoraTransitionThumbnail(tr) },
                                onClick = {
                                    if (browseOnly) {
                                        Toast.makeText(context, "Pick a video to apply '${tr.name}'", Toast.LENGTH_SHORT).show()
                                        onPickVideoFromHome?.invoke()
                                    } else {
                                        onApplyTransition?.invoke(tr)
                                        onDismiss()
                                    }
                                }
                            )
                        }
                    }
                }

                // Honest fidelity footer
                Text(
                    text = "All 450 preset IDs persist & evaluate directly in Preview + Export (3D .cube LUTs use real GLES 2.0 strip-atlas shader). Dual-decoder simultaneous H.264 frame blend remains planned.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CatalogPresetRow(
    title: String,
    badge: String,
    subtitle: String,
    actionLabel: String,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(scheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = scheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = badge,
                    color = scheme.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = subtitle,
                color = scheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = actionLabel,
            color = scheme.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
