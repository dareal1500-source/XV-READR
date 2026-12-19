package com.example.xvcinematiq

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.xvcinematiq.domain.*
import com.example.xvcinematiq.ui.*
import java.util.Locale

enum class StudioMode(val label: String) { SCRIPT("Script & Dominance"), RENDER("Cloud Render"), REELS("5 Promo Reels"), CLIPPER("Hyper-Clipper"), CLONING("Pure Gold Cloning") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineScreen(vm: XvViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val isOwner by vm.ownerUnlocked.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(StudioMode.SCRIPT) }
    Image(painterResource(R.drawable.hero_xv_films), contentDescription = "XV Films and Content", contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(170.dp).padding(top = 8.dp).clip(RoundedCornerShape(18.dp)))
    Text("XV DYNO Master Engine", color = Xv.GoldLight, fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp))
    Label("${s.tier.displayName} • ${Tiers.capabilities(s.tier).exportResolution}")
    if (!s.tier.isPaid) AdBanner(vm)
    OwnerIntroCard(vm, prominent = !s.tier.isPaid)
    MemoryCard(vm)
    if (isOwner && !s.isPublicReleaseEnabled) TierPreviewCard(vm, s.tier)
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StudioMode.values().filter { it != StudioMode.REELS || isOwner }.forEach { m ->
            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label, fontSize = 11.sp) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("mode_${m.name.lowercase()}"))
        }
    }
    when (mode) {
        StudioMode.SCRIPT -> ScriptStudio(vm, s.tier)
        StudioMode.RENDER -> RenderStudio(vm, s.tier)
        StudioMode.REELS -> if (isOwner) PromoReelsSuite(vm) else ScriptStudio(vm, s.tier)
        StudioMode.CLIPPER -> ClipperStudio(vm, s.tier)
        StudioMode.CLONING -> CloningStudio(vm, s.tier)
    }
}

@Composable
fun OwnerIntroCard(vm: XvViewModel, prominent: Boolean) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(prominent) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(ctx) { status -> if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US }
        tts = engine
        onDispose { engine.stop(); engine.shutdown() }
    }
    GlassCard(title = if (prominent) "Welcome from the Owner" else "Owner Intro") {
        Label("HeyGen avatar: ${s.ownerAvatarId}")
        Label("Voice clone: ${s.ownerVoiceId}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("Play Voice Intro", "play_owner_intro") { tts?.speak(OwnerIntro.SCRIPT, TextToSpeech.QUEUE_FLUSH, null, "owner_intro") }
            BlueButton("Watch on HeyGen", "open_owner_video", enabled = s.ownerVideoUrl.startsWith("https://")) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.ownerVideoUrl)))
            }
        }
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp).testTag("toggle_intro_transcript")) {
            Text(if (expanded) "Hide transcript" else "Show transcript")
        }
        if (expanded) Label(OwnerIntro.SCRIPT)
    }
}

