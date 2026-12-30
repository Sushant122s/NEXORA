package com.acf.standalone.studio.voice

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Environment
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.core.StudioShare
import com.acf.standalone.studio.theme.StudioColors
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * NEXORA AI v11 Voice Studio — Real 100% Offline Text-to-Audio (Android TTS + WAV export + Share)
 * AND Audio-to-Text (Live Hindi/English Speech Recognition + editable transcript + SRT export).
 */
@Composable
fun StudioVoiceScreen(context: Context) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Text->Audio, 1 = Audio->Text

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Voice Studio", style = MaterialTheme.typography.headlineSmall)

        // Clean Segmented Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            listOf(0 to "Text → Audio", 1 to "Audio → Text", 2 to "Extract M4A").forEach { (idx, label) ->
                val sel = tab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) StudioColors.Cyan else StudioColors.SurfaceCard)
                        .clickable {
                            StudioHaptics.tap(context)
                            tab = idx
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (sel) StudioColors.BgObsidian else StudioColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        when (tab) {
            0 -> TextToAudioPanel(context)
            1 -> AudioToTextPanel(context)
            else -> ExtractAudioFromVideoPanel(context)
        }
    }
}

@Composable
private fun TextToAudioPanel(context: Context) {
    var scriptText by remember { mutableStateOf("") }
    var langCode by remember { mutableStateOf("hi-IN") }
    var pitch by remember { mutableFloatStateOf(1.0f) }
    var rate by remember { mutableFloatStateOf(1.0f) }
    var busy by remember { mutableStateOf(false) }
    var savedFile by remember { mutableStateOf<File?>(null) }

    val ttsHolder = remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        engine = TextToSpeech(context.applicationContext) { status ->
            mainHandler.post { ttsReady = status == TextToSpeech.SUCCESS }
        }
        ttsHolder.value = engine
        onDispose {
            runCatching { engine?.stop(); engine?.shutdown() }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = scriptText,
            onValueChange = { scriptText = it },
            label = { Text("Enter Hindi or English script") },
            minLines = 5,
            maxLines = 9,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary,
                focusedBorderColor = StudioColors.Cyan,
                unfocusedBorderColor = StudioColors.BorderHairline,
                focusedContainerColor = StudioColors.SurfaceCard,
                unfocusedContainerColor = StudioColors.SurfaceCard
            ),
            modifier = Modifier.fillMaxWidth()
        )

        // Language chips
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("hi-IN" to "Hindi", "en-IN" to "English (IN)", "en-US" to "English (US)").forEach { (code, name) ->
                val sel = langCode == code
                FilterChip(
                    selected = sel,
                    onClick = { StudioHaptics.tap(context); langCode = code },
                    label = { Text(name, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioColors.CyanSoftBg,
                        selectedLabelColor = StudioColors.Cyan
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Pitch: ${String.format(Locale.US, "%.2f", pitch)}x", color = StudioColors.TextSecondary, fontSize = 12.sp)
            Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.5f..1.8f)
            Text("Speed: ${String.format(Locale.US, "%.2f", rate)}x", color = StudioColors.TextSecondary, fontSize = 12.sp)
            Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.5f..1.8f)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                enabled = ttsReady && scriptText.isNotBlank() && !busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp),
                onClick = {
                    StudioHaptics.tap(context)
                    val e = ttsHolder.value ?: return@OutlinedButton
                    e.language = Locale.forLanguageTag(langCode)
                    e.setPitch(pitch)
                    e.setSpeechRate(rate)
                    e.speak(scriptText.trim(), TextToSpeech.QUEUE_FLUSH, Bundle(), "preview_${System.currentTimeMillis()}")
                }
            ) {
                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Preview")
            }

            Button(
                enabled = ttsReady && scriptText.isNotBlank() && !busy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Cyan,
                    contentColor = StudioColors.BgObsidian
                ),
                modifier = Modifier.weight(1f).height(48.dp),
                onClick = {
                    StudioHaptics.heavy(context)
                    val e = ttsHolder.value ?: return@Button
                    busy = true
                    e.language = Locale.forLanguageTag(langCode)
                    e.setPitch(pitch)
                    e.setSpeechRate(rate)
                    val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "NEXORA_Voice").apply { mkdirs() }
                    val outFile = File(outDir, "voice_${System.currentTimeMillis()}.wav")
                    val uttId = "wav_${System.currentTimeMillis()}"
                    e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                busy = false
                                if (outFile.exists() && outFile.length() > 44L) {
                                    savedFile = outFile
                                    Toast.makeText(context, "Saved: ${outFile.name}", Toast.LENGTH_SHORT).show()
                                } else {
                                    runCatching { outFile.delete() }
                                    Toast.makeText(context, "TTS output was empty.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        override fun onError(utteranceId: String?) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                busy = false
                                Toast.makeText(context, "TTS export failed.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    })
                    e.synthesizeToFile(scriptText.trim(), Bundle(), outFile, uttId)
                }
            ) {
                Icon(Icons.Rounded.SaveAlt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (busy) "Saving..." else "Save WAV", fontWeight = FontWeight.Bold)
            }
        }

        savedFile?.let { f ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.CyanSoftBg)
                    .border(1.dp, StudioColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(f.name, color = StudioColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Row {
                    IconButton(onClick = {
                        playAudioFileSafe(context, f)
                    }) { Icon(Icons.Rounded.VolumeUp, null, tint = StudioColors.Cyan) }
                    IconButton(onClick = {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        StudioShare.shareMedia(context, uri, "audio/wav", "Share Voiceover")
                    }) { Icon(Icons.Rounded.Share, null, tint = StudioColors.Cyan) }
                }
            }
        }
        SavedAudioLibrarySection(context = context, subFolder = "NEXORA_Voice", mime = "audio/wav", refreshKey = savedFile?.absolutePath.orEmpty())
    }
}

