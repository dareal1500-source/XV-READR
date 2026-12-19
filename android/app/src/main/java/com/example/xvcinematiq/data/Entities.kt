package com.example.xvcinematiq.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customer_profiles")
data class CustomerProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullLegalName: String,
    val streetAddress: String,
    val dateOfBirth: String,
    val email: String,
    val acceptedTermsAndPrivacy: Boolean,
    val allowDataSale: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "analytics_bucket_logs")
data class AnalyticsLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val event: String,
    val payloadJson: String,
    val vault: String,
    val createdAt: Long,
    val synced: Boolean = false,
)

@Entity(tableName = "episodes")
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val logline: String,
    val format: String,
    val landscape: String?,
    val cameraMove: String,
    val script: String,
    val dominanceScore: Int,
    val stampId: String?,
    val stampJson: String?,
    val createdAt: Long,
)

@Entity(tableName = "character_vault")
data class CharacterVaultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val archetype: String,
    val voiceSpec: String,
    val avatarSpec: String,
    val emotion: Int,
    val ownLikenessConfirmed: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "promo_campaign_stats")
data class PromoCampaignStatEntity(
    @PrimaryKey val reelId: Int,
    val views: Long = 0,
    val clicks: Long = 0,
    val conversions: Long = 0,
    val revenueCents: Long = 0,
    val wavesDispatched: Int = 0,
    val nextWaveAt: Long = 0,
)

@Entity(tableName = "marketing_blasts")
data class MarketingBlastEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: Long?,
    val platforms: String,
    val message: String,
    val scheduledAt: Long,
    val status: String, // STAGED, SENT, FAILED
)

@Entity(tableName = "merch_designs")
data class MerchDesignEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val catchphrase: String,
    val episodeId: Long?,
    val retailCents: Long,
    val wholesaleCents: Long,
    val inventoryHeld: Int = 0,
    val shopifyUrl: String,
    val tiktokShopUrl: String,
    val status: String, // Idea, Deploy, Live
    val createdAt: Long,
)

@Entity(tableName = "treasury_ledger")
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // LITE_SETTLEMENT, CLIP, SPONSORSHIP, VENDOR_FEE, LICENSE, COLLAB
    val description: String,
    val grossCents: Long,
    val creatorCents: Long,
    val ownerCents: Long,
    val appCents: Long,
    val createdAt: Long,
)

@Entity(tableName = "gameplan_collabs")
data class CollabDealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: Long?,
    val partner: String,
    val dealCents: Long,
    val creatorAcknowledged: Boolean,
    val partnerAcknowledged: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "staged_webhooks")
data class StagedWebhookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val body: String,
    val createdAt: Long,
    val status: String, // STAGED_PRIVATE, SENT, FAILED
    val responseCode: Int? = null,
)

// ---- Lil XV (v2) ----
@Entity(tableName = "lilxv_threads")
data class LilXvThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: String,
    val summary: String = "",
    val summarizedUpTo: Long = 0,
    val updatedAt: Long,
)

@Entity(tableName = "lilxv_messages", indices = [androidx.room.Index("threadId")])
data class LilXvMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val role: String,
    val text: String,
    val model: String? = null,
    val reported: Boolean = false,
    val createdAt: Long,
)

@Entity(tableName = "lilxv_pins")
data class LilXvPinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long,
)