@Composable
fun MemoryCard(vm: XvViewModel) {
    val countdown by vm.restoreCountdown.collectAsStateWithLifecycle()
    val checkpoints by vm.checkpoints.collectAsStateWithLifecycle()
    GlassCard(title = "Continuous Memory Vault") {
        Label("Policy: ${MemorySyncPolicy.NAME}")
        Label("Flush every ${MemorySyncPolicy.FLUSH_EVERY_PROMPTS} prompts or ${MemorySyncPolicy.FLUSH_EVERY_SECONDS}s • restore checkpoint every ${MemorySyncPolicy.RESTORE_EVERY_SECONDS}s (next in ${countdown}s)")
        Label("Vaults: ${MemorySyncPolicy.VAULTS.joinToString()} (sent via your Make webhook when public)")
        checkpoints.take(3).forEach { Label("✓ $it", Xv.GoldLight) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TierPreviewCard(vm: XvViewModel, tier: LicenseTier) {
    GlassCard(title = "Owner Preview (Private Stealth Mode only)") {
        Label("Switch tiers to test each power level. Customers upgrade on the web portal.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LicenseTier.values().forEach { t ->
                FilterChip(selected = t == tier, onClick = { vm.ownerPreviewTier(t) }, label = { Text(t.badge) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("preview_${t.name.lowercase()}"))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptStudio(vm: XvViewModel, tier: LicenseTier) {
    var title by rememberSaveable { mutableStateOf("") }
    var logline by rememberSaveable { mutableStateOf("") }
    var format by rememberSaveable { mutableStateOf(ScriptFormat.SHORTFORM_9_16) }
    var landscape by rememberSaveable { mutableStateOf(VIVID_LANDSCAPES[0]) }
    var camera by rememberSaveable { mutableStateOf(CAMERA_MOVES[0]) }
    var hook by rememberSaveable { mutableFloatStateOf(70f) }
    var rehook by rememberSaveable { mutableFloatStateOf(60f) }
    var cliff by rememberSaveable { mutableFloatStateOf(65f) }
    var seo by rememberSaveable { mutableFloatStateOf(50f) }
    var showStamp by remember { mutableStateOf<String?>(null) }
    val episodes by vm.episodes.collectAsStateWithLifecycle()
    val inputs = DominanceInputs(hook.toInt(), rehook.toInt(), cliff.toInt(), seo.toInt())

    GlassCard(title = "Script & Algorithm Dominance Optimizer") {
        XvField(title, { title = it }, "Episode title", "ep_title")
        XvField(logline, { logline = it }, "Logline / 0-3s hook line", "ep_logline")
        Label("Format")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ScriptFormat.values().forEach { f ->
                val allowed = f in Studio.allowedFormats(tier)
                FilterChip(selected = f == format, enabled = allowed, onClick = { format = f },
                    label = { Text(if (allowed) f.label else "${f.label} 🔒", fontSize = 10.sp) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("format_${f.name.lowercase()}"))
            }
        }
        if (format == ScriptFormat.FEATURE_FILM) {
            Label("Feature length: up to ${Studio.featureFilmMinutes(tier)} min • Vivid AI Landscape:")
            Image(painterResource(R.drawable.bg_vivid_landscape), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(12.dp)))
            ChoiceRow(VIVID_LANDSCAPES, landscape, "landscape") { landscape = it }
        }
        Label("Camera move")
        ChoiceRow(CAMERA_MOVES, camera, "camera") { camera = it }
        SliderRow("0-3s Hook", hook, "slider_hook") { hook = it }
        SliderRow("15s Pattern Re-Hook", rehook, "slider_rehook") { rehook = it }
        SliderRow("Cliffhanger", cliff, "slider_cliff") { cliff = it }
        SliderRow("SEO keywords", seo, "slider_seo") { seo = it }
        Text("Dominance Score: ${DominanceOptimizer.score(inputs)}/99", color = Xv.GoldLight, fontSize = 18.sp)
        RetentionCurve(DominanceOptimizer.retentionCurve(inputs))
        val meta = DominanceOptimizer.seoMetadata(title.ifBlank { "Untitled" }, logline.split(" ").filter { it.length > 3 }.take(5))
        Label("SEO: ${meta["hashtags"]}")
        GoldButton("Compile Script & Save Episode", "compile_episode", Modifier.fillMaxWidth()) {
            vm.createEpisode(title, logline, format, if (format == ScriptFormat.FEATURE_FILM) landscape else null, camera, inputs)
        }
    }
    GlassCard(title = "Episode Masters (${episodes.size})") {
        episodes.take(10).forEach { e ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.title, color = androidx.compose.ui.graphics.Color.White)
                    Label("${e.format} • ${e.dominanceScore}/99 • ${e.stampId ?: "stamping…"}")
                }
                BlueButton("Rights", "stamp_${e.id}", enabled = e.stampJson != null) { showStamp = e.stampJson }
            }
        }
    }
    showStamp?.let { json ->
        AlertDialog(onDismissRequest = { showStamp = null }, title = { Text("Cryptographic Rights Stamp") },
            text = { SelectionContainer { Text(json, fontSize = 12.sp) } },
            confirmButton = { GoldButton("Close", "close_stamp") { showStamp = null } })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceRow(options: List<String>, selected: String, tagPrefix: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(o, fontSize = 11.sp) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("${tagPrefix}_${options.indexOf(o)}"))
        }
    }
}

@Composable
fun SliderRow(label: String, value: Float, tag: String, onChange: (Float) -> Unit) {
    Label("$label: ${value.toInt()}")
    Slider(value = value, onValueChange = onChange, valueRange = 0f..100f, modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
        colors = SliderDefaults.colors(thumbColor = Xv.Gold, activeTrackColor = Xv.GoldLight))
}

@Composable
fun RetentionCurve(points: List<Int>) {
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(vertical = 6.dp).testTag("retention_curve")) {
        val stepX = size.width / (points.size - 1)
        val path = Path()
        points.forEachIndexed { i, p ->
            val x = i * stepX
            val y = size.height * (1 - p / 100f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawLine(Xv.RoyalBlueBright, Offset(0f, size.height), Offset(size.width, size.height), 2f)
        drawPath(path, Xv.Gold, style = Stroke(width = 5f))
    }
    Label("Predicted retention across the video (start → end)")
}

@Composable
fun PromoReelsSuite(vm: XvViewModel) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val e = TextToSpeech(ctx) { }
        tts = e
        onDispose { e.stop(); e.shutdown() }
    }
    val ranked = Leaderboard.rank(stats.map { ReelStats(it.reelId, it.views, it.clicks, it.conversions, Cents(it.revenueCents), it.wavesDispatched) })
    val winner = Leaderboard.winner(ranked)
    GlassCard(title = "5 Opulent Promo Reels • XV DYNO Automated Campaign") {
        Label("Posts to ${PromoReels.PLATFORMS.joinToString { it.label }} every ${PromoReels.WAVE_INTERVAL_HOURS}h (waves ${PromoReels.waveOffsetsHours().joinToString { "+${it}h" }}).")
        Label(PromoReels.AI_DISCLOSURE, Xv.GoldLight)
        GoldButton(if (s.campaignStartEpoch == 0L) "Start 36h Campaign" else "Restart Campaign", "start_campaign", Modifier.fillMaxWidth()) { vm.startCampaign() }
    }
    PromoReels.reels.forEach { reel ->
        val st = stats.firstOrNull { it.reelId == reel.id }
        GlassCard(title = "Reel ${reel.id}: ${reel.title}" + if (winner?.reelId == reel.id) "  #1" else "") {
            KenBurns()
            BeatEqualizer(reel.bpm)
            Label(reel.voiceover)
            Label(reel.highlights.joinToString(" • "), Xv.GoldLight)
            st?.let {
                val r = ReelStats(it.reelId, it.views, it.clicks, it.conversions, Cents(it.revenueCents), it.wavesDispatched)
                Label("Views ${r.views} • Clicks ${r.clicks} • CTR ${"%.1f".format(r.ctrPercent)}% • Conv ${r.conversions} • \$${r.revenue.usd()} • Waves ${r.wavesDispatched}")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BlueButton("Play pitch", "reel_tts_${reel.id}") { tts?.speak(reel.voiceover, TextToSpeech.QUEUE_FLUSH, null, "reel_${reel.id}") }
                StatsEditor(vm, reel.id)
            }
        }
    }
    GlassCard(title = "Email API Providers (RFP)") {
        Label("Sends your needs + campaign results and asks for offer sheets to ${ProviderRfp.OFFER_SHEET_EMAIL} under a ${ProviderContract.TERM_MONTHS}-month lock.")
        GoldButton("Email API Providers", "email_rfp_engine", Modifier.fillMaxWidth()) {
            val summary = winner?.let { "Reel ${it.reelId} leads with ${it.views} views and \$${it.revenue.usd()} attributed revenue." }
            ctx.startActivity(rfpIntent(summary))
        }
    }
}

fun rfpIntent(summary: String?): Intent = Intent(Intent.ACTION_SENDTO).apply {
    data = Uri.parse("mailto:")
    putExtra(Intent.EXTRA_CC, arrayOf(ProviderRfp.OFFER_SHEET_EMAIL))
    putExtra(Intent.EXTRA_SUBJECT, ProviderRfp.subject())
    putExtra(Intent.EXTRA_TEXT, ProviderRfp.body(listOf("Avatar / video generation API", "Voice cloning + multilingual TTS", "LLM script writing", "Social posting API"), summary))
}

@Composable
fun StatsEditor(vm: XvViewModel, reelId: Int) {
    var open by remember { mutableStateOf(false) }
    BlueButton("Update stats", "reel_stats_$reelId") { open = true }
    if (open) {
        var views by remember { mutableStateOf("") }; var clicks by remember { mutableStateOf("") }
        var conv by remember { mutableStateOf("") }; var rev by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { open = false }, title = { Text("Reel $reelId results") },
            text = { Column {
                XvField(views, { views = it }, "Views", "stat_views", number = true)
                XvField(clicks, { clicks = it }, "Clicks", "stat_clicks", number = true)
                XvField(conv, { conv = it }, "Conversions", "stat_conv", number = true)
                XvField(rev, { rev = it }, "Attributed revenue (USD)", "stat_rev", number = true)
            } },
            confirmButton = { GoldButton("Save", "stat_save") {
                vm.recordReelStats(reelId, views.toLongOrNull() ?: 0, clicks.toLongOrNull() ?: 0, conv.toLongOrNull() ?: 0, parseUsd(rev) ?: Cents(0))
                open = false
            } })
    }
}

