package com.example.xvcinematiq

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xvcinematiq.domain.*
import com.example.xvcinematiq.ui.*

private fun copy(ctx: Context, label: String, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PlatformPicker(selected: Set<Platform>, tagPrefix: String, onChange: (Set<Platform>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Platform.values().forEach { p ->
            FilterChip(selected = p in selected, onClick = { onChange(if (p in selected) selected - p else selected + p) },
                label = { Text(p.label, fontSize = 11.sp) }, modifier = Modifier.heightIn(min = 48.dp).testTag("${tagPrefix}_${p.name.lowercase()}"))
        }
    }
}

// ================= TAB 2: XV GAMEPLAN & MERCH =================
@Composable
fun GameplanScreen(vm: XvViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val episodes by vm.episodes.collectAsStateWithLifecycle()
    val collabs by vm.collabs.collectAsStateWithLifecycle()
    val blasts by vm.blasts.collectAsStateWithLifecycle()
    val merch by vm.merch.collectAsStateWithLifecycle()
    var epId by remember { mutableStateOf<Long?>(null) }
    val ep = episodes.firstOrNull { it.id == epId } ?: episodes.firstOrNull()
    var platforms by remember { mutableStateOf(Platform.values().toSet()) }

    Text("XV Gameplan & Merch", color = Xv.GoldLight, fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp))
    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.example.R.drawable.logo_team_xv), contentDescription = "Team XV",
        modifier = Modifier.fillMaxWidth().height(150.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    GlassCard(title = "1. Locked Content Specs") {
        if (ep == null) Label("Make an episode on the Engine tab first.") else {
            ChoiceRow(episodes.take(6).map { it.title + " #" + it.id }, ep.title + " #" + ep.id, "gp_ep") { v -> epId = v.substringAfterLast("#").toLongOrNull() }
            Label("${ep.title} • ${ep.format} • ${ep.cameraMove} • ${ep.landscape ?: "XV Studio"} • Dominance ${ep.dominanceScore}/99 • ${ep.stampId}")
        }
    }
    GlassCard(title = "2. Inception Collab Procurement" + if (!s.tier.isPaid) " 🔒 paid tiers" else "") {
        var partner by rememberSaveable { mutableStateOf("") }
        var deal by rememberSaveable { mutableStateOf("") }
        var creatorAck by rememberSaveable { mutableStateOf(false) }
        var partnerAck by rememberSaveable { mutableStateOf(false) }
        ChoiceRow(listOf("Luxury Watch House", "Studio Lighting Co.", "Pro Audio Brand", "Cinema Lens Maker"), partner, "gp_partner") { partner = it }
        XvField(partner, { partner = it }, "Brand / vendor (or type your own)", "gp_partner_custom")
        XvField(deal, { deal = it }, "Deal value (USD)", "gp_deal", number = true)
        val cents = parseUsd(deal)
        // 3. Two-party off-app commission split
        if (cents != null && partner.isNotBlank()) Label(GameplanCommission.disclosure(partner, cents), Xv.GoldLight)
        Label("3. Off-app split: ${GameplanCommission.CREATOR}% Creator / ${GameplanCommission.OWNER}% Owner / ${GameplanCommission.APP}% App")
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Checkbox(creatorAck, { creatorAck = it }, modifier = Modifier.testTag("gp_creator_ack")); Label("Creator acknowledges the split")
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Checkbox(partnerAck, { partnerAck = it }, modifier = Modifier.testTag("gp_partner_ack")); Label("Partner acknowledged in writing")
        }
        GoldButton("Record Collab", "gp_record", Modifier.fillMaxWidth(), enabled = s.tier.isPaid && cents != null && partner.isNotBlank()) {
            vm.recordCollab(ep?.id, partner, cents!!, creatorAck, partnerAck)
        }
        collabs.take(5).forEach { Label("• ${it.partner}: \$${Cents(it.dealCents).usd()} (off-app)") }
    }
    GlassCard(title = "4. Automated Posting Schedule") {
        Label(GameplanSchedule.WAVES.joinToString(" → ") { it.first })
        PlatformPicker(platforms, "gp_platform") { platforms = it }
        GoldButton("Schedule 4 Waves", "gp_schedule", Modifier.fillMaxWidth(), enabled = ep != null && platforms.isNotEmpty()) { vm.scheduleGameplan(ep!!, platforms.toList()) }
    }
    GlassCard(title = "Direct Brand Sponsorship (no ad SDKs)") {
        var brand by rememberSaveable { mutableStateOf("") }
        var amount by rememberSaveable { mutableStateOf("") }
        XvField(brand, { brand = it }, "Sponsor brand", "sp_brand")
        XvField(amount, { amount = it }, "Amount (USD)", "sp_amount", number = true)
        Label(if (s.tier.isPaid) "Paid tier: 100% to creator." else "Lite: settles 40% creator / 50% owner / 10% app.")
        GoldButton("Record Sponsorship", "sp_record", Modifier.fillMaxWidth(), enabled = brand.isNotBlank() && parseUsd(amount) != null) {
            vm.recordSponsorship(brand, parseUsd(amount)!!)
        }
    }
    GlassCard(title = "Multi-Channel Promo Blast") {
        var msg by rememberSaveable { mutableStateOf("") }
        var hours by rememberSaveable { mutableStateOf("0") }
        var bp by remember { mutableStateOf(setOf(Platform.TIKTOK, Platform.INSTAGRAM)) }
        XvField(msg, { msg = it }, "Message / caption", "blast_msg", singleLine = false)
        XvField(hours, { hours = it }, "Post in how many hours", "blast_hours", number = true)
        PlatformPicker(bp, "blast_platform") { bp = it }
        GoldButton("Schedule Blast", "blast_schedule", Modifier.fillMaxWidth(), enabled = msg.isNotBlank() && bp.isNotEmpty()) {
            vm.scheduleBlast(ep?.id, bp.toList(), msg, hours.toIntOrNull() ?: 0)
        }
        blasts.take(5).forEach { Label("• [${it.status}] ${it.platforms}: ${it.message.take(40)}") }
    }
    GlassCard(title = "Zero-Inventory POD Merch Engine") {
        var phrase by rememberSaveable { mutableStateOf("") }
        var retail by rememberSaveable { mutableStateOf("49.99") }
        var cost by rememberSaveable { mutableStateOf("22.00") }
        XvField(phrase, { phrase = it }, "Catchphrase", "merch_phrase")
        XvField(retail, { retail = it }, "Retail price (USD)", "merch_retail", number = true)
        XvField(cost, { cost = it }, "Printify cost (USD)", "merch_cost", number = true)
        Label("Inventory held: 0 units • Printify POD + Shopify + TikTok Shop • Brand stamp ${Tiers.WATERMARK_ASSET}")
        GoldButton("Create Merch Drop", "merch_create", Modifier.fillMaxWidth(), enabled = phrase.isNotBlank()) {
            val r = parseUsd(retail); val c = parseUsd(cost)
            if (r != null && c != null) vm.createMerch(phrase, ep?.id, r, c)
        }
        merch.take(5).forEach { Label("• ${it.catchphrase} — \$${Cents(it.retailCents).usd()} (margin \$${Cents(it.retailCents - it.wholesaleCents).usd()})") }
    }
}

