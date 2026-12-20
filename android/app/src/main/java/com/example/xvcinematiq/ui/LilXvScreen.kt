package com.example.xvcinematiq.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.xvcinematiq.XvViewModel
import com.example.xvcinematiq.data.LilXvMessageEntity
import com.example.xvcinematiq.domain.*
import java.util.Locale

/** Lil XV: chat with the Claude-powered assistant, keep threads, pin memory, run studio tools. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LilXvScreen(vm: XvViewModel) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val isOwner by vm.ownerUnlocked.collectAsStateWithLifecycle()
    val threads by vm.lilThreads.collectAsStateWithLifecycle()
    val threadId by vm.lilThreadId.collectAsStateWithLifecycle()
    val messages by vm.lilMessages.collectAsStateWithLifecycle()
    val streaming by vm.lilStreaming.collectAsStateWithLifecycle()
    val mode by vm.lilMode.collectAsStateWithLifecycle()
    val depth by vm.lilDepth.collectAsStateWithLifecycle()
    val remaining by vm.lilRemaining.collectAsStateWithLifecycle()
    val pins by vm.lilPins.collectAsStateWithLifecycle()
    var draft by rememberSaveable { mutableStateOf("") }
    val prefill by vm.lilPrefill.collectAsStateWithLifecycle()
    LaunchedEffect(prefill) { prefill?.let { draft = it; vm.consumeLilPrefill() } }
    var reporting by remember { mutableStateOf<LilXvMessageEntity?>(null) }

    val tts = rememberTts(ctx)
    val dictate = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { draft = (draft + " " + it).trim() }
        }
    }

    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.mascot_lil_xv), contentDescription = "Lil XV",
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Lil XV", color = Xv.GoldLight, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Your AI creative partner, powered by Claude", color = Color.White, fontSize = 12.sp)
        }
    }

    GlassCard {
        Label("Mode", Xv.GoldLight)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LilMode.values().forEach { m ->
                FilterChip(selected = m == mode, onClick = { vm.setLilMode(m) }, label = { Text(m.label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("lil_mode_${m.name.lowercase()}"))
            }
        }
        Label("Answer length", Xv.GoldLight)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LilDepth.values().forEach { d ->
                FilterChip(selected = d == depth, onClick = { vm.setLilDepth(d) }, label = { Text(d.label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("lil_depth_${d.name.lowercase()}"))
            }
        }
        if (isOwner) OwnerModelPicker(vm)
    }

    GlassCard(title = "Chats") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(onClick = { vm.newLilThread() }, label = { Text("New chat") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) }, modifier = Modifier.heightIn(min = 48.dp).testTag("lil_new_thread"))
            threads.take(8).forEach { t ->
                FilterChip(selected = t.id == threadId, onClick = { vm.openLilThread(t.id) }, label = { Text(t.title, maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("lil_thread_${t.id}"))
            }
        }
        threads.firstOrNull { it.id == threadId }?.let { t ->
            TextButton(onClick = { vm.deleteLilThread(t.id) }, modifier = Modifier.testTag("lil_delete_thread")) { Text("Delete this chat", color = Color(0xFFFFB4AB)) }
        }
    }

    GlassCard {
        if (messages.isEmpty() && streaming == null) {
            Label("Ask Lil XV for a hook, a script, a music video plan, captions or a money plan. Try:")
            listOf("Write 5 hooks for a car meet video", "Plan a music video for my new single", "How do I get my first 1,000 followers?").forEach { q ->
                SuggestionChip(onClick = { draft = q }, label = { Text(q) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        messages.forEach { m -> LilBubble(m, onCopy = { copy(ctx, m.text) }, onSpeak = { tts?.speak(m.text, TextToSpeech.QUEUE_FLUSH, null, "lil_${m.id}") },
            onPin = { vm.pinToLil(m.text.take(300)) }, onShare = { share(ctx, m.text) }, onReport = { reporting = m }) }
        streaming?.let { partial ->
            Surface(color = Xv.RoyalBlue.copy(alpha = 0.55f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Text("Lil XV", color = Xv.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (partial.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Xv.Gold); Spacer(Modifier.width(8.dp)); Label("Thinking…")
                    } else Text(partial, color = Color.White, fontSize = 15.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        XvField(draft, { draft = it.take(4000) }, "Message Lil XV", "lil_input", singleLine = false)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                runCatching {
                    dictate.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to Lil XV"))
                }
            }, modifier = Modifier.size(48.dp).testTag("lil_dictate")) { Icon(Icons.Filled.Mic, contentDescription = "Speak your message", tint = Xv.GoldLight) }
            Spacer(Modifier.weight(1f))
            GoldButton(if (streaming != null) "Lil XV is typing…" else "Send", "lil_send", enabled = streaming == null && draft.isNotBlank()) {
                vm.sendToLil(draft); draft = ""
            }
        }
        remaining?.let { Label("$it Lil XV messages left today on ${s.tier.displayName}.", Color(0xFFB8C4E6)) }
        Label(LilXv.AI_NOTICE, Color(0xFFB8C4E6))
    }

    LilToolsCard(vm, s.tier, isOwner)

    GlassCard(title = "What Lil XV remembers about you") {
        if (pins.isEmpty()) Label("Nothing yet. Tap the pin under a reply, or add a fact below (your brand, audience, style).")
        pins.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("• ${p.text}", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.unpinFromLil(p.id) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Close, contentDescription = "Forget this", tint = Xv.GoldLight) }
            }
        }
        var fact by rememberSaveable { mutableStateOf("") }
        XvField(fact, { fact = it.take(300) }, "Add a fact (e.g. My brand colors are gold and royal blue)", "lil_pin_input")
        BlueButton("Remember this", "lil_pin_add", enabled = fact.isNotBlank()) { vm.pinToLil(fact); fact = "" }
    }

    reporting?.let { m -> ReportDialog(onDismiss = { reporting = null }) { reason, note -> vm.reportLilReply(m, reason, note); reporting = null } }
}

@Composable
private fun LilBubble(m: LilXvMessageEntity, onCopy: () -> Unit, onSpeak: () -> Unit, onPin: () -> Unit, onShare: () -> Unit, onReport: () -> Unit) {
    val mine = m.role == "user"
    Surface(
        color = if (mine) Xv.Gold.copy(alpha = 0.18f) else Xv.RoyalBlue.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("lil_msg_${m.id}"),
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(if (mine) "You" else "Lil XV", color = Xv.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(m.text, color = Color.White, fontSize = 15.sp)
            if (!mine) Row {
                IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy reply", tint = Xv.GoldLight) }
                IconButton(onClick = onSpeak, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.VolumeUp, contentDescription = "Read reply aloud", tint = Xv.GoldLight) }
                IconButton(onClick = onPin, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.PushPin, contentDescription = "Remember this", tint = Xv.GoldLight) }
                IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Share, contentDescription = "Share reply", tint = Xv.GoldLight) }
                IconButton(onClick = onReport, enabled = !m.reported, modifier = Modifier.size(48.dp).testTag("lil_report_${m.id}")) {
                    Icon(Icons.Filled.Flag, contentDescription = if (m.reported) "Reported" else "Report this reply", tint = if (m.reported) Color.Gray else Color(0xFFFFB4AB))
                }
            }
        }
    }
}

@Composable
private fun ReportDialog(onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var reason by remember { mutableStateOf(LilXv.REPORT_REASONS.first().first) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report this reply") },
        text = {
            Column {
                LilXv.REPORT_REASONS.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                        RadioButton(selected = reason == key, onClick = { reason = key }); Text(label)
                    }
                }
                OutlinedTextField(note, { note = it.take(500) }, label = { Text("Anything else? (optional)") })
            }
        },
        confirmButton = { GoldButton("Send report", "lil_report_send") { onSend(reason, note) } },
        dismissButton = { BlueButton("Cancel", "lil_report_cancel", onClick = onDismiss) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnerModelPicker(vm: XvViewModel) {
    val model by vm.lilOwnerModel.collectAsStateWithLifecycle()
    Label("Owner: Claude model", Xv.GoldLight)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(null to "Default (Opus 5.5)", "claude-haiku-5-5" to "Haiku 5.5", "claude-sonnet-5-5" to "Sonnet 5.5", "claude-opus-5-5" to "Opus 5.5").forEach { (id, label) ->
            FilterChip(selected = model == id, onClick = { vm.setLilOwnerModel(id) }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LilToolsCard(vm: XvViewModel, tier: LicenseTier, isOwner: Boolean) {
    val ctx = LocalContext.current
    val busy by vm.lilToolBusy.collectAsStateWithLifecycle()
    val result by vm.lilToolResult.collectAsStateWithLifecycle()
    var tool by rememberSaveable { mutableStateOf(LilTool.SCRIPT) }
    var main by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var format by rememberSaveable { mutableStateOf(LilScriptFormat.SHORTFORM) }
    var artist by rememberSaveable { mutableStateOf("") }
    var song by rememberSaveable { mutableStateOf("") }
    var platform by rememberSaveable { mutableStateOf("TikTok") }
    GlassCard(title = "Lil XV Studio Tools") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LilTool.values().forEach { t ->
                FilterChip(selected = t == tool, onClick = { tool = t }, label = { Text(t.label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("lil_tool_${t.name.lowercase()}"))
            }
        }
        if (tool == LilTool.SCRIPT) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LilScriptFormat.values().forEach { f ->
                    val allowed = !f.paidOnly || tier.isPaid || isOwner
                    FilterChip(selected = f == format, enabled = allowed, onClick = { format = f },
                        label = { Text(if (allowed) f.label else "${f.label} (paid)") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            XvField(title, { title = it.take(120) }, "Title", "lil_tool_title")
            if (format == LilScriptFormat.MUSIC_VIDEO) {
                XvField(artist, { artist = it.take(100) }, "Artist", "lil_tool_artist")
                XvField(song, { song = it.take(100) }, "Song", "lil_tool_song")
            }
        }
        if (tool == LilTool.HOOKS) XvField(platform, { platform = it.take(40) }, "Platform (TikTok, YouTube…)", "lil_tool_platform")
        XvField(main, { main = it.take(if (tool == LilTool.CLIPS) 30000 else 2000) }, tool.hint, "lil_tool_main", singleLine = false)
        GoldButton(if (busy) "Lil XV is working…" else "Run ${tool.label}", "lil_tool_run", Modifier.fillMaxWidth(), enabled = !busy && main.isNotBlank()) {
            val extra = when (tool) {
                LilTool.SCRIPT -> mapOf("format" to format.name, "title" to title, "artist" to artist, "song" to song)
                LilTool.HOOKS -> mapOf("platform" to platform)
                LilTool.CLIPS -> mapOf("count" to Tiers.capabilities(tier).clipsPerBatch.toString())
                else -> emptyMap()
            }
            vm.runLilTool(tool, main, extra)
        }
        result?.let { (label, text) ->
            Spacer(Modifier.height(8.dp))
            Text(label, color = Xv.GoldLight, fontWeight = FontWeight.Bold)
            Text(text, color = Color.White, fontSize = 14.sp, modifier = Modifier.background(Xv.RoyalBlue.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).padding(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BlueButton("Copy", "lil_tool_copy") { copy(ctx, text) }
                BlueButton("Share", "lil_tool_share") { share(ctx, text) }
            }
            Label(LilXv.AI_NOTICE, Color(0xFFB8C4E6))
        }
    }
}

@Composable
private fun rememberTts(ctx: Context): TextToSpeech? {
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(ctx.applicationContext) { status -> if (status == TextToSpeech.SUCCESS) { engine?.language = Locale.US; tts = engine } }
        onDispose { engine?.stop(); engine?.shutdown() }
    }
    return tts
}

private fun copy(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("Lil XV", text))
}

private fun share(ctx: Context, text: String) {
    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share")) }
}
