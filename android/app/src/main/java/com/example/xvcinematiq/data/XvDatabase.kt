package com.example.xvcinematiq.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface XvDao {
    // Customers + analytics
    @Insert suspend fun insertCustomer(c: CustomerProfileEntity): Long
    @Query("SELECT * FROM customer_profiles ORDER BY id DESC LIMIT 1") fun latestCustomer(): Flow<CustomerProfileEntity?>
    @Query("SELECT COUNT(*) FROM customer_profiles") fun customerCount(): Flow<Int>
    @Insert suspend fun insertAnalytics(e: AnalyticsLogEntity): Long
    @Query("SELECT * FROM analytics_bucket_logs ORDER BY id DESC LIMIT 100") fun analytics(): Flow<List<AnalyticsLogEntity>>

    // Episodes + characters
    @Insert suspend fun insertEpisode(e: EpisodeEntity): Long
    @Update suspend fun updateEpisode(e: EpisodeEntity)
    @Query("SELECT * FROM episodes ORDER BY id DESC") fun episodes(): Flow<List<EpisodeEntity>>
    @Insert suspend fun insertCharacter(c: CharacterVaultEntity): Long
    @Query("SELECT * FROM character_vault ORDER BY id DESC") fun characters(): Flow<List<CharacterVaultEntity>>
    @Query("SELECT COUNT(*) FROM character_vault") suspend fun characterCount(): Int

    // Promo campaign
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seedStats(s: List<PromoCampaignStatEntity>)
    @Update suspend fun updateStat(s: PromoCampaignStatEntity)
    @Query("SELECT * FROM promo_campaign_stats ORDER BY reelId") fun stats(): Flow<List<PromoCampaignStatEntity>>
    @Query("SELECT * FROM promo_campaign_stats WHERE reelId = :id") suspend fun stat(id: Int): PromoCampaignStatEntity?

    // Marketing + merch + collabs
    @Insert suspend fun insertBlast(b: MarketingBlastEntity): Long
    @Query("SELECT * FROM marketing_blasts ORDER BY id DESC") fun blasts(): Flow<List<MarketingBlastEntity>>
    @Insert suspend fun insertMerch(m: MerchDesignEntity): Long
    @Query("SELECT * FROM merch_designs ORDER BY id DESC") fun merch(): Flow<List<MerchDesignEntity>>
    @Insert suspend fun insertCollab(c: CollabDealEntity): Long
    @Query("SELECT * FROM gameplan_collabs ORDER BY id DESC") fun collabs(): Flow<List<CollabDealEntity>>

    // Treasury
    @Insert suspend fun insertLedger(l: LedgerEntryEntity): Long
    @Query("SELECT * FROM treasury_ledger ORDER BY id DESC LIMIT 200") fun ledger(): Flow<List<LedgerEntryEntity>>

    // Webhooks
    @Insert suspend fun insertWebhook(w: StagedWebhookEntity): Long
    @Update suspend fun updateWebhook(w: StagedWebhookEntity)
    @Query("SELECT * FROM staged_webhooks ORDER BY id DESC LIMIT 100") fun webhooks(): Flow<List<StagedWebhookEntity>>
    @Query("SELECT * FROM staged_webhooks WHERE status = 'STAGED_PRIVATE' ORDER BY id") suspend fun stagedWebhooks(): List<StagedWebhookEntity>

    // Lil XV
    @Insert suspend fun insertThread(t: LilXvThreadEntity): Long
    @Update suspend fun updateThread(t: LilXvThreadEntity)
    @Query("SELECT * FROM lilxv_threads ORDER BY updatedAt DESC") fun threads(): Flow<List<LilXvThreadEntity>>
    @Query("SELECT * FROM lilxv_threads WHERE id = :id") suspend fun thread(id: Long): LilXvThreadEntity?
    @Query("DELETE FROM lilxv_threads WHERE id = :id") suspend fun deleteThread(id: Long)
    @Insert suspend fun insertMessage(m: LilXvMessageEntity): Long
    @Update suspend fun updateMessage(m: LilXvMessageEntity)
    @Query("SELECT * FROM lilxv_messages WHERE threadId = :threadId ORDER BY id") fun messages(threadId: Long): Flow<List<LilXvMessageEntity>>
    @Query("SELECT * FROM lilxv_messages WHERE threadId = :threadId ORDER BY id") suspend fun messagesNow(threadId: Long): List<LilXvMessageEntity>
    @Query("DELETE FROM lilxv_messages WHERE threadId = :threadId") suspend fun deleteMessages(threadId: Long)
    @Insert suspend fun insertPin(p: LilXvPinEntity): Long
    @Query("DELETE FROM lilxv_pins WHERE id = :id") suspend fun deletePin(id: Long)
    @Query("SELECT * FROM lilxv_pins ORDER BY id") fun pins(): Flow<List<LilXvPinEntity>>
    @Query("SELECT * FROM lilxv_pins ORDER BY id") suspend fun pinsNow(): List<LilXvPinEntity>
}

@Database(
    entities = [
        CustomerProfileEntity::class, AnalyticsLogEntity::class, EpisodeEntity::class, CharacterVaultEntity::class,
        PromoCampaignStatEntity::class, MarketingBlastEntity::class, MerchDesignEntity::class,
        LedgerEntryEntity::class, CollabDealEntity::class, StagedWebhookEntity::class,
        LilXvThreadEntity::class, LilXvMessageEntity::class, LilXvPinEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class XvDatabase : RoomDatabase() {
    abstract fun dao(): XvDao

    companion object {
        @Volatile private var instance: XvDatabase? = null

        /** v1 -> v2 adds Lil XV's threads, messages and memory pins without touching existing data. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `lilxv_threads` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `mode` TEXT NOT NULL, `summary` TEXT NOT NULL, `summarizedUpTo` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `lilxv_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `threadId` INTEGER NOT NULL, `role` TEXT NOT NULL, `text` TEXT NOT NULL, `model` TEXT, `reported` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lilxv_messages_threadId` ON `lilxv_messages` (`threadId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `lilxv_pins` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            }
        }

        fun get(context: Context): XvDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, XvDatabase::class.java, "xv_cinematiq.db")
                .addMigrations(MIGRATION_1_2)
                // Until real migrations exist, a schema change rebuilds the local cache instead of crashing.
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
