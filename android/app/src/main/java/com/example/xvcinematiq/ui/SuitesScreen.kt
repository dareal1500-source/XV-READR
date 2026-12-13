package com.example.xvcinematiq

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
        Tab(selected = suite == 1, onClick = { suite = 1 }, text = { Text("XV Writers Suite") }, modifier = Modifier.testTag("suite_writers"))
        Tab(selected = suite == 2, onClick = { suite = 2 }, text = { Text("XV Dropship Suite") }, modifier = Modifier.testTag("suite_dropship"))
    }
    Spacer(Modifier.height(8.dp))
    when (suite) { 0 -> VideoSuite(vm); 1 -> WritersSuite(vm); else -> DropshipSuite() }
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

// ---------------- XV Writers Suite ----------------
private fun copyText(ctx: Context, label: String, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun WritersSuite(vm: XvViewModel) {
    val p by vm.writers.collectAsStateWithLifecycle()
    var stage by rememberSaveable { mutableStateOf(WriterStage.INSPIRATION) }
    GlassCard(title = "Your story, step by step") {
        WriterStage.values().forEachIndexed { i, s ->
            val selected = s == stage
            Button(
                onClick = { stage = s },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected) Xv.Gold else Xv.RoyalBlue,
                    contentColor = if (selected) Xv.Obsidian else Xv.GoldLight,
                ),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 48.dp).testTag("ws_${s.name.lowercase()}"),
            ) { Text("${i + 1}. ${s.label}", fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(4.dp))
        Label(stage.purpose, Xv.Gold)
    }
    when (stage) {
        WriterStage.INSPIRATION -> InspirationStage(vm, p)
        WriterStage.STORY_WRITER -> StoryWriterStage(vm, p)
        WriterStage.SCREENPLAY -> ScreenplayStage(vm, p)
        WriterStage.MARKETING -> MarketingStage(p)
        WriterStage.DISTRIBUTION -> DistributionStage(vm, p)
    }
}

@Composable
private fun InspirationStage(vm: XvViewModel, p: WritersProject) {
    GlassCard(title = "Inspiration") {
        XvField(p.title, { t -> vm.updateWriters { it.copy(title = t) } }, "Title", "ws_title")
        XvField(p.genre, { g -> vm.updateWriters { it.copy(genre = g) } }, "Genre (drama, comedy, thriller...)", "ws_genre")
        XvField(p.inspiration, { s -> vm.updateWriters { it.copy(inspiration = s) } }, "What story are you telling? (2-4 sentences)",
            "ws_inspiration", singleLine = false, modifier = Modifier.heightIn(min = 120.dp))
        Text("${p.inspiration.length} characters (keep it short: under 400)", color = Xv.Gold, fontSize = 11.sp)
    }
}

@Composable
private fun StoryWriterStage(vm: XvViewModel, p: WritersProject) {
    GlassCard(title = "Draft") {
        Label("Write freely. Tip: start scenes with INT. or EXT., write dialogue as NAME: line, and music as MUSIC: song.")
        XvField(p.draft, { d -> vm.updateWriters { it.copy(draft = d) } }, "Draft", "ws_draft",
            singleLine = false, modifier = Modifier.heightIn(min = 220.dp))
    }
    GlassCard(title = "Character matrix") {
        p.characters.forEachIndexed { i, c ->
            Text("${c.name.ifBlank { "Character ${i + 1}" }}: ${c.developmentPercent}% developed", color = Xv.GoldLight, fontWeight = FontWeight.Bold)
            fun upd(f: (StoryCharacter) -> StoryCharacter) = vm.updateWriters { pr ->
                pr.copy(characters = pr.characters.mapIndexed { j, x -> if (j == i) f(x) else x })
            }
            XvField(c.name, { v -> upd { it.copy(name = v) } }, "Name", "ws_c${i}_name")
            XvField(c.role, { v -> upd { it.copy(role = v) } }, "Role (lead, rival, mentor...)", "ws_c${i}_role")
            XvField(c.want, { v -> upd { it.copy(want = v) } }, "Wants (outer goal)", "ws_c${i}_want")
            XvField(c.need, { v -> upd { it.copy(need = v) } }, "Needs (inner truth)", "ws_c${i}_need")
            XvField(c.flaw, { v -> upd { it.copy(flaw = v) } }, "Flaw", "ws_c${i}_flaw")
            XvField(c.arc, { v -> upd { it.copy(arc = v) } }, "Arc (how they change)", "ws_c${i}_arc")
            XvField(c.voice, { v -> upd { it.copy(voice = v) } }, "Voice (how they talk)", "ws_c${i}_voice")
            TextButton(onClick = { vm.updateWriters { pr -> pr.copy(characters = pr.characters.filterIndexed { j, _ -> j != i }) } },
                modifier = Modifier.testTag("ws_c${i}_remove")) { Text("Remove", color = Xv.Gold) }
            HorizontalDivider(color = Xv.Gold.copy(alpha = 0.3f))
        }
        GoldButton("Add character", "ws_add_char", Modifier.fillMaxWidth()) {
            vm.updateWriters { it.copy(characters = it.characters + StoryCharacter(name = "")) }
        }
    }
}