@Composable
private fun AudioToTextPanel(context: Context) {
    var transcript by remember { mutableStateOf("") }
    var langTag by remember { mutableStateOf("hi-IN") }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                transcript = if (transcript.isBlank()) spoken else "$transcript\n$spoken"
                StudioHaptics.heavy(context)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("hi-IN" to "Hindi", "en-IN" to "English (IN)", "en-US" to "English (US)").forEach { (code, name) ->
                FilterChip(
                    selected = langTag == code,
                    onClick = { StudioHaptics.tap(context); langTag = code },
                    label = { Text(name, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioColors.CyanSoftBg,
                        selectedLabelColor = StudioColors.Cyan
                    )
                )
            }
        }

        Button(
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioColors.Emerald,
                contentColor = StudioColors.BgObsidian
            ),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                StudioHaptics.tap(context)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak clearly...")
                }
                runCatching { speechLauncher.launch(intent) }.onFailure {
                    Toast.makeText(context, "Speech recognition unavailable on this device.", Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Tap to Speak & Transcribe", fontWeight = FontWeight.Bold)
        }

        OutlinedTextField(
            value = transcript,
            onValueChange = { transcript = it },
            label = { Text("Transcript (editable)") },
            minLines = 6,
            maxLines = 12,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary,
                focusedBorderColor = StudioColors.Cyan,
                unfocusedBorderColor = StudioColors.BorderHairline,
                focusedContainerColor = StudioColors.SurfaceCard,
                unfocusedContainerColor = StudioColors.SurfaceCard
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = transcript.isNotBlank(),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("NEXORA Transcript", transcript))
                    StudioHaptics.tap(context)
                    Toast.makeText(context, "Copied transcript", Toast.LENGTH_SHORT).show()
                }
            ) {
                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", fontSize = 12.sp)
            }
            OutlinedButton(
                enabled = transcript.isNotBlank(),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    StudioHaptics.tap(context)
                    val lines = transcript.lines().filter { it.isNotBlank() }
                    val srt = buildString {
                        lines.forEachIndexed { idx, line ->
                            val start = idx * 3
                            val end = start + 3
                            val sTs = String.format(Locale.US, "%02d:%02d:%02d,000", start / 3600, (start % 3600) / 60, start % 60)
                            val eTs = String.format(Locale.US, "%02d:%02d:%02d,000", end / 3600, (end % 3600) / 60, end % 60)
                            append("${idx + 1}\n$sTs --> $eTs\n$line\n\n")
                        }
                    }
                    val dir = File(context.cacheDir, "srt").apply { mkdirs() }
                    val file = File(dir, "captions_${System.currentTimeMillis()}.srt").apply { writeText(srt) }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    StudioShare.shareMedia(context, uri, "application/x-subrip", "Export SRT Captions")
                }
            ) {
                Icon(Icons.Rounded.Subtitles, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export SRT", fontSize = 12.sp)
            }
        }
        Text(
            "Note: Live voice dictation works offline/online with Android Speech Services. Batch audio-file Whisper transcription (~75 MB model) is queued for Milestone 3.",
            color = StudioColors.TextMuted,
            fontSize = 11.sp
        )
    }
}