@Composable
fun KenBurns() {
    val t = rememberInfiniteTransition(label = "kenburns")
    val scale by t.animateFloat(1f, 1.15f, infiniteRepeatable(tween(6000), RepeatMode.Reverse), label = "scale")
    Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(14.dp))) {
        Image(painterResource(R.drawable.bg_creator_promo), contentDescription = "Promo reel preview",
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale))
        Image(painterResource(R.drawable.crest_xv_motion), contentDescription = null, modifier = Modifier.size(64.dp).clip(androidx.compose.foundation.shape.CircleShape).align(androidx.compose.ui.Alignment.Center))
    }
}


@Composable
fun BeatEqualizer(bpm: Int) {
    val beatMs = 60_000 / bpm
    val t = rememberInfiniteTransition(label = "eq")
    val bars = (0 until 12).map { i ->
        t.animateFloat(0.2f, 1f, infiniteRepeatable(tween(beatMs / 2, delayMillis = (i * 37) % beatMs), RepeatMode.Reverse), label = "bar$i")
    }
    Row(Modifier.fillMaxWidth().height(40.dp).padding(vertical = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        bars.forEach { b ->
            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                drawRect(Xv.Gold, topLeft = Offset(0f, size.height * (1 - b.value)), size = androidx.compose.ui.geometry.Size(size.width, size.height * b.value))
            }
        }
    }
    Label("$bpm BPM hip-hop soundscape")
}