// ================= TAB 3: CODE FORGE =================
@Composable
fun ForgeScreen(vm: XvViewModel) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val log by vm.consoleLog.collectAsStateWithLifecycle()
    val webhooks by vm.webhooks.collectAsStateWithLifecycle()
    Text("Code Forge", color = Xv.GoldLight, fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp))
    MemoryCard(vm)
    GlassCard(title = "Claude Continuity Console") {
        var prompt by rememberSaveable { mutableStateOf("") }
        log.takeLast(6).forEach { Label(it) }
        XvField(prompt, { prompt = it }, "Continuity note / prompt", "console_prompt", singleLine = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("Log", "console_send") { vm.consolePrompt(prompt); prompt = "" }
            BlueButton("Wrap & Restore now", "console_wrap") { vm.manualWrapAndRestore() }
        }
        Label("Every 2 notes or 20s the console log is checkpointed and sent to your Make webhook (staged while private), where Make forwards it to Supermemory / Fast.io / S3.")
    }
    GlassCard(title = "Make.com / n8n Webhook") {
        var url by rememberSaveable(s.webhookUrl) { mutableStateOf(s.webhookUrl) }
        XvField(url, { url = it }, "https://hook.us2.make.com/…", "webhook_url")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("Save", "webhook_save") { vm.setWebhookUrl(url) }
            BlueButton("Test", "webhook_test") { vm.sendTestWebhook() }
            BlueButton("Send staged", "webhook_flush") { vm.flushStagedWebhooks() }
        }
        Label(if (s.isPublicReleaseEnabled) "PUBLIC: webhooks fire live." else "PRIVATE: webhooks are staged locally, nothing leaves the device.")
        webhooks.take(6).forEach { Label("• [${it.status}${it.responseCode?.let { c -> " $c" } ?: ""}] ${it.body.take(60)}") }
    }
    GlassCard(title = "Blueprints") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BlueButton("Copy Make pipeline", "copy_make") { copy(ctx, "make", Blueprints.MAKE_PIPELINE) }
            BlueButton("Copy Airtable schema", "copy_airtable") { copy(ctx, "airtable", Blueprints.AIRTABLE_SCHEMA) }
        }
        BlueButton("Copy OkHttp webhook snippet", "copy_okhttp", Modifier.fillMaxWidth()) { copy(ctx, "okhttp", Blueprints.OKHTTP_SNIPPET) }
        SelectionContainer { Text(Blueprints.MAKE_PIPELINE.take(400) + "…", fontSize = 11.sp) }
    }
}

