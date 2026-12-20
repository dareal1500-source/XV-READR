package com.example.xvcinematiq.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.xvcinematiq.domain.LicenseTier
import com.example.xvcinematiq.domain.OwnerIntro
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "xv_cinematiq_prefs")

data class Settings(
    val tier: LicenseTier = LicenseTier.LITE_FREE,
    val isPublicReleaseEnabled: Boolean = false,
    val webhookUrl: String = "",
    val portalBaseUrl: String = com.example.xvcinematiq.net.CinematiqApi.ANNEX_URL,
    val ownerAvatarId: String = OwnerIntro.DEFAULT_AVATAR_ID,
    val ownerVoiceId: String = OwnerIntro.DEFAULT_VOICE_ID,
    val ownerVideoUrl: String = "",
    val providerAName: String = "HeyGen",
    val providerACents: Long = 0,
    val providerBName: String = "ElevenLabs",
    val providerBCents: Long = 0,
    val contractLockedEpochMonth: Int = -1,
    val mistaMuted: Boolean = false,
    val mistaTrack: Int = 0,
    val campaignStartEpoch: Long = 0,
    val maskedKeys: String = "",
    val ownerPinHash: String = "",
    val ownerPinSalt: String = "",
    val apiDeviceId: String = "",
    val apiToken: String = "",
    val ownerApiKey: String = "",
    val launchChecklist: String = "",
    val playStoreUrl: String = "",
    val waitlistUrl: String = com.example.xvcinematiq.domain.LaunchPlan.DEFAULT_WAITLIST_URL,
)

class Prefs(private val context: Context) {
    private object K {
        val tier = stringPreferencesKey("tier")
        val public = booleanPreferencesKey("isPublicReleaseEnabled")
        val webhook = stringPreferencesKey("webhookUrl")
        val portal = stringPreferencesKey("portalBaseUrl")
        val avatar = stringPreferencesKey("ownerAvatarId")
        val voice = stringPreferencesKey("ownerVoiceId")
        val video = stringPreferencesKey("ownerVideoUrl")
        val pAName = stringPreferencesKey("providerAName")
        val pACents = longPreferencesKey("providerACents")
        val pBName = stringPreferencesKey("providerBName")
        val pBCents = longPreferencesKey("providerBCents")
        val locked = intPreferencesKey("contractLockedEpochMonth")
        val muted = booleanPreferencesKey("mistaMuted")
        val track = intPreferencesKey("mistaTrack")
        val campaignStart = longPreferencesKey("campaignStartEpoch")
        val masked = stringPreferencesKey("maskedKeys")
        val pinHash = stringPreferencesKey("ownerPinHash")
        val pinSalt = stringPreferencesKey("ownerPinSalt")
        val apiDevice = stringPreferencesKey("apiDeviceId")
        val apiToken = stringPreferencesKey("apiToken")
        val ownerApiKey = stringPreferencesKey("ownerApiKey")
        val launchChecklist = stringPreferencesKey("launchChecklist")
        val playStoreUrl = stringPreferencesKey("playStoreUrl")
        val waitlistUrl = stringPreferencesKey("waitlistUrl")
    }

    val settings: Flow<Settings> = context.dataStore.data.map(::read)

    private fun read(p: Preferences): Settings =
        Settings(
            tier = p[K.tier]?.let { runCatching { LicenseTier.valueOf(it) }.getOrNull() } ?: LicenseTier.LITE_FREE,
            isPublicReleaseEnabled = p[K.public] ?: false,
            webhookUrl = p[K.webhook] ?: "",
            portalBaseUrl = p[K.portal]?.takeUnless { it.contains("store.xv-cinematiq.com") } ?: Settings().portalBaseUrl,
            ownerAvatarId = p[K.avatar] ?: OwnerIntro.DEFAULT_AVATAR_ID,
            ownerVoiceId = p[K.voice] ?: OwnerIntro.DEFAULT_VOICE_ID,
            ownerVideoUrl = p[K.video] ?: "",
            providerAName = p[K.pAName] ?: "HeyGen",
            providerACents = p[K.pACents] ?: 0,
            providerBName = p[K.pBName] ?: "ElevenLabs",
            providerBCents = p[K.pBCents] ?: 0,
            contractLockedEpochMonth = p[K.locked] ?: -1,
            mistaMuted = p[K.muted] ?: false,
            mistaTrack = p[K.track] ?: 0,
            campaignStartEpoch = p[K.campaignStart] ?: 0,
            maskedKeys = p[K.masked] ?: "",
            ownerPinHash = p[K.pinHash] ?: "",
            ownerPinSalt = p[K.pinSalt] ?: "",
            apiDeviceId = p[K.apiDevice] ?: "",
            apiToken = p[K.apiToken] ?: "",
            ownerApiKey = p[K.ownerApiKey] ?: "",
            launchChecklist = p[K.launchChecklist] ?: "",
            playStoreUrl = p[K.playStoreUrl] ?: "",
            waitlistUrl = p[K.waitlistUrl] ?: Settings().waitlistUrl,
        )

    suspend fun update(transform: (Settings) -> Settings) {
        context.dataStore.edit { p ->
            val s = transform(read(p))
            p[K.tier] = s.tier.name
            p[K.public] = s.isPublicReleaseEnabled
            p[K.webhook] = s.webhookUrl
            p[K.portal] = s.portalBaseUrl
            p[K.avatar] = s.ownerAvatarId
            p[K.voice] = s.ownerVoiceId
            p[K.video] = s.ownerVideoUrl
            p[K.pAName] = s.providerAName
            p[K.pACents] = s.providerACents
            p[K.pBName] = s.providerBName
            p[K.pBCents] = s.providerBCents
            p[K.locked] = s.contractLockedEpochMonth
            p[K.muted] = s.mistaMuted
            p[K.track] = s.mistaTrack
            p[K.campaignStart] = s.campaignStartEpoch
            p[K.masked] = s.maskedKeys
            p[K.pinHash] = s.ownerPinHash
            p[K.pinSalt] = s.ownerPinSalt
            p[K.apiDevice] = s.apiDeviceId
            p[K.apiToken] = s.apiToken
            p[K.ownerApiKey] = s.ownerApiKey
            p[K.launchChecklist] = s.launchChecklist
            p[K.playStoreUrl] = s.playStoreUrl
            p[K.waitlistUrl] = s.waitlistUrl
        }
    }

}