@Composable
fun ClipperStudio(vm: XvViewModel, tier: LicenseTier) {
    val episodes by vm.episodes.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<Long?>(null) }
    var perClip by rememberSaveable { mutableStateOf("5.00") }
    val episode = episodes.firstOrNull { it.id == selected } ?: episodes.firstOrNull()
    GlassCard(title = "XV Hyper-Clipper & Monetizer • ${Tiers.capabilities(tier).clipsPerBatch} clips/batch") {
        if (episode == null) { Label("Create an episode in Script & Dominance first."); return@GlassCard }
        ChoiceRow(episodes.take(6).map { it.title + " #" + it.id }, episode.title + " #" + episode.id, "clip_ep") { v ->
            selected = v.substringAfterLast("#").toLongOrNull()
        }
        val runtime = when (episode.format) { "FEATURE_FILM" -> 5400; "SHORTFORM_9_16" -> 60; "MUSIC_VIDEO" -> 240; else -> 960 }
        val clips = remember(episode.id, tier) { HyperClipper.mine(episode.script, tier, runtime) }
        clips.forEach { c -> Label("Clip ${c.index}: ${c.startSec}s–${c.endSec}s • ${c.captionStyle} • \"${c.hook}\"") }
        XvField(perClip, { perClip = it }, "Revenue per clip to record (USD)", "clip_value", number = true)
        GoldButton("Blitz & Monetize (record to Treasury)", "blitz_monetize", Modifier.fillMaxWidth()) {
            parseUsd(perClip)?.let { vm.settleClips(episode, clips, it) }
        }
    }
}