@Composable
private fun ExtractAudioFromVideoPanel(context: Context) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var extractedFile by remember { mutableStateOf<File?>(null) }
    var statusText by remember { mutableStateOf("Pick any video file to extract its lossless .m4a audio track.") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            statusText = "Extracting audio track..."
            scope.launch {
                val res = withContext(Dispatchers.IO) { StudioAudioExtractor.extractAudioToM4a(context, uri) }
                busy = false
                res.onSuccess { file ->
                    extractedFile = file
                    statusText = "Extracted: ${file.name} (${file.length() / 1024} KB)"
                    StudioHaptics.heavy(context)
                    Toast.makeText(context, "Audio extracted!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    statusText = err.localizedMessage ?: "Extraction failed."
                    Toast.makeText(context, statusText, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            enabled = !busy,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                StudioHaptics.tap(context)
                videoPicker.launch(arrayOf("video/*"))
            }
        ) {
            Icon(Icons.Rounded.Audiotrack, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (busy) "Extracting..." else "Select Video & Extract M4A", fontWeight = FontWeight.Bold)
        }
        Text(statusText, color = StudioColors.TextSecondary, fontSize = 12.sp)
        extractedFile?.let { f ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.CyanSoftBg)
                    .border(1.dp, StudioColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(f.name, color = StudioColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Row {
                    IconButton(onClick = {
                        playAudioFileSafe(context, f)
                    }) { Icon(Icons.Rounded.VolumeUp, null, tint = StudioColors.Cyan) }
                    IconButton(onClick = {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        StudioShare.shareMedia(context, uri, "audio/mp4", "Share Extracted Audio")
                    }) { Icon(Icons.Rounded.Share, null, tint = StudioColors.Cyan) }
                }
            }
        }
        SavedAudioLibrarySection(context = context, subFolder = "NEXORA_Audio", mime = "audio/mp4", refreshKey = extractedFile?.absolutePath.orEmpty())
    }
}

private fun playAudioFileSafe(context: Context, file: File) {
    if (!file.exists() || file.length() == 0L) {
        Toast.makeText(context, "Audio file missing.", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener { runCatching { it.release() } }
            setOnErrorListener { mp, _, _ ->
                runCatching { mp.release() }
                Toast.makeText(context, "Unable to play audio.", Toast.LENGTH_SHORT).show()
                true
            }
            prepare()
            start()
        }
    }.onFailure {
        Toast.makeText(context, "Unable to play audio.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SavedAudioLibrarySection(context: Context, subFolder: String, mime: String, refreshKey: String) {
    var version by remember { mutableIntStateOf(0) }
    val files = remember(refreshKey, version) {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), subFolder)
        dir.listFiles()?.filter { it.isFile && it.length() > 0L }?.sortedByDescending { it.lastModified() }?.take(20).orEmpty()
    }
    if (files.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Saved Files (${files.size})", color = StudioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        files.forEach { f ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.SurfaceCard)
                    .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(f.name, color = StudioColors.TextPrimary, fontSize = 11.sp, maxLines = 1)
                    Text("${(f.length() / 1024).coerceAtLeast(1)} KB", color = StudioColors.TextMuted, fontSize = 10.sp)
                }
                Row {
                    IconButton(onClick = {
                        StudioHaptics.tap(context)
                        playAudioFileSafe(context, f)
                    }) { Icon(Icons.Rounded.PlayArrow, "Play", tint = StudioColors.Cyan, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        StudioShare.shareMedia(context, uri, mime, "Share Audio")
                    }) { Icon(Icons.Rounded.Share, "Share", tint = StudioColors.Emerald, modifier = Modifier.size(17.dp)) }
                    IconButton(onClick = {
                        StudioHaptics.heavy(context)
                        if (runCatching { f.delete() }.getOrDefault(false)) {
                            Toast.makeText(context, "Deleted ${f.name}", Toast.LENGTH_SHORT).show()
                        }
                        version++
                    }) { Icon(Icons.Rounded.DeleteOutline, "Delete", tint = StudioColors.Danger, modifier = Modifier.size(17.dp)) }
                }
            }
        }
    }
}