object Blueprints {
    val MAKE_PIPELINE = """
        {"name":"XV Cinematiq Production & Merch Pipeline","flow":[
         {"step":1,"module":"gateway:CustomWebHook","label":"Receive XV Cinematiq app events"},
         {"step":2,"module":"airtable:ActionCreateRecord","label":"Save episode to Episodes_Master (Status=Render)"},
         {"step":3,"module":"elevenlabs:createTextToSpeech","label":"Voice with owner/creator clone"},
         {"step":4,"module":"heygen:createAVideo","label":"Render 9:16 captioned avatar video"},
         {"step":5,"module":"heygen:getAVideo","label":"Collect finished video URL"},
         {"step":6,"module":"make-nodes-late:addTiktokPost / addYoutubeVideo + facebook-pages + instagram-business","label":"Post to all platforms"},
         {"step":7,"module":"airtable:makeApiCall","label":"Write URLs back, Status=Ready_For_Distribution"}]}
    """.trimIndent()

    val AIRTABLE_SCHEMA = """
        {"base_name":"XV_Cinematiq_Command_Center","tables":[
         {"table_name":"Episodes_Master","fields":["Episode_Title","Series_Title","Episode_Number","Status","Account_Tier","Fountain_Script_Body","Voiceover_Text","Avatar_ID","HeyGen_Video_ID","Vertical_9_16_Clip_URL","Master_4K_Video_URL","Render_Notes"]},
         {"table_name":"Character_Vault","fields":["Character_Name","Moniker","Visual_Reference_Prompt","Reference_Image_URL","Cartesia_Voice_ID","Signature_Catchphrases"]},
         {"table_name":"Merchandise_Designs","fields":["Catchphrase_Hook","Linked_Episode","Status","Mockup_Asset_URL","Shopify_Product_URL","TikTok_Shop_URL","Retail_Price_USD"]},
         {"table_name":"Vendor_Revenue_Ledger","fields":["Month_Period","Partner_Provider","Affiliate_Tag","Gross_Referred_Compute_USD","XV_Vendor_Fee_25_Pct","Payout_Status"]}]}
    """.trimIndent()

    val OKHTTP_SNIPPET = """
        val body = json.toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(webhookUrl).post(body).build()
        if (isPublicReleaseEnabled) OkHttpClient().newCall(req).execute().use { println(it.code) }
    """.trimIndent()
}