@Composable
fun CloningStudio(vm: XvViewModel, tier: LicenseTier) {
    val chars by vm.characters.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var archetype by rememberSaveable { mutableStateOf("Leading Star") }
    var emotion by rememberSaveable { mutableFloatStateOf(60f) }
    var mine by rememberSaveable { mutableStateOf(false) }
    val spec = PureGoldCloning.spec(tier)
    GlassCard(title = "Pure Gold Voice & Avatar Cloning") {
        Label("${tier.badge}: ${spec.sampleRateHz / 1000.0}kHz voice • ${spec.languages} language(s) • ${spec.avatarFidelity} • slots ${spec.slots ?: "unlimited"} (used ${chars.size})")
        XvField(name, { name = it }, "Character name", "clone_name")
        ChoiceRow(listOf("Leading Star", "Narrator", "Villain", "Comic Relief"), archetype, "archetype") { archetype = it }
        SliderRow("Emotion intensity", emotion, "slider_emotion") { emotion = it }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Checkbox(mine, { mine = it }, modifier = Modifier.testTag("clone_consent"))
            Label("This is my own voice and face, and I consent to cloning it.")
        }
        GoldButton("Mint to Character Vault", "mint_character", Modifier.fillMaxWidth()) { vm.mintCharacter(name, archetype, emotion.toInt(), mine) }
        chars.take(8).forEach { Label("• ${it.name} (${it.archetype}) — ${it.voiceSpec}, ${it.avatarSpec}") }
    }
}

/**
 * Lite tier ad slot: a paid advertiser's ad when one is running, otherwise XV's own promo.
 * Both are clearly labeled. Paid tiers never see this.
 */
@Composable
fun AdBanner(vm: XvViewModel) {
    val ctx = LocalContext.current
    val sponsored by vm.sponsoredAd.collectAsStateWithLifecycle()
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { vm.loadSponsoredAd(); kotlinx.coroutines.delay(30_000); i = (i + 1) % PromoReels.reels.size }
    }
    val ad = sponsored
    GlassCard(modifier = Modifier.testTag("ad_slot")) {
        if (ad != null) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Badge("SPONSORED")
                Spacer(Modifier.width(8.dp))
                Text(ad.advertiser, color = Xv.GoldLight, fontSize = 14.sp)
            }
            Text(ad.headline, color = Xv.GoldLight, fontSize = 17.sp)
            Label(ad.body)
            BlueButton("Visit ${ad.advertiser}", "ad_visit") { vm.clickSponsoredAd(ad) { url -> ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
        } else {
            val reel = PromoReels.reels[i]
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Badge("AD • XV PROMO")
                Spacer(Modifier.width(8.dp))
                Text(reel.title, color = Xv.GoldLight, fontSize = 16.sp)
            }
            Label(reel.voiceover)
        }
        Label("Upgrade to Creator Supreme to remove ads and the watermark.", Xv.GoldLight)
    }
}
