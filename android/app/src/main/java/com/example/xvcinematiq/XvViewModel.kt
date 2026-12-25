package com.example.xvcinematiq

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.xvcinematiq.data.*
import com.example.xvcinematiq.domain.*
import com.example.xvcinematiq.net.ApiResult
import com.example.xvcinematiq.net.CinematiqApi
import com.example.xvcinematiq.net.DispatchResult
import com.example.xvcinematiq.net.RenderJob
import com.example.xvcinematiq.net.SponsoredAd
import com.example.xvcinematiq.net.AdReview
import com.example.xvcinematiq.net.WebhookDispatcher
import com.example.xvcinematiq.net.LilXvApi
import com.example.xvcinematiq.net.LilToolFormat
import com.example.xvcinematiq.net.LaunchStats
import com.example.xvcinematiq.net.RenderCatalog
import com.example.xvcinematiq.audio.MistaAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

class XvViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = XvDatabase.get(app).dao()
    private val prefs = Prefs(app)
    private val dispatcher = WebhookDispatcher()
    private val api = CinematiqApi()

    val settings: StateFlow<Settings> = prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val customer = dao.latestCustomer().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val episodes = dao.episodes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val characters = dao.characters().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val stats = dao.stats().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val blasts = dao.blasts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val merch = dao.merch().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val collabs = dao.collabs().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val ledger = dao.ledger().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val analytics = dao.analytics().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val webhooks = dao.webhooks().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun clearMessage() { _message.value = null }

    // ---- Memory heartbeat (app-side, 2 prompts / 20s flush + 30s restore checkpoint) ----
    private val heartbeat = MemoryHeartbeat(nowSec())
    private val _restoreCountdown = MutableStateFlow(MemorySyncPolicy.RESTORE_EVERY_SECONDS.toLong())
    val restoreCountdown: StateFlow<Long> = _restoreCountdown
    private val _checkpoints = MutableStateFlow<List<String>>(emptyList())
    val checkpoints: StateFlow<List<String>> = _checkpoints
    private val _consoleLog = MutableStateFlow<List<String>>(emptyList())
    val consoleLog: StateFlow<List<String>> = _consoleLog

    init {
        viewModelScope.launch {
            dao.seedStats(PromoReels.reels.map { PromoCampaignStatEntity(reelId = it.id) })
        }
        viewModelScope.launch { delay(3_000); syncTier() }
        viewModelScope.launch {
            while (true) {
                val now = nowSec()
                val actions = heartbeat.tick(now)
                if (actions.isNotEmpty()) recordCheckpoint(actions, now)
                _restoreCountdown.value = heartbeat.secondsUntilRestore(now)
                if (now % 60 == 0L) dispatchDueWaves()
                delay(1_000)
            }
        }
    }

    private suspend fun recordCheckpoint(actions: List<String>, now: Long) {
        val label = "${Instant.ofEpochSecond(now)} ${actions.joinToString("+")}"
        _checkpoints.value = (listOf(label) + _checkpoints.value).take(20)
        if ("flush" in actions) {
            sendWebhook("memory_sync", """{"policy":"${MemorySyncPolicy.NAME}","vaults":${MemorySyncPolicy.VAULTS.json()},"log":${_consoleLog.value.takeLast(4).json()}}""")
        }
    }

    fun consolePrompt(text: String) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        _consoleLog.value = (_consoleLog.value + "You: $text").takeLast(50)
        val now = nowSec()
        if (heartbeat.onPrompt(now)) recordCheckpoint(listOf("flush"), now)
    }

    fun manualWrapAndRestore() = viewModelScope.launch {
        val now = nowSec()
        heartbeat.onPrompt(now); heartbeat.onPrompt(now)
        recordCheckpoint(listOf("flush", "restore"), now)
        _message.value = "Memory checkpoint saved."
    }

    // ---- Registration ----
    fun register(form: RegistrationForm, region: String, onErrors: (Map<String, String>) -> Unit) = viewModelScope.launch {
        when (val r = CustomerRegistration.validate(form, LocalDate.now())) {
            is RegistrationResult.Invalid -> onErrors(r.errors)
            is RegistrationResult.Valid -> {
                dao.insertCustomer(
                    CustomerProfileEntity(
                        fullLegalName = form.fullLegalName.trim(), streetAddress = form.streetAddress.trim(),
                        dateOfBirth = form.dateOfBirth.trim(), email = form.email.trim(),
                        acceptedTermsAndPrivacy = true, allowDataSale = form.allowDataSale, createdAt = nowMs(),
                    ),
                )
                logAnalytics("customer_registered", CustomerRegistration.analyticsPayload(form, r.age, region))
                onErrors(emptyMap())
            }
        }
    }

    private suspend fun logAnalytics(event: String, payload: Map<String, String>) {
        val json = payload.entries.joinToString(",", "{", "}") { "\"${it.key}\":\"${it.value.esc()}\"" }
        dao.insertAnalytics(AnalyticsLogEntity(event = event, payloadJson = json, vault = CustomerRegistration.ANALYTICS_VAULT, createdAt = nowMs()))
    }

    // ---- Owner Motherboard (hidden) ----
    private val _ownerUnlocked = MutableStateFlow(false)
    val ownerUnlocked: StateFlow<Boolean> = _ownerUnlocked

    /** First use sets the owner passcode; afterwards it must match. Returns an error message or null. */
    fun unlockOwner(passcode: String, onResult: (String?) -> Unit) = viewModelScope.launch {
        val s = settings.value
        val result = withContext(Dispatchers.Default) {
            if (s.ownerPinHash.isEmpty()) {
                if (!OwnerAccess.isValidNew(passcode)) "Use at least ${OwnerAccess.MIN_LENGTH} digits (not all the same)."
                else {
                    val salt = OwnerAccess.newSalt()
                    val hash = OwnerAccess.hash(passcode, salt)
                    prefs.update { it.copy(ownerPinHash = hash, ownerPinSalt = salt) }
                    null
                }
            } else if (OwnerAccess.verify(passcode, s.ownerPinSalt, s.ownerPinHash)) null else "Wrong passcode."
        }
        if (result == null) _ownerUnlocked.value = true
        onResult(result)
    }

    fun lockOwner() { _ownerUnlocked.value = false }

    // ---- Stealth gate ----
    fun goPublic() = viewModelScope.launch {
        if (!_ownerUnlocked.value) { _message.value = "Only the owner can go public."; return@launch }
        prefs.update { it.copy(isPublicReleaseEnabled = true) }
        _message.value = "PUBLIC LIVE: external posting and webhooks are now enabled."
    }

    fun lockPrivate() = viewModelScope.launch {
        prefs.update { it.copy(isPublicReleaseEnabled = false) }
        _message.value = "Back in Private Stealth Mode."
    }

    /** Owner preview: switch tiers to test the app while private. Real upgrades happen on the web portal. */
    fun ownerPreviewTier(tier: LicenseTier) = viewModelScope.launch {
        if (!_ownerUnlocked.value) return@launch
        if (settings.value.isPublicReleaseEnabled) { _message.value = "Tier preview is only available in Private Stealth Mode."; return@launch }
        prefs.update { it.copy(tier = tier, mistaMuted = if (tier.isPaid) it.mistaMuted else false) }
    }

    // ---- Webhooks ----
    private suspend fun sendWebhook(kind: String, json: String): DispatchResult {
        val s = settings.value
        val body = """{"kind":"$kind","app":"XV Cinematiq","payload":$json}"""
        val url = s.webhookUrl.ifBlank { "unset://no-webhook-configured" }
        val result = if (s.isPublicReleaseEnabled && s.webhookUrl.isNotBlank()) {
            withContext(Dispatchers.IO) { dispatcher.post(s.webhookUrl, body, true) }
        } else DispatchResult.StagedPrivate
        dao.insertWebhook(
            StagedWebhookEntity(
                url = url, body = body, createdAt = nowMs(),
                status = when (result) { is DispatchResult.Sent -> "SENT"; is DispatchResult.Failed -> "FAILED"; else -> "STAGED_PRIVATE" },
                responseCode = (result as? DispatchResult.Sent)?.code ?: (result as? DispatchResult.Failed)?.code,
            ),
        )
        return result
    }

    fun setWebhookUrl(url: String) = viewModelScope.launch {
        if (url.isNotBlank() && !WebhookDispatcher.isAllowedUrl(url)) { _message.value = "Webhook must start with https://"; return@launch }
        prefs.update { it.copy(webhookUrl = url.trim()) }
        _message.value = "Webhook saved."
    }

    fun sendTestWebhook() = viewModelScope.launch {
        val r = sendWebhook("test", """{"hello":"XV DYNO"}""")
        _message.value = when (r) {
            DispatchResult.StagedPrivate -> "Staged (Private Stealth Mode or no webhook set). Nothing was sent."
            is DispatchResult.Sent -> "Sent (HTTP ${r.code})."
            is DispatchResult.Failed -> "Failed: ${r.reason}"
        }
    }

    fun flushStagedWebhooks() = viewModelScope.launch {
        val s = settings.value
        if (!s.isPublicReleaseEnabled || s.webhookUrl.isBlank()) { _message.value = "Go public and set a webhook first."; return@launch }
        var sent = 0
        for (w in dao.stagedWebhooks()) {
            val r = withContext(Dispatchers.IO) { dispatcher.post(s.webhookUrl, w.body, true) }
            dao.updateWebhook(w.copy(url = s.webhookUrl, status = if (r is DispatchResult.Sent) "SENT" else "FAILED", responseCode = (r as? DispatchResult.Sent)?.code))
            if (r is DispatchResult.Sent) sent++
        }
        _message.value = "Sent $sent staged webhook(s)."
    }

    // ---- Engine: episodes, clips, cloning ----
    fun createEpisode(title: String, logline: String, format: ScriptFormat, landscape: String?, camera: String, inputs: DominanceInputs) =
        viewModelScope.launch {
            val tier = settings.value.tier
            if (format !in Studio.allowedFormats(tier)) { _message.value = "${format.label} needs Creator Supreme or higher."; return@launch }
            val script = Studio.compileFountain(title.ifBlank { "Untitled" }, logline, format, tier, landscape)
            val now = nowMs()
            val id = dao.insertEpisode(
                EpisodeEntity(title = title.ifBlank { "Untitled" }, logline = logline, format = format.name, landscape = landscape,
                    cameraMove = camera, script = script, dominanceScore = DominanceOptimizer.score(inputs),
                    stampId = null, stampJson = null, createdAt = now),
            )
            val (stampId, stampJson) = RightsStamp.stamp(id.toString(), title, tier, customer.value?.email ?: "unregistered", Instant.ofEpochMilli(now).toString())
            dao.updateEpisode(episodes.value.firstOrNull { it.id == id }?.copy(stampId = stampId, stampJson = stampJson)
                ?: EpisodeEntity(id, title, logline, format.name, landscape, camera, script, DominanceOptimizer.score(inputs), stampId, stampJson, now))
            sendWebhook("episode_created", """{"episode_id":$id,"title":"${title.esc()}","format":"${format.name}","stamp":"$stampId"}""")
            _message.value = "Episode saved with rights stamp $stampId."
        }

    fun settleClips(episode: EpisodeEntity, clips: List<MinedClip>, grossPerClip: Cents) = viewModelScope.launch {
        val tier = settings.value.tier
        clips.forEach { c ->
            val s = Royalties.settle(tier, grossPerClip)
            dao.insertLedger(LedgerEntryEntity(kind = "CLIP", description = "${episode.title} clip ${c.index}", grossCents = grossPerClip.value,
                creatorCents = s.creator.value, ownerCents = s.owner.value, appCents = s.application.value, createdAt = nowMs()))
        }
        _message.value = "Recorded ${clips.size} clip settlement(s)."
    }

    fun mintCharacter(name: String, archetype: String, emotion: Int, ownLikeness: Boolean) = viewModelScope.launch {
        val tier = settings.value.tier
        if (!PureGoldCloning.canMint(dao.characterCount(), tier, ownLikeness)) {
            _message.value = if (!ownLikeness) "Confirm this is your own voice and face." else "Clone slots full for ${tier.badge}. Upgrade to add more."
            return@launch
        }
        val spec = PureGoldCloning.spec(tier)
        dao.insertCharacter(CharacterVaultEntity(name = name.ifBlank { "Character" }, archetype = archetype,
            voiceSpec = "${spec.sampleRateHz / 1000.0}kHz • ${spec.languages} language(s)", avatarSpec = spec.avatarFidelity,
            emotion = emotion, ownLikenessConfirmed = true, createdAt = nowMs()))
        _message.value = "Character minted to the vault."
    }

    // ---- Promo campaign (5 reels, every 36h) ----
    fun startCampaign() = viewModelScope.launch {
        prefs.update { it.copy(campaignStartEpoch = nowMs()) }
        PromoReels.reels.forEachIndexed { i, r ->
            dao.stat(r.id)?.let { dao.updateStat(it.copy(nextWaveAt = nowMs() + PromoReels.waveOffsetsHours()[i] * 3_600_000L)) }
        }
        dispatchDueWaves()
        _message.value = if (settings.value.isPublicReleaseEnabled) "Campaign started: a reel goes out every 36 hours." else "Campaign scheduled and staged (Private Stealth Mode)."
    }

    private suspend fun dispatchDueWaves() {
        if (settings.value.campaignStartEpoch == 0L) return
        val now = nowMs()
        for (stat in dao.stats().first()) {
            if (stat.nextWaveAt in 1..now && stat.wavesDispatched == 0) {
                val reel = PromoReels.reels.first { it.id == stat.reelId }
                val r = sendWebhook("promo_wave", """{"reel_id":${reel.id},"title":"${reel.title.esc()}","platforms":${PromoReels.PLATFORMS.map { it.name }.json()},"voiceover":"${reel.voiceover.esc()}","disclosure":"${PromoReels.AI_DISCLOSURE}"}""")
                if (r !is DispatchResult.Failed) dao.updateStat(stat.copy(wavesDispatched = stat.wavesDispatched + 1))
            }
        }
    }

    fun recordReelStats(reelId: Int, views: Long, clicks: Long, conversions: Long, revenue: Cents) = viewModelScope.launch {
        dao.stat(reelId)?.let { dao.updateStat(it.copy(views = views, clicks = clicks, conversions = conversions, revenueCents = revenue.value)) }
    }

    // ---- Gameplan, marketing, merch ----
    fun recordCollab(episodeId: Long?, partner: String, deal: Cents, creatorAck: Boolean, partnerAck: Boolean) = viewModelScope.launch {
        if (!settings.value.tier.isPaid) { _message.value = "Inception collab procurement is a paid-tier feature."; return@launch }
        if (!GameplanCommission.canRecord(creatorAck, partnerAck)) { _message.value = "Both parties must acknowledge the 80/15/5 split."; return@launch }
        dao.insertCollab(CollabDealEntity(episodeId = episodeId, partner = partner, dealCents = deal.value, creatorAcknowledged = true, partnerAcknowledged = true, createdAt = nowMs()))
        val s = GameplanCommission.split(deal)
        dao.insertLedger(LedgerEntryEntity(kind = "COLLAB", description = "Collab with $partner (settled off-app)", grossCents = deal.value,
            creatorCents = s.creator.value, ownerCents = s.owner.value, appCents = s.application.value, createdAt = nowMs()))
        sendWebhook("collab_recorded", """{"partner":"${partner.esc()}","deal_usd":"${deal.usd()}","split":"80/15/5"}""")
        _message.value = "Collab recorded. Invoice the commission off-app."
    }

    fun recordSponsorship(brand: String, amount: Cents) = viewModelScope.launch {
        val s = Royalties.settle(settings.value.tier, amount)
        dao.insertLedger(LedgerEntryEntity(kind = "SPONSORSHIP", description = "Direct sponsorship: $brand", grossCents = amount.value,
            creatorCents = s.creator.value, ownerCents = s.owner.value, appCents = s.application.value, createdAt = nowMs()))
        _message.value = "Sponsorship recorded."
    }

    // ---- XV Writers Suite: one project, saved as JSON so every element stays separate ----
    private val writersFile = java.io.File(getApplication<Application>().filesDir, "writers_project.json")
    private val _writers = MutableStateFlow(WritersProject())
    val writers: StateFlow<WritersProject> = _writers

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (writersFile.exists()) _writers.value = runCatching { WritersStore.fromJson(writersFile.readText()) }.getOrDefault(WritersProject())
        }
    }

    fun updateWriters(transform: (WritersProject) -> WritersProject) {
        _writers.value = transform(_writers.value)
        val snapshot = _writers.value
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { writersFile.writeText(WritersStore.toJson(snapshot)) }
    }

    fun sendWritersRelease() = viewModelScope.launch {
        val r = sendWebhook("writers_suite_release", WritersDistribution.automationPayload(_writers.value))
        _message.value = if (r is DispatchResult.Sent) "Sent to automation (Make)." else "Staged; it sends once the webhook is set."
    }

    /** XV Monetize Max gate: content deploys only after the review passes. */
    fun deployContent(workflow: VideoWorkflow, title: String, platforms: List<Platform>, report: MonetizeReport) = viewModelScope.launch {
        if (!report.readyToDeploy) {
            _message.value = "Monetize Max: fix ${report.blockers.size} item(s) before deploying."
            return@launch
        }
        logAnalytics("monetize_max_passed", mapOf("workflow" to workflow.name, "score" to report.score.toString()))
        scheduleBlast(null, platforms, "[${workflow.label}] $title", 0)
    }

    fun scheduleBlast(episodeId: Long?, platforms: List<Platform>, message: String, inHours: Int) = viewModelScope.launch {
        val at = nowMs() + inHours * 3_600_000L
        val r = sendWebhook("marketing_blast", """{"episode_id":${episodeId ?: "null"},"platforms":${platforms.map { it.name }.json()},"message":"${message.esc()}","scheduled_at":$at}""")
        dao.insertBlast(MarketingBlastEntity(episodeId = episodeId, platforms = platforms.joinToString(","), message = message, scheduledAt = at,
            status = when (r) { is DispatchResult.Sent -> "SENT"; is DispatchResult.Failed -> "FAILED"; else -> "STAGED" }))
        _message.value = if (r is DispatchResult.Sent) "Blast sent to Make for posting." else "Blast staged."
    }

    fun scheduleGameplan(episode: EpisodeEntity, platforms: List<Platform>) = viewModelScope.launch {
        GameplanSchedule.WAVES.forEach { (label, day) ->
            scheduleBlast(episode.id, platforms, "$label: ${episode.title}", day * 24).join()
        }
        _message.value = "XV Gameplan: 4 posting waves scheduled."
    }

    fun createMerch(catchphrase: String, episodeId: Long?, retail: Cents, wholesale: Cents) = viewModelScope.launch {
        if (retail.value <= wholesale.value) { _message.value = "Retail price must be above cost."; return@launch }
        val slug = catchphrase.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        dao.insertMerch(MerchDesignEntity(catchphrase = catchphrase, episodeId = episodeId, retailCents = retail.value, wholesaleCents = wholesale.value,
            shopifyUrl = "https://store.xv-cinematiq.com/products/$slug?${VendorClearinghouse.AFFILIATE_TAG}",
            tiktokShopUrl = "https://shop.tiktok.com/view/product/$slug", status = "Idea", createdAt = nowMs()))
        sendWebhook("merch_design", """{"catchphrase":"${catchphrase.esc()}","retail_usd":"${retail.usd()}","fulfillment":"Printify POD","inventory_held":0}""")
        _message.value = "Merch design saved (zero inventory)."
    }

    // ---- Treasury: providers, vendor fees, owner intro ----
    fun setProviders(aName: String, aCost: Cents, bName: String, bCost: Cents) = viewModelScope.launch {
        if (settings.value.contractLockedEpochMonth >= 0) { _message.value = "Contract is locked until Month 36."; return@launch }
        prefs.update { it.copy(providerAName = aName, providerACents = aCost.value, providerBName = bName, providerBCents = bCost.value) }
    }

    fun lockContract() = viewModelScope.launch {
        val s = settings.value
        if (s.providerACents <= 0 || s.providerBCents <= 0) { _message.value = "Enter both providers' wholesale costs first."; return@launch }
        prefs.update { it.copy(contractLockedEpochMonth = currentEpochMonth()) }
        _message.value = "36-month contract locked."
    }

    fun recordVendorFee(gross: Cents) = viewModelScope.launch {
        val r = VendorClearinghouse.calculate(gross)
        dao.insertLedger(LedgerEntryEntity(kind = "VENDOR_FEE", description = "25% vendor clearinghouse", grossCents = gross.value,
            creatorCents = 0, ownerCents = r.xvFee.value, appCents = 0, createdAt = nowMs()))
    }

    fun recordLiteSettlement(gross: Cents, note: String) = viewModelScope.launch {
        val s = Royalties.settle(LicenseTier.LITE_FREE, gross)
        dao.insertLedger(LedgerEntryEntity(kind = "LITE_SETTLEMENT", description = note.ifBlank { "Lite revenue" }, grossCents = gross.value,
            creatorCents = s.creator.value, ownerCents = s.owner.value, appCents = s.application.value, createdAt = nowMs()))
    }

    fun saveOwnerIntro(avatarId: String, voiceId: String, videoUrl: String) = viewModelScope.launch {
        prefs.update { it.copy(ownerAvatarId = avatarId.trim(), ownerVoiceId = voiceId.trim(), ownerVideoUrl = videoUrl.trim()) }
        _message.value = "Owner intro saved."
    }

    fun bindKey(name: String, raw: String) = viewModelScope.launch {
        val b = runCatching { KeyVault.bind(name, raw) }.getOrElse { _message.value = it.message; return@launch }
        prefs.update { s ->
            val map = s.maskedKeys.split(";").filter { it.contains("=") }.associate { it.substringBefore("=") to it.substringAfter("=") }.toMutableMap()
            map[b.name] = "${b.masked}|${b.fingerprint}"
            s.copy(maskedKeys = map.entries.joinToString(";") { "${it.key}=${it.value}" })
        }
        _message.value = "${b.name} bound (only a fingerprint is kept)."
    }

    // ---- Cloud renders (XV Cinematiq API -> Make -> ElevenLabs + HeyGen) ----
    private val _renders = MutableStateFlow<List<RenderJob>>(emptyList())
    val renders: StateFlow<List<RenderJob>> = _renders
    private val _renderBusy = MutableStateFlow(false)
    val renderBusy: StateFlow<Boolean> = _renderBusy
    private var pollingRenders = false

    /** Gets this install's device token from the API once, then reuses it. */
    private suspend fun deviceToken(): String? {
        settings.value.apiToken.takeIf { it.isNotBlank() }?.let { return it }
        val stored = prefs.settings.first().apiToken
        if (stored.isNotBlank()) return stored
        return when (val r = withContext(Dispatchers.IO) { api.register() }) {
            is ApiResult.Ok -> { prefs.update { it.copy(apiDeviceId = r.value.deviceId, apiToken = r.value.token) }; r.value.token }
            is ApiResult.Err -> { _message.value = r.message; null }
        }
    }

    fun submitRender(title: String, script: String, voiceId: String?, avatarId: String?, useOwnerLikeness: Boolean) = viewModelScope.launch {
        if (_renderBusy.value) return@launch
        val isOwner = _ownerUnlocked.value
        if (!isOwner && !settings.value.isPublicReleaseEnabled && !ReleaseState.isLaunched()) {
            _message.value = "Renders open on launch day (${ReleaseState.LAUNCH_DATE})."
            return@launch
        }
        if (title.isBlank() || script.trim().length < 10) { _message.value = "Add a title and a script (10+ characters)."; return@launch }
        _renderBusy.value = true
        try {
            val token = deviceToken() ?: return@launch
            val ownerKey = if (isOwner) settings.value.ownerApiKey.takeIf { it.isNotBlank() } else null
            if (isOwner && ownerKey == null) { _message.value = "Add your Owner API key in the Motherboard first."; return@launch }
            val voice = if (isOwner && useOwnerLikeness) null else voiceId
            val avatar = if (isOwner && useOwnerLikeness) null else avatarId
            when (val r = withContext(Dispatchers.IO) { api.createRender(token, title.trim(), script.trim(), voice, avatar, ownerKey) }) {
                is ApiResult.Ok -> {
                    _renders.value = listOf(r.value) + _renders.value.filterNot { it.jobId == r.value.jobId }
                    _message.value = "Render queued: ${r.value.title}."
                    startRenderPolling()
                }
                is ApiResult.Err -> {
                    if (r.code == 401) prefs.update { it.copy(apiToken = "", apiDeviceId = "") }
                    _message.value = r.message
                }
            }
        } finally { _renderBusy.value = false }
    }

    fun refreshRenders() = viewModelScope.launch {
        val token = settings.value.apiToken.ifBlank { prefs.settings.first().apiToken }
        if (token.isBlank()) return@launch
        when (val r = withContext(Dispatchers.IO) { api.listRenders(token) }) {
            is ApiResult.Ok -> { _renders.value = r.value; if (r.value.any { !it.isFinal }) startRenderPolling(); syncTier() }
            is ApiResult.Err -> _message.value = r.message
        }
    }

    private fun startRenderPolling() {
        if (pollingRenders) return
        pollingRenders = true
        viewModelScope.launch {
            try {
                while (_renders.value.any { !it.isFinal }) {
                    delay(60_000)
                    val token = settings.value.apiToken
                    if (token.isBlank()) break
                    val updated = _renders.value.map { job ->
                        if (job.isFinal) job
                        else (withContext(Dispatchers.IO) { api.getRender(token, job.jobId) } as? ApiResult.Ok)?.value ?: job
                    }
                    updated.filter { u -> u.status == "ready" && _renders.value.any { it.jobId == u.jobId && !it.isFinal } }
                        .forEach { _message.value = "Your video is ready: ${it.title}" }
                    _renders.value = updated
                }
            } finally { pollingRenders = false }
        }
    }

    // ---- Sponsored ads (Lite only, always labeled) ----
    private val _sponsoredAd = MutableStateFlow<SponsoredAd?>(null)
    val sponsoredAd: StateFlow<SponsoredAd?> = _sponsoredAd

    /** Fetches the next sponsored ad for Lite users; paid tiers never see ads. */
    fun loadSponsoredAd() = viewModelScope.launch {
        if (settings.value.tier.isPaid) { _sponsoredAd.value = null; return@launch }
        val token = settings.value.apiToken.ifBlank { prefs.settings.first().apiToken }
        if (token.isBlank()) { deviceToken(); return@launch }
        (withContext(Dispatchers.IO) { api.nextAd(token) } as? ApiResult.Ok)?.let { _sponsoredAd.value = it.value }
    }

    fun clickSponsoredAd(ad: SponsoredAd, open: (String) -> Unit) = viewModelScope.launch {
        val token = settings.value.apiToken
        val url = (withContext(Dispatchers.IO) { api.clickAd(token, ad.adId) } as? ApiResult.Ok)?.value ?: ad.url
        if (url.startsWith("https://")) open(url)
    }

    private val _adQueue = MutableStateFlow<List<AdReview>>(emptyList())
    val adQueue: StateFlow<List<AdReview>> = _adQueue

    fun refreshAdQueue() = viewModelScope.launch {
        val key = settings.value.ownerApiKey
        if (!_ownerUnlocked.value || key.isBlank()) return@launch
        when (val r = withContext(Dispatchers.IO) { api.adsForReview(key) }) {
            is ApiResult.Ok -> _adQueue.value = r.value
            is ApiResult.Err -> _message.value = r.message
        }
    }

    fun reviewAd(ad: AdReview, approve: Boolean) = viewModelScope.launch {
        val key = settings.value.ownerApiKey
        if (!_ownerUnlocked.value || key.isBlank()) return@launch
        when (val r = withContext(Dispatchers.IO) { api.reviewAd(key, ad.adId, approve, if (approve) "" else "Not approved. You'll be refunded.") }) {
            is ApiResult.Ok -> { _message.value = if (approve) "Ad is live: ${ad.headline}" else "Ad rejected. Refund it in Stripe."; refreshAdQueue() }
            is ApiResult.Err -> _message.value = r.message
        }
    }

    fun saveOwnerApiKey(key: String) = viewModelScope.launch {
        if (!_ownerUnlocked.value) return@launch
        val k = key.trim()
        if (k.isNotEmpty() && !Regex("^[a-f0-9]{48}$").matches(k)) { _message.value = "That doesn't look like the Owner API key."; return@launch }
        prefs.update { it.copy(ownerApiKey = k) }
        _message.value = if (k.isEmpty()) "Owner API key removed." else "Owner API key saved on this phone."
    }

    // ---- Mi$ta1500 (real audio: the server playlist streamed with MediaPlayer) ----
    private val _playlist = MutableStateFlow<List<MusicTrack>>(emptyList())
    val playlist: StateFlow<List<MusicTrack>> = _playlist
    private val _audioPhase = MutableStateFlow(AudioPhase.LOADING)
    val audioPhase: StateFlow<AudioPhase> = _audioPhase
    private var foreground = false
    private val _spotifyUrl = MutableStateFlow<String?>(null)
    /** "Listen on Spotify": real Spotify streams only count when people play there. */
    val spotifyUrl: StateFlow<String?> = _spotifyUrl
    private var reportedTrackUrl: String? = null
    private val _youtube = MutableStateFlow<List<String>>(emptyList())
    /** "Watch on YouTube": the music videos the owner picked in the console. */
    val youtube: StateFlow<List<String>> = _youtube

    /** Counts a song once when it starts (not again when it resumes after the app comes back). */
    private fun reportPlayOnce() {
        val t = currentTrack() ?: return
        if (t.url == reportedTrackUrl) return
        reportedTrackUrl = t.url
        val muted = !mista().wantsSound
        viewModelScope.launch {
            val token = deviceToken() ?: return@launch
            withContext(Dispatchers.IO) { api.reportPlay(token, t.id, muted) }
        }
    }
    private var playlistLoadedAt = 0L
    private var failedInARow = 0
    private val audio by lazy {
        MistaAudio(
            getApplication(),
            onPhase = { _audioPhase.value = it; if (it == AudioPhase.PLAYING) reportPlayOnce() },
            onTrackEnded = { failedInARow = 0; advanceTrack() },
            onTrackFailed = {
                failedInARow++
                if (failedInARow >= _playlist.value.size.coerceAtLeast(1)) _audioPhase.value = AudioPhase.ERROR else advanceTrack()
            },
        )
    }

    private fun mista() = settings.value.let { Mista1500Player(it.tier, it.mistaMuted, it.mistaTrack) }

    /** The song the pill shows (null when the playlist is empty). */
    fun currentTrack(): MusicTrack? = _playlist.value.let { list -> list.getOrNull(mista().indexIn(list.size)) }

    /** MainActivity calls this from onStart/onStop: music plays only while the app is on screen. */
    fun setForeground(on: Boolean) {
        foreground = on
        if (on && System.currentTimeMillis() - playlistLoadedAt > 10 * 60_000) loadPlaylist() else applyAudio()
    }

    fun loadPlaylist() = viewModelScope.launch {
        if (_playlist.value.isEmpty()) _audioPhase.value = AudioPhase.LOADING
        when (val r = withContext(Dispatchers.IO) { api.music() }) {
            is ApiResult.Ok -> {
                playlistLoadedAt = System.currentTimeMillis()
                failedInARow = 0
                _playlist.value = r.value.tracks
                _spotifyUrl.value = r.value.spotifyUrl
                _youtube.value = r.value.youtube
                if (r.value.tracks.isEmpty()) audio.pause(AudioPhase.NO_TRACKS)
            }
            is ApiResult.Err -> if (_playlist.value.isEmpty()) _audioPhase.value = AudioPhase.ERROR
        }
        applyAudio()
    }

    /** Starts or pauses the speaker to match the rules (foreground, mute, tier, playlist). */
    private fun applyAudio() {
        val list = _playlist.value
        val p = mista()
        when {
            list.isEmpty() -> if (_audioPhase.value != AudioPhase.LOADING && _audioPhase.value != AudioPhase.ERROR) _audioPhase.value = AudioPhase.NO_TRACKS
            !foreground -> audio.pause(AudioPhase.PAUSED_BACKGROUND)
            else -> { audio.setMuted(!p.wantsSound); audio.play(list[p.indexIn(list.size)]) }
        }
    }

    private fun advanceTrack() = viewModelScope.launch {
        val size = _playlist.value.size
        // XV Player plays on random: each song is followed by a different random one.
        prefs.update { it.copy(mistaTrack = Mista1500Player(it.tier, it.mistaMuted, it.mistaTrack).shuffle(size).currentTrackIndex) }
    }

    init {
        // Re-check the speaker whenever the tier, mute switch or current song changes.
        viewModelScope.launch {
            settings.map { Triple(it.tier, it.mistaMuted, it.mistaTrack) }.distinctUntilChanged().drop(1).collect { applyAudio() }
        }
    }

    override fun onCleared() {
        audio.release()
        super.onCleared()
    }

    fun toggleMistaMute() = viewModelScope.launch {
        val s = settings.value
        if (!s.tier.isPaid) { _message.value = "Mi\$ta1500 stays on in Lite. Upgrade to mute."; return@launch }
        prefs.update { it.copy(mistaMuted = Mista1500Player(it.tier, it.mistaMuted, it.mistaTrack).toggleMute().isUserMuted) }
    }

    fun nextMistaTrack() = viewModelScope.launch {
        val size = _playlist.value.size
        if (size == 0) { loadPlaylist(); return@launch }
        failedInARow = 0
        prefs.update { it.copy(mistaTrack = Mista1500Player(it.tier, it.mistaMuted, it.mistaTrack).shuffle(size).currentTrackIndex) }
    }

    // ---- Customer presenters (stock avatars picked by the owner on the server) ----
    private val _stockAvatars = MutableStateFlow<List<RenderCatalog.Choice>>(emptyList())
    val stockAvatars: StateFlow<List<RenderCatalog.Choice>> = _stockAvatars
    fun loadStockAvatars() = viewModelScope.launch {
        (withContext(Dispatchers.IO) { api.avatars() } as? ApiResult.Ok)?.let { _stockAvatars.value = it.value }
    }

    fun portalUrl(tier: LicenseTier = settings.value.tier): String = PortalAnnex.checkoutUrl(settings.value.portalBaseUrl, tier,
        settings.value.apiDeviceId.ifBlank { "guest" }, UUID.randomUUID().toString().take(12))

    /** Makes sure this phone has a device ID (so Stripe can upgrade the right install), then opens checkout. */
    fun openCheckout(tier: LicenseTier, open: (String) -> Unit) = viewModelScope.launch {
        deviceToken()
        val s = prefs.settings.first()
        open(PortalAnnex.checkoutUrl(s.portalBaseUrl, tier, s.apiDeviceId.ifBlank { "guest" }, UUID.randomUUID().toString().take(12)))
    }

    /** Pulls a paid tier from the server after a Stripe purchase. */
    fun syncTier() = viewModelScope.launch {
        val token = settings.value.apiToken.ifBlank { prefs.settings.first().apiToken }
        if (token.isBlank()) return@launch
        val r = withContext(Dispatchers.IO) { api.me(token) } as? ApiResult.Ok ?: return@launch
        val tier = runCatching { LicenseTier.valueOf(r.value) }.getOrNull() ?: return@launch
        if (tier.isPaid && tier != settings.value.tier) {
            prefs.update { it.copy(tier = tier) }
            _message.value = "License active: ${tier.displayName}."
        }
    }


    // ---- Lil XV (Claude, through the XV Cinematiq API) ----
    private val lilApi = LilXvApi()
    val lilThreads = dao.threads().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val lilPins = dao.pins().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val _lilThreadId = MutableStateFlow<Long?>(null)
    val lilThreadId: StateFlow<Long?> = _lilThreadId
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val lilMessages: StateFlow<List<LilXvMessageEntity>> = _lilThreadId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.messages(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val _lilStreaming = MutableStateFlow<String?>(null)
    /** The reply as it streams in (null when Lil XV isn't typing). */
    val lilStreaming: StateFlow<String?> = _lilStreaming
    private val _lilMode = MutableStateFlow(LilMode.CONCIERGE)
    val lilMode: StateFlow<LilMode> = _lilMode
    private val _lilDepth = MutableStateFlow(LilDepth.BALANCED)
    val lilDepth: StateFlow<LilDepth> = _lilDepth
    private val _lilOwnerModel = MutableStateFlow<String?>(null)
    val lilOwnerModel: StateFlow<String?> = _lilOwnerModel
    private val _lilRemaining = MutableStateFlow<Int?>(null)
    val lilRemaining: StateFlow<Int?> = _lilRemaining
    private val _lilTool = MutableStateFlow<Pair<String, String>?>(null)
    /** Last studio tool result: (tool label, readable text). */
    val lilToolResult: StateFlow<Pair<String, String>?> = _lilTool
    private val _lilToolBusy = MutableStateFlow(false)
    val lilToolBusy: StateFlow<Boolean> = _lilToolBusy
    private var lastMemoryFingerprint = ""

    fun setLilMode(m: LilMode) { _lilMode.value = m }
    fun setLilDepth(d: LilDepth) { _lilDepth.value = d }
    fun setLilOwnerModel(m: String?) { _lilOwnerModel.value = m }
    fun openLilThread(id: Long?) { _lilThreadId.value = id }
    fun newLilThread() { _lilThreadId.value = null }

    private fun lilOwnerKey(): String? = if (_ownerUnlocked.value) settings.value.ownerApiKey.takeIf { it.isNotBlank() } else null

    fun deleteLilThread(id: Long) = viewModelScope.launch {
        dao.deleteMessages(id); dao.deleteThread(id)
        if (_lilThreadId.value == id) _lilThreadId.value = null
    }

    fun sendToLil(text: String) = viewModelScope.launch {
        val clean = text.trim()
        if (clean.isEmpty() || _lilStreaming.value != null) return@launch
        val token = deviceToken() ?: return@launch
        val now = nowMs()
        val threadId = _lilThreadId.value ?: dao.insertThread(
            LilXvThreadEntity(title = LilXv.titleFrom(clean), mode = _lilMode.value.name, updatedAt = now),
        ).also { _lilThreadId.value = it }
        dao.insertMessage(LilXvMessageEntity(threadId = threadId, role = "user", text = clean, createdAt = now))
        val thread = dao.thread(threadId) ?: return@launch
        val turns = dao.messagesNow(threadId).map { LilTurn(it.id, it.role, it.text) }
        val pins = dao.pinsNow().map { it.text }
        val body = LilXv.chatBody(LilXv.window(turns, thread.summarizedUpTo), _lilMode.value, _lilDepth.value, pins, thread.summary,
            if (_ownerUnlocked.value) _lilOwnerModel.value else null)
        _lilStreaming.value = ""
        val reply = StringBuilder()
        var model: String? = null
        var error: String? = null
        withContext(Dispatchers.IO) {
            lilApi.chat(token, lilOwnerKey(), body) { ev ->
                when (ev) {
                    is LilEvent.Text -> { reply.append(ev.text); _lilStreaming.value = reply.toString() }
                    is LilEvent.Done -> { model = ev.model; _lilRemaining.value = ev.remainingToday }
                    is LilEvent.Error -> error = ev.message
                }
            }
        }
        _lilStreaming.value = null
        if (reply.isNotBlank()) {
            dao.insertMessage(LilXvMessageEntity(threadId = threadId, role = "assistant", text = reply.toString(), model = model, createdAt = nowMs()))
        }
        error?.let { _message.value = it }
        dao.updateThread(thread.copy(updatedAt = nowMs()))
        foldOldTurns(token, threadId)
    }

    /** Long threads stay cheap: older turns are folded into a short summary once a thread passes the threshold. */
    private suspend fun foldOldTurns(token: String, threadId: Long) {
        val thread = dao.thread(threadId) ?: return
        val turns = dao.messagesNow(threadId).map { LilTurn(it.id, it.role, it.text) }
        val fold = LilXv.turnsToSummarize(turns, thread.summarizedUpTo)
        if (fold.isEmpty()) return
        val r = withContext(Dispatchers.IO) { lilApi.summarize(token, lilOwnerKey(), thread.summary, fold.map { it.role to it.text }) }
        if (r is ApiResult.Ok) dao.updateThread(thread.copy(summary = r.value, summarizedUpTo = fold.last().id, updatedAt = nowMs()))
    }

    fun reportLilReply(message: LilXvMessageEntity, reason: String, note: String) = viewModelScope.launch {
        val token = deviceToken() ?: return@launch
        when (val r = withContext(Dispatchers.IO) { lilApi.report(token, reason, message.text, note) }) {
            is ApiResult.Ok -> { dao.updateMessage(message.copy(reported = true)); _message.value = r.value }
            is ApiResult.Err -> _message.value = r.message
        }
    }

    fun pinToLil(text: String) = viewModelScope.launch {
        val pin = LilXv.cleanPin(text) ?: return@launch
        if (dao.pinsNow().size >= 30) { _message.value = "Lil XV remembers up to 30 things. Remove one first."; return@launch }
        dao.insertPin(LilXvPinEntity(text = pin, createdAt = nowMs()))
        _message.value = "Lil XV will remember that."
        syncLilMemory()
    }

    fun unpinFromLil(id: Long) = viewModelScope.launch { dao.deletePin(id); syncLilMemory() }

    /** Saves memory to the server only when it actually changed. */
    private suspend fun syncLilMemory() {
        val pins = dao.pinsNow().map { it.text }
        val fp = LilXv.memoryFingerprint(pins, "")
        if (fp == lastMemoryFingerprint) return
        val token = deviceToken() ?: return
        if (withContext(Dispatchers.IO) { lilApi.saveMemory(token, pins, "") } is ApiResult.Ok) lastMemoryFingerprint = fp
    }

    fun runLilTool(tool: LilTool, main: String, extra: Map<String, String> = emptyMap()) = viewModelScope.launch {
        if (_lilToolBusy.value) return@launch
        if (main.trim().length < 5) { _message.value = "Tell Lil XV a bit more first."; return@launch }
        val token = deviceToken() ?: return@launch
        _lilToolBusy.value = true
        val input = org.json.JSONObject().put(tool.mainField, main.trim())
        extra.forEach { (k, v) -> if (v.isNotBlank()) input.put(k, v.trim()) }
        if (tool == LilTool.CAPTIONS) input.put("ai_made", true)
        val r = withContext(Dispatchers.IO) { lilApi.tool(token, lilOwnerKey(), tool.endpoint, input) }
        _lilToolBusy.value = false
        when (r) {
            is ApiResult.Ok -> _lilTool.value = tool.label to LilToolFormat.readable(r.value)
            is ApiResult.Err -> _message.value = r.message
        }
    }


    // ---- Owner launch panel ----
    private val _launchStats = MutableStateFlow<LaunchStats?>(null)
    val launchStats: StateFlow<LaunchStats?> = _launchStats
    private val _claudeStatus = MutableStateFlow<String?>(null)
    val claudeStatus: StateFlow<String?> = _claudeStatus
    private val _aiReports = MutableStateFlow<List<String>>(emptyList())
    val aiReports: StateFlow<List<String>> = _aiReports
    private val _tabRequest = MutableStateFlow<String?>(null)
    /** A screen asks the root to switch tabs (Tab name). */
    val tabRequest: StateFlow<String?> = _tabRequest
    fun consumeTabRequest() { _tabRequest.value = null }
    private val _lilPrefill = MutableStateFlow<String?>(null)
    val lilPrefill: StateFlow<String?> = _lilPrefill
    fun consumeLilPrefill() { _lilPrefill.value = null }

    fun refreshLaunch() = viewModelScope.launch {
        if (!_ownerUnlocked.value) return@launch
        val key = settings.value.ownerApiKey.takeIf { it.isNotBlank() } ?: run { _message.value = "Add your Owner API key in the Motherboard (Treasury tab) first."; return@launch }
        when (val r = withContext(Dispatchers.IO) { lilApi.launchStats(key) }) {
            is ApiResult.Ok -> _launchStats.value = r.value
            is ApiResult.Err -> _message.value = r.message
        }
        (withContext(Dispatchers.IO) { lilApi.reports(key) } as? ApiResult.Ok)?.let { _aiReports.value = it.value }
    }

    fun checkClaude() = viewModelScope.launch {
        val key = settings.value.ownerApiKey.takeIf { it.isNotBlank() } ?: return@launch
        _claudeStatus.value = "Checking…"
        _claudeStatus.value = when (val r = withContext(Dispatchers.IO) { lilApi.checkClaude(key) }) {
            is ApiResult.Ok -> r.value
            is ApiResult.Err -> r.message
        }
    }

    fun toggleLaunchItem(id: String) = viewModelScope.launch { prefs.update { it.copy(launchChecklist = LaunchPlan.toggle(it.launchChecklist, id)) } }
    fun saveLaunchLinks(playUrl: String, waitlistUrl: String) = viewModelScope.launch {
        val play = playUrl.trim(); val wait = waitlistUrl.trim()
        if ((play.isNotEmpty() && !play.startsWith("https://")) || (wait.isNotEmpty() && !wait.startsWith("https://"))) { _message.value = "Links must start with https://"; return@launch }
        prefs.update { it.copy(playStoreUrl = play, waitlistUrl = wait.ifEmpty { LaunchPlan.DEFAULT_WAITLIST_URL }) }
        _message.value = "Launch links saved."
    }

    /** Opens Lil XV in Creative mode with a prompt ready to send. */
    fun askLilXv(prompt: String) {
        _lilMode.value = LilMode.CREATIVE
        _lilPrefill.value = prompt
        _tabRequest.value = "LIL_XV"
    }

    companion object {
        fun nowMs() = System.currentTimeMillis()
        fun nowSec() = System.currentTimeMillis() / 1000
        fun currentEpochMonth(): Int = LocalDate.now(ZoneOffset.UTC).let { it.year * 12 + it.monthValue }
    }
}

internal fun String.esc() = replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
internal fun List<String>.json() = joinToString(",", "[", "]") { "\"${it.esc()}\"" }
