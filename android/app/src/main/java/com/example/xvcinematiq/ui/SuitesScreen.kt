package com.example.xvcinematiq

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xvcinematiq.domain.*
import com.example.xvcinematiq.ui.*

// ================= TAB: XV SUITES (Video Suite + Dropship Suite) =================
@Composable
fun SuitesScreen(vm: XvViewModel) {
    var suite by rememberSaveable { mutableStateOf(0) }
    Text("XV SUITES", color = Xv.GoldLight, fontWeight = FontWeight.Black, fontSize = 22.sp, modifier = Modifier.padding(top = 12.dp))
    Label("Pick what you want to make. Every run has a goal, and Monetize Max checks it before it goes live.")
    Spacer(Modifier.height(8.dp))
    TabRow(selectedTabIndex = suite, containerColor = Xv.Obsidian, contentColor = Xv.GoldLight) {
        Tab(selected = suite == 0, onClick = { suite = 0 }, text = { Text("XV Video Suite") }, modifier = Modifier.testTag("suite_video"))
        Tab(selected = suite == 1, onClick = { suite = 1 }, text = { Text("XV Dropship Suite") }, modifier = Modifier.testTag("suite_dropship"))
    }
    Spacer(Modifier.height(8.dp))
    if (suite == 0) VideoSuite(vm) else DropshipSuite()
}

@Composable
private fun VideoSuite(vm: XvViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var picked by rememberSaveable { mutableStateOf<VideoWorkflow?>(null) }
    GlassCard(title = "What are we making?") {
        VideoWorkflow.values().toList().chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                row.forEach { w ->
                    val locked = !w.availableFor(settings.tier)
                    val selected = picked == w
                    Button(
                        onClick = { picked = w },
                        enabled = !locked,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) Xv.Gold else Xv.RoyalBlue,
                            contentColor = if (selected) Xv.Obsidian else Xv.GoldLight,
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 72.dp).testTag("wf_${w.name.lowercase()}"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(w.label, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (locked) Text("Paid tier", fontSize = 10.sp)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    picked?.let { WorkflowRunner(vm, it) }
}

@Composable
private fun WorkflowRunner(vm: XvViewModel, w: VideoWorkflow) {
    var title by rememberSaveable(w) { mutableStateOf("") }
    var hook by rememberSaveable(w) { mutableStateOf(false) }
    var cta by rememberSaveable(w) { mutableStateOf(false) }
    var product by rememberSaveable(w) { mutableStateOf(false) }
    var merch by rememberSaveable(w) { mutableStateOf(false) }
    var ai by rememberSaveable(w) { mutableStateOf(true) }
    var aiLabel by rememberSaveable(w) { mutableStateOf(true) }
    var others by rememberSaveable(w) { mutableStateOf(w == VideoWorkflow.AI_EDIT_POST_PRO) }
    var credit by rememberSaveable(w) { mutableStateOf(false) }
    var platforms by remember(w) { mutableStateOf(setOf(Platform.TIKTOK, Platform.INSTAGRAM, Platform.YOUTUBE)) }
    var report by remember(w) { mutableStateOf<MonetizeReport?>(null) }

    GlassCard(title = w.label) {
        Label(w.tagline)
        Spacer(Modifier.height(6.dp))
        Text("GOAL: ${w.successGoal}", color = Xv.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.testTag("wf_goal"))
        Spacer(Modifier.height(6.dp))
        w.steps.forEachIndexed { i, s -> Label("${i + 1}. $s") }
        Spacer(Modifier.height(8.dp))
        XvField(title, { title = it; report = null }, "Title", "wf_title")
    }

    GlassCard(title = "XV Monetize Max (final check before deploy)") {
        @Composable fun check(label: String, value: Boolean, tag: String, set: (Boolean) -> Unit) =
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(label, color = Xv.GoldLight, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = value, onCheckedChange = { set(it); report = null }, modifier = Modifier.testTag(tag))
            }
        check("Hook in the first second", hook, "mm_hook") { hook = it }
        check("Call to action (follow / shop / comment)", cta, "mm_cta") { cta = it }
        check("Product link tagged", product, "mm_product") { product = it }
        check("Merch tie-in", merch, "mm_merch") { merch = it }
        check("Made with AI", ai, "mm_ai") { ai = it }
        if (ai) check("'Made with AI' label on", aiLabel, "mm_ai_label") { aiLabel = it }
        check("Uses someone else's footage", others, "mm_others") { others = it }
        if (others) check("Original creator credited", credit, "mm_credit") { credit = it }
        PlatformPicker(platforms, "mm_pf") { platforms = it; report = null }
        Spacer(Modifier.height(8.dp))
        GoldButton("Run Monetize Max", "mm_run", Modifier.fillMaxWidth()) {
            report = MonetizeMax.review(MonetizeInput(w, title, hook, cta, product, merch, ai, aiLabel, others, credit, platforms))
        }
    }

    report?.let { r ->
        GlassCard(title = "Monetize Max score: ${r.score}/100") {
            if (r.blockers.isNotEmpty()) {
                Text("Fix before deploying:", color = Xv.Gold, fontWeight = FontWeight.Bold)
                r.blockers.forEach { Label("• $it") }
                Spacer(Modifier.height(6.dp))
            }
            Horizon.values().forEach { h ->
                val items = (r.revenue + r.partnerships).filter { it.horizon == h }
                if (items.isNotEmpty()) {
                    Text(h.label.uppercase(), color = Xv.GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    items.forEach { Label("• ${it.text}") }
                    Spacer(Modifier.height(4.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            GoldButton(if (r.readyToDeploy) "Deploy" else "Fix the items above to deploy", "mm_deploy", Modifier.fillMaxWidth(), enabled = r.readyToDeploy) {
                vm.deployContent(w, title, platforms.toList(), r)
            }
        }
    }
}

@Composable
private fun DropshipSuite() {
    val ctx = LocalContext.current
    GlassCard(title = "Start here: what dropshipping is (60 seconds)") {
        if (DropshipAcademy.INSTRUCTOR_VIDEO_URL.isNotBlank()) {
            GoldButton("Play the instructor video", "ds_play", Modifier.fillMaxWidth()) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DropshipAcademy.INSTRUCTOR_VIDEO_URL)))
            }
            Spacer(Modifier.height(8.dp))
        } else {
            Label("Instructor video coming soon. Here's what she says:", Xv.Gold)
            Spacer(Modifier.height(4.dp))
        }
        Text(DropshipAcademy.SCRIPT, color = Xv.GoldLight, fontSize = 13.sp, modifier = Modifier.testTag("ds_script"))
        Spacer(Modifier.height(4.dp))
        Text("Voice: ${DropshipAcademy.INSTRUCTOR_VOICE_NAME}", color = Xv.Gold, fontSize = 11.sp)
    }
    DropshipAcademy.LESSONS.forEachIndexed { i, l ->
        GlassCard(title = "${i + 1}. ${l.title}") {
            Label(l.body)
            Spacer(Modifier.height(4.dp))
            Text("In XV: ${l.inApp}", color = Xv.Gold, fontSize = 12.sp)
        }
    }
}