@Composable
private fun ScreenplayStage(vm: XvViewModel, p: WritersProject) {
    val ctx = LocalContext.current
    var editing by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf("") }
    GlassCard(title = "Screenplay Builder") {
        GoldButton(if (p.elements.isEmpty()) "Build screenplay from draft" else "Rebuild from draft (replaces edits)", "ws_build", Modifier.fillMaxWidth(),
            enabled = p.draft.isNotBlank()) {
            vm.updateWriters { it.copy(elements = ScreenplayBuilder.build(it.draft)) }
        }
        if (p.elements.isNotEmpty()) {
            val b = ScreenplayBuilder.breakdown(p.elements)
            Spacer(Modifier.height(6.dp))
            Label("${b.scenes} scenes • ${b.locations.size} locations • ${b.speakingParts.size} speaking parts • ${b.musicCues.size} music cues • ${b.wordCount} words")
            Spacer(Modifier.height(6.dp))
            BlueButton("Copy screenplay (Fountain)", "ws_copy_fountain", Modifier.fillMaxWidth()) {
                copyText(ctx, "Screenplay", ScreenplayBuilder.toFountain(p.title, p.elements))
            }
        }
    }
    if (p.elements.isNotEmpty()) {
        GlassCard(title = "Elements (each held separately; tap to edit)") {
            p.elements.forEach { e ->
                if (editing == e.id) {
                    XvField(editText, { editText = it }, e.type.name.replace('_', ' '), "ws_edit_${e.id}", singleLine = false)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { vm.updateWriters { it.copy(elements = ScreenplayBuilder.edit(it.elements, e.id, editText)) }; editing = null }) { Text("Save", color = Xv.Gold) }
                        TextButton(onClick = { vm.updateWriters { it.copy(elements = ScreenplayBuilder.move(it.elements, e.id, -1)) } }) { Text("Up", color = Xv.GoldLight) }
                        TextButton(onClick = { vm.updateWriters { it.copy(elements = ScreenplayBuilder.move(it.elements, e.id, 1)) } }) { Text("Down", color = Xv.GoldLight) }
                        TextButton(onClick = { vm.updateWriters { it.copy(elements = ScreenplayBuilder.delete(it.elements, e.id)) }; editing = null }) { Text("Delete", color = Xv.GoldLight) }
                    }
                } else {
                    TextButton(onClick = { editing = e.id; editText = e.text }, modifier = Modifier.fillMaxWidth().testTag("ws_el_${e.id}")) {
                        Text("Sc ${e.scene} • ${e.type.name.replace('_', ' ')}: ${e.text}", color = Xv.GoldLight, fontSize = 12.sp, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketingStage(p: WritersProject) {
    val ctx = LocalContext.current
    val kit = remember(p) { WritersMarketing.kit(p) }
    GlassCard(title = "Marketing, Collab & Promo") {
        Text("Tagline", color = Xv.Gold, fontWeight = FontWeight.Bold); Label(kit.tagline)
        Spacer(Modifier.height(6.dp))
        Text("Announcement post", color = Xv.Gold, fontWeight = FontWeight.Bold); Label(kit.announcementPost)
        BlueButton("Copy post", "ws_copy_post", Modifier.fillMaxWidth()) { copyText(ctx, "Post", kit.announcementPost) }
        Spacer(Modifier.height(6.dp))
        Text("Trailer beats", color = Xv.Gold, fontWeight = FontWeight.Bold); kit.trailerBeats.forEach { Label("• $it") }
        Spacer(Modifier.height(6.dp))
        Text("Collab targets", color = Xv.Gold, fontWeight = FontWeight.Bold); kit.collabTargets.forEach { Label("• $it") }
        Spacer(Modifier.height(6.dp))
        Text("Promo schedule", color = Xv.Gold, fontWeight = FontWeight.Bold); kit.promoSchedule.forEach { Label("• $it") }
    }
}

@Composable
private fun DistributionStage(vm: XvViewModel, p: WritersProject) {
    GlassCard(title = "Development & Distribution") {
        WritersDistribution.PIPELINE.forEachIndexed { i, s ->
            Label("${i + 1}. ${s.name}" + if (s.automatable) "  (can run automatically)" else "  (you)")
        }
        Spacer(Modifier.height(8.dp))
        GoldButton("Send to automation", "ws_send_auto", Modifier.fillMaxWidth(), enabled = p.elements.isNotEmpty()) { vm.sendWritersRelease() }
        if (p.elements.isEmpty()) Text("Build the screenplay first.", color = Xv.Gold, fontSize = 11.sp)
    }
}
