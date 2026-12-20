package com.example.xvcinematiq

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xvcinematiq.domain.LicenseTier
import com.example.xvcinematiq.domain.ReleaseState
import com.example.xvcinematiq.net.RenderCatalog
import com.example.xvcinematiq.ui.*

/** Script character limits per tier; the server enforces the same numbers. */
fun renderCharLimit(tier: LicenseTier, isOwner: Boolean): Int = when {
    isOwner -> 10_000
    tier == LicenseTier.ENTERPRISE_2500 -> 6_000
    tier == LicenseTier.CREATOR_SUPREME_500 -> 3_000
    else -> 600
}

fun rendersPerDay(tier: LicenseTier): Int = when (tier) {
    LicenseTier.ENTERPRISE_2500 -> 40
    LicenseTier.CREATOR_SUPREME_500 -> 10
    else -> 1
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RenderStudio(vm: XvViewModel, tier: LicenseTier) {
    val ctx = LocalContext.current
    val isOwner by vm.ownerUnlocked.collectAsStateWithLifecycle()
    val renders by vm.renders.collectAsStateWithLifecycle()
    val busy by vm.renderBusy.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var script by rememberSaveable { mutableStateOf("") }
    var voice by rememberSaveable { mutableStateOf(RenderCatalog.VOICES.first().id) }
    val stockAvatars by vm.stockAvatars.collectAsStateWithLifecycle()
    var avatar by rememberSaveable { mutableStateOf("") }
    var useMine by rememberSaveable { mutableStateOf(true) }
    val limit = renderCharLimit(tier, isOwner)
    val open = isOwner || s.isPublicReleaseEnabled || ReleaseState.isLaunched()

    LaunchedEffect(Unit) { vm.refreshRenders(); vm.loadStockAvatars() }
    LaunchedEffect(stockAvatars) { if (stockAvatars.none { it.id == avatar }) avatar = stockAvatars.firstOrNull()?.id ?: "" }

    GlassCard(title = "XV DYNO Cloud Render") {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.example.R.drawable.mascot_lil_xv), contentDescription = "Lil XV",
                modifier = Modifier.size(96.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Spacer(Modifier.width(12.dp))
            Text("Lil XV says: type it, tap Render, post it.", color = Xv.GoldLight, fontSize = 16.sp)
        }
        Label("Type a script and get a captioned 9:16 AI presenter video (1080p), voiced by ElevenLabs and rendered by HeyGen.")
        Label(if (isOwner) "Owner: no daily limit." else "${tier.displayName}: ${rendersPerDay(tier)} render(s) a day, up to $limit characters.", Xv.GoldLight)
        if (!open) Label("Renders open on launch day, ${ReleaseState.LAUNCH_DATE}.", Xv.GoldLight)
        XvField(title, { title = it.take(120) }, "Video title", "render_title")
        XvField(script, { script = it.take(limit) }, "Script (what the presenter says)", "render_script", singleLine = false)
        Label("${script.length} / $limit characters")
        if (isOwner) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Switch(checked = useMine, onCheckedChange = { useMine = it }, modifier = Modifier.testTag("render_use_mine"))
                Spacer(Modifier.width(8.dp))
                Label("Use my own avatar and voice clone")
            }
        }
        if (!isOwner || !useMine) {
            Label("Voice")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RenderCatalog.VOICES.forEach { v ->
                    FilterChip(selected = voice == v.id, onClick = { voice = v.id }, label = { Text(v.name, fontSize = 12.sp) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("render_voice_${v.name.lowercase()}"))
                }
            }
            Label("Presenter")
            if (stockAvatars.isEmpty()) Label("Presenters are being set up. Check back soon.", Xv.GoldLight)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                stockAvatars.forEach { a ->
                    FilterChip(selected = avatar == a.id, onClick = { avatar = a.id }, label = { Text(a.name, fontSize = 12.sp) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("render_avatar_${a.id.take(6)}"))
                }
            }
        }
        GoldButton(if (busy) "Sending…" else "Render video", "render_submit", Modifier.fillMaxWidth(), enabled = open && !busy) {
            vm.submitRender(title, script, voice, avatar.ifBlank { null }, useOwnerLikeness = isOwner && useMine)
        }
        Label("Videos are labeled as made with AI when posted. Only use your own words and likeness.")
    }

    GlassCard(title = "My Renders (${renders.size})") {
        if (renders.isEmpty()) Label("No renders yet.")
        renders.take(20).forEach { job ->
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(job.title, color = Xv.GoldLight, fontSize = 15.sp)
                Label(job.statusLabel + (job.error?.let { " • $it" } ?: ""))
                job.videoUrl?.let { url ->
                    BlueButton("Open video", "render_open_${job.jobId}") {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }
            }
        }
        BlueButton("Refresh", "render_refresh", Modifier.fillMaxWidth()) { vm.refreshRenders() }
    }
}