// ================= TAB 4: CHECKOUT & PROVISION =================
@Composable
fun CheckoutScreen(vm: XvViewModel) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    Text("Checkout & Provision", color = Xv.GoldLight, fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp))
    LicenseTier.values().forEach { t ->
        val c = Tiers.capabilities(t)
        val split = Royalties.ownershipSplit(t)
        GlassCard(title = "${t.displayName} • ${t.badge}" + if (t == s.tier) "  (current)" else "") {
            Label("${c.exportResolution} • ${c.renderLanes}x lanes • ${c.clipsPerBatch} clips/batch")
            Label("Voice: ${c.voiceCloneSlots ?: "unlimited"} clone(s), ${c.voiceSampleRateHz / 1000.0}kHz, ${c.voiceLanguages} language(s) • Avatar: ${c.avatarFidelity}")
            Label("Feature film: ${c.featureFilmMinutes?.let { "$it min" } ?: "—"} • Rights: ${split.creatorPercent}% creator" +
                if (split.ownerPercent > 0) " / ${split.ownerPercent}% owner / ${split.applicationPercent}% app" else "")
            if (t.isPaid && t != s.tier) GoldButton("Upgrade on XV Portal (\$${t.priceUsd})", "checkout_${t.name.lowercase()}", Modifier.fillMaxWidth()) {
                vm.openCheckout(t) { url -> ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
        }
    }
    GlassCard(title = "External Web Portal Annex") {
        Label("Payments and 1:1 USD / USDC settlement happen on the XV web portal, never inside the app. Card and bank payments run through a licensed processor.")
        Label("Secure checkout by Stripe opens on launch day. After you pay, your license unlocks automatically; tap Refresh in Cloud Render if it hasn't shown yet.")
        BlueButton("Copy my portal link", "copy_portal", Modifier.fillMaxWidth()) { copy(ctx, "portal", vm.portalUrl()) }
    }
    GlassCard(title = "BYO-API Key Vault (.env)") {
        var name by rememberSaveable { mutableStateOf(KeyVault.REQUIRED[0]) }
        var key by remember { mutableStateOf("") }
        ChoiceRow(KeyVault.REQUIRED + KeyVault.OPTIONAL, name, "key_name") { name = it }
        OutlinedTextField(key, { key = it }, label = { Text("Paste key (stored only as a fingerprint)") },
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("key_value"))
        GoldButton("Bind Key", "key_bind", Modifier.fillMaxWidth(), enabled = key.isNotBlank()) { vm.bindKey(name, key); key = "" }
        s.maskedKeys.split(";").filter { it.contains("=") }.forEach { Label("✓ ${it.substringBefore("=")}: ${it.substringAfter("=").substringBefore("|")}") }
        val bound = s.maskedKeys.split(";").filter { it.contains("=") }.map { it.substringBefore("=") }
        KeyVault.missing(bound).takeIf { it.isNotEmpty() }?.let { Label("Still needed: ${it.joinToString()}", Xv.GoldLight) }
        BlueButton("Copy .env template", "copy_env", Modifier.fillMaxWidth()) { copy(ctx, "env", KeyVault.envTemplate()) }
    }
}

// ================= TAB 5: TREASURY & LEDGER =================
@Composable
fun TreasuryScreen(vm: XvViewModel) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val ledger by vm.ledger.collectAsStateWithLifecycle()
    val chars by vm.characters.collectAsStateWithLifecycle()
    val analytics by vm.analytics.collectAsStateWithLifecycle()
    val owner = Cents(ledger.sumOf { it.ownerCents }); val app = Cents(ledger.sumOf { it.appCents }); val creator = Cents(ledger.sumOf { it.creatorCents })

    val isOwner by vm.ownerUnlocked.collectAsStateWithLifecycle()
    Text(if (isOwner) "Owner Motherboard" else "Treasury & Earnings", color = Xv.GoldLight, fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp))
    if (!isOwner) {
        GlassCard(title = "Your Earnings (USD)") {
            Label("Creator share recorded: \$${creator.usd()}")
            Label(if (s.tier.isPaid) "Paid license: you keep 100% commercial rights." else "Lite: revenue splits 40% you / 50% XV Industries / 10% app.")
            Label("Payouts are made through the XV web portal.", Xv.GoldLight)
        }
        GlassCard(title = "Your Ledger") {
            ledger.take(15).forEach { Label("• ${it.kind}: ${it.description} — your share \$${Cents(it.creatorCents).usd()}") }
        }
        GlassCard(title = "Your Characters (${chars.size})") { chars.take(10).forEach { Label("• ${it.name} — ${it.voiceSpec}, ${it.avatarSpec}") } }
        return
    }
    GlassCard(title = "Owner Payouts") {
        val balance = OwnerPayouts.ownerBalance(ledger.sumOf { it.ownerCents }, ledger.sumOf { it.appCents })
        Text("Owed to XV Industries: \$${balance.usd()}", color = Xv.GoldLight, fontSize = 18.sp)
        Label("Your bank routing and account numbers go in Stripe, not in this app, so they can't be read off a lost or copied phone. Stripe pays out to that account.")
        Label(OwnerPayouts.INSTANT_PAYOUTS_NOTE)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("Set payout bank (Stripe)", "owner_payout_settings") { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OwnerPayouts.STRIPE_PAYOUT_SETTINGS))) }
            BlueButton("Balance & Instant Payout", "owner_instant_payout") { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OwnerPayouts.STRIPE_BALANCE))) }
        }
        BlueButton("Lock Motherboard", "owner_lock", Modifier.fillMaxWidth()) { vm.lockOwner() }
    }
    GlassCard(title = "Sponsored Ads") {
        val queue by vm.adQueue.collectAsStateWithLifecycle()
        LaunchedEffect(s.ownerApiKey) { vm.refreshAdQueue() }
        Label("Businesses buy ad space at the advertiser page and pay through Stripe. Paid ads wait here for your OK, then show to free users labeled Sponsored.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BlueButton("Advertiser page", "ads_page") { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(com.example.xvcinematiq.net.CinematiqApi.ADVERTISE_URL))) }
            BlueButton("Refresh", "ads_refresh") { vm.refreshAdQueue() }
        }
        if (s.ownerApiKey.isBlank()) Label("Add your Owner API key below to review ads.", Xv.GoldLight)
        else if (queue.isEmpty()) Label("No paid ads waiting for review.")
        queue.forEach { ad ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text("${ad.advertiser} • ${ad.pkg}", color = Xv.GoldLight, fontSize = 15.sp)
                Label(ad.headline); Label(ad.body); Label(ad.url); Label("Contact: ${ad.email}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldButton("Approve", "ad_approve_${ad.adId}") { vm.reviewAd(ad, true) }
                    BlueButton("Reject", "ad_reject_${ad.adId}") { vm.reviewAd(ad, false) }
                }
            }
        }
    }
    GlassCard(title = "XV Brand Kit") {
        Label("Your logos, used across the app and as the reference look for promo renders.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(com.example.R.drawable.logo_xv_motion to "XV Motion", com.example.R.drawable.logo_xv_films to "XV Films", com.example.R.drawable.logo_xv_ecosystem to "XV Ecosystem").forEach { (res, name) ->
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(res), contentDescription = name,
                    modifier = Modifier.weight(1f).aspectRatio(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
        }
    }
    GlassCard(title = "Owner API Access (Cloud Render)") {
        var key by rememberSaveable { mutableStateOf("") }
        Label(if (s.ownerApiKey.isBlank()) "No Owner API key on this phone yet." else "Owner API key saved (ends …${s.ownerApiKey.takeLast(4)}).")
        Label("The Owner API key lets this phone render with your own avatar and voice, with no daily limit, before launch. Keep it private.")
        XvField(key, { key = it }, "Paste Owner API key", "owner_api_key")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldButton("Save key", "owner_api_save") { vm.saveOwnerApiKey(key); key = "" }
            BlueButton("Remove", "owner_api_remove") { vm.saveOwnerApiKey("") }
        }
        if (s.apiDeviceId.isNotBlank()) Label("This phone's device ID: ${s.apiDeviceId}")
        BlueButton("Open public privacy policy", "owner_privacy_url", Modifier.fillMaxWidth()) {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(com.example.xvcinematiq.net.CinematiqApi.PRIVACY_URL)))
        }
    }
    GlassCard(title = "Settlement Totals (USD)") {
        Label("Owner \$${owner.usd()} • App \$${app.usd()} • Creator \$${creator.usd()}")
        Label("1:1 USD reserve (tracked here, settled on the web portal): \$${(owner + app).usd()}", Xv.GoldLight)
        BlueButton("Open Portal Annex", "treasury_portal", Modifier.fillMaxWidth()) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vm.portalUrl()))) }
    }
    GlassCard(title = "Dual-Provider Procurement & 36-Month Lock") {
        val locked = s.contractLockedEpochMonth >= 0
        var aName by rememberSaveable(s.providerAName) { mutableStateOf(s.providerAName) }
        var aCost by rememberSaveable(s.providerACents) { mutableStateOf(Cents(s.providerACents).usd()) }
        var bName by rememberSaveable(s.providerBName) { mutableStateOf(s.providerBName) }
        var bCost by rememberSaveable(s.providerBCents) { mutableStateOf(Cents(s.providerBCents).usd()) }
        XvField(aName, { aName = it }, "Provider 1", "prov_a_name"); XvField(aCost, { aCost = it }, "Provider 1 wholesale per key (USD)", "prov_a_cost", number = true)
        XvField(bName, { bName = it }, "Provider 2", "prov_b_name"); XvField(bCost, { bCost = it }, "Provider 2 wholesale per key (USD)", "prov_b_cost", number = true)
        val contract = ProviderContract(listOf(ApiProvider(aName, "a", parseUsd(aCost) ?: Cents(0)), ApiProvider(bName, "b", parseUsd(bCost) ?: Cents(0))),
            lockedAtMonth = s.contractLockedEpochMonth.takeIf { it >= 0 })
        Label("Combined wholesale \$${contract.combinedWholesale.usd()} → customer flat price \$${contract.customerFlatPrice.usd()} per key bundle", Xv.GoldLight)
        Label("Month-36 target: combined wholesale ≤ \$${contract.renegotiationTargetWholesale.usd()} (≥${ProviderContract.MIN_REDUCTION_PERCENT}% lower) → margin \$${contract.marginAfter(contract.renegotiationTargetWholesale).usd()}")
        if (locked) Label("LOCKED • renegotiate in ${contract.monthsUntilRenegotiation(XvViewModel.currentEpochMonth())} month(s)", Xv.GoldLight)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BlueButton("Save providers", "prov_save", enabled = !locked) {
                vm.setProviders(aName, parseUsd(aCost) ?: Cents(0), bName, parseUsd(bCost) ?: Cents(0))
            }
            GoldButton("Lock 36-Mo Contract", "prov_lock", enabled = !locked) { vm.lockContract() }
        }
        BlueButton("Email RFP", "email_rfp_treasury", Modifier.fillMaxWidth()) { ctx.startActivity(rfpIntent(null)) }
    }
    GlassCard(title = "Owner HeyGen Intro") {
        var avatar by rememberSaveable(s.ownerAvatarId) { mutableStateOf(s.ownerAvatarId) }
        var voice by rememberSaveable(s.ownerVoiceId) { mutableStateOf(s.ownerVoiceId) }
        var video by rememberSaveable(s.ownerVideoUrl) { mutableStateOf(s.ownerVideoUrl) }
        XvField(avatar, { avatar = it }, "HeyGen Avatar ID", "owner_avatar")
        XvField(voice, { voice = it }, "Voice Clone ID", "owner_voice")
        XvField(video, { video = it }, "HeyGen share video URL", "owner_video")
        GoldButton("Save Intro", "owner_save", Modifier.fillMaxWidth()) { vm.saveOwnerIntro(avatar, voice, video) }
    }
    GlassCard(title = "25% Vendor Clearinghouse & Lite Settlements") {
        var gross by rememberSaveable { mutableStateOf("") }
        var lite by rememberSaveable { mutableStateOf("") }
        Label("Tagged endpoints: ${VendorClearinghouse.taggedEndpoint("voice")} • ${VendorClearinghouse.taggedEndpoint("video")}")
        XvField(gross, { gross = it }, "Referred compute (USD)", "vendor_gross", number = true)
        parseUsd(gross)?.let { val r = VendorClearinghouse.calculate(it); Label("XV fee \$${r.xvFee.usd()} • partner keeps \$${r.partnerRetained.usd()}") }
        GoldButton("Record Vendor Fee", "vendor_record", Modifier.fillMaxWidth(), enabled = parseUsd(gross) != null) { vm.recordVendorFee(parseUsd(gross)!!) }
        XvField(lite, { lite = it }, "Lite revenue (USD) → 50 owner / 10 app / 40 creator", "lite_gross", number = true)
        GoldButton("Record Lite Settlement", "lite_record", Modifier.fillMaxWidth(), enabled = parseUsd(lite) != null) { vm.recordLiteSettlement(parseUsd(lite)!!, "") }
    }
    GlassCard(title = "Character Vault (${chars.size})") { chars.take(10).forEach { Label("• ${it.name} — ${it.voiceSpec}, ${it.avatarSpec}") } }
    GlassCard(title = "Ledger Stream") {
        ledger.take(15).forEach { Label("• ${it.kind}: ${it.description} — \$${Cents(it.grossCents).usd()} (O ${Cents(it.ownerCents).usd()} / A ${Cents(it.appCents).usd()} / C ${Cents(it.creatorCents).usd()})") }
    }
    GlassCard(title = "Analytics Bucket • ${CustomerRegistration.ANALYTICS_VAULT}") {
        analytics.take(10).forEach { Label("• ${it.event}: ${it.payloadJson}") }
        Label("Address and birth date are never written to the analytics bucket.")
    }
}
