package com.example.xvcinematiq.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xvcinematiq.XvViewModel
import com.example.xvcinematiq.domain.LaunchPhase
import com.example.xvcinematiq.domain.LaunchPlan
import kotlinx.coroutines.delay
import java.time.Instant

/** Owner-only launch control room: countdown, checklist, live numbers, promo plan and ready messages. */
@Composable
fun LaunchScreen(vm: XvViewModel) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val stats by vm.launchStats.collectAsStateWithLifecycle()
    val claude by vm.claudeStatus.collectAsStateWithLifecycle()
    val reports by vm.aiReports.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { vm.refreshLaunch(); while (true) { delay(30_000); now = Instant.now() } }
    val phase = LaunchPlan.phase(now)
    val cd = LaunchPlan.countdown(now)
    val done = LaunchPlan.doneSet(s.launchChecklist)

    Text("Launch Control", color = Xv.GoldLight, fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp))

    GlassCard {
        Surface(color = if (phase == LaunchPhase.LIVE) Color(0xFF10B981) else Xv.Gold, shape = RoundedCornerShape(8.dp)) {
            Text(phase.badge, color = Xv.Obsidian, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(if (cd.over) "XV Cinematiq is public." else "${cd.days}d : ${cd.hours}h : ${cd.minutes}m",
            color = Color.White, fontSize = 30.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("launch_countdown"))
        Label("until the public drop • Dec 31, 7 PM CT")
        Label("Checklist: ${done.size} of ${LaunchPlan.CHECKLIST.size} done", Xv.GoldLight)
    }

    GlassCard(title = "Live numbers") {
        val st = stats
        if (st == null) Label("Tap Refresh. Needs your Owner API key in the Motherboard (Treasury tab).")
        else {
            Label("Installs: ${st.installs} (${st.installsToday} today)")
            Label("Tiers: " + st.tiers.entries.joinToString(" • ") { (k, v) -> "${tierName(k)} $v" }.ifBlank { "—" })
            Label("Lil XV today: ${st.lilXvCallsToday} calls from ${st.lilXvCreatorsToday} creators")
            Label("Renders today: ${st.rendersToday} • Reported AI replies: ${st.reportsTotal}")
        }
        claude?.let { Label("Claude: $it", Xv.GoldLight) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("Refresh", "launch_refresh") { vm.refreshLaunch() }
            BlueButton("Test Lil XV", "launch_test_claude") { vm.checkClaude() }
        }
        if (reports.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Label("Latest reported replies:", Xv.GoldLight)
            reports.take(5).forEach { Label("• $it") }
        }
    }

    GlassCard(title = "Launch checklist") {
        LaunchPlan.CHECKLIST.forEach { item ->
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Checkbox(checked = item.id in done, onCheckedChange = { vm.toggleLaunchItem(item.id) }, modifier = Modifier.testTag("launch_check_${item.id}"))
                Column(Modifier.padding(top = 12.dp)) {
                    Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(item.howTo, color = Color(0xFFB8C4E6), fontSize = 13.sp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BlueButton("Open Play Console", "launch_open_play") { open(ctx, LaunchPlan.PLAY_CONSOLE) }
        }
    }

    GlassCard(title = "Promo schedule (CT)") {
        LaunchPlan.PROMO.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(p.whenCt, color = Xv.GoldLight, fontSize = 13.sp, modifier = Modifier.width(130.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.what, color = Color.White, fontSize = 14.sp)
                    Text(p.status, color = if (p.status == "Scheduled") Color(0xFF10B981) else Color(0xFFF59E0B), fontSize = 12.sp)
                }
            }
        }
        GoldButton("Ask Lil XV for a fresh teaser script", "launch_ask_lil", Modifier.fillMaxWidth()) {
            vm.askLilXv("Write a 15-second behind-the-curtain teaser script for XV Cinematiq's private beta. Hook in the first second, show one thing the app makes, end with: comment INVITE for early access before Dec 31.")
        }
    }

    GlassCard(title = "Waitlist & links") {
        var play by rememberSaveable(s.playStoreUrl) { mutableStateOf(s.playStoreUrl) }
        var wait by rememberSaveable(s.waitlistUrl) { mutableStateOf(s.waitlistUrl) }
        XvField(wait, { wait = it.take(300) }, "VIP waitlist link", "launch_waitlist_url")
        XvField(play, { play = it.take(300) }, "Google Play link (add on Dec 31)", "launch_play_url")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("Save links", "launch_save_links") { vm.saveLaunchLinks(play, wait) }
            BlueButton("Waitlist in Shopify", "launch_open_waitlist") { open(ctx, LaunchPlan.SHOPIFY_WAITLIST_ADMIN) }
        }
    }

    GlassCard(title = "Ready-to-send messages") {
        MessageRow(ctx, "Reply to INVITE comments", LaunchPlan.inviteReply(s.waitlistUrl), "launch_msg_invite")
        MessageRow(ctx, "Dec 30 • 24-hour warning", LaunchPlan.warning24h(s.waitlistUrl), "launch_msg_warning")
        MessageRow(ctx, "Dec 31 • We're live", LaunchPlan.goLive(s.playStoreUrl, s.waitlistUrl), "launch_msg_live")
    }
}

@Composable
private fun MessageRow(ctx: Context, title: String, text: String, tag: String) {
    Text(title, color = Xv.GoldLight, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
    Text(text, color = Color.White, fontSize = 14.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BlueButton("Copy", "${tag}_copy") {
            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText(title, text))
        }
        BlueButton("Share", "${tag}_share") {
            runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share")) }
        }
    }
}

private fun tierName(k: String) = when (k) { "LITE_FREE" -> "Lite"; "CREATOR_SUPREME_500" -> "Creator Supreme"; "ENTERPRISE_2500" -> "Enterprise Empire"; else -> k }

private fun open(ctx: Context, url: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
