package com.uladzislau.breatheforest.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Serializable
data class BackupSettings(
    val name: String,
    val currency: String,
    val sticksPerTree: Int,
    val theme: String,
    val notifications: Boolean,
)

/** Everything the app knows, as one exportable snapshot. */
@Serializable
data class BackupData(
    val version: Int = Backup.VERSION,
    val exportedAt: Long,
    val settings: BackupSettings,
    val attempts: List<Attempt>,
    val prices: List<PriceChange>,
    val relapses: List<SoftRelapse>,
    val declined: List<DeclinedProposal>,
    val items: List<EquivalentItem>,
    val itemPrices: List<EquivalentPrice>,
    val sentMilestones: List<SentMilestone>,
)

@Serializable
private class BackupFile(val data: BackupData, val hmac: String)

/**
 * Export file = data + HMAC-SHA256 of the data. Import accepts only files whose checksum matches,
 * so a hand-edited file (e.g. a moved quit date) is refused.
 *
 * The key ships inside the app (the caller passes it in, from BuildConfig), so anyone can extract it:
 * this guards against accidental edits, it is not cryptographic protection.
 */
object Backup {
    const val VERSION = 1

    private val signing = Json { encodeDefaults = true }
    private val file = Json { prettyPrint = true; encodeDefaults = true }

    private fun hmac(data: BackupData, key: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        return mac.doFinal(signing.encodeToString(BackupData.serializer(), data).toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun encode(data: BackupData, key: ByteArray): String = file.encodeToString(BackupFile.serializer(), BackupFile(data, hmac(data, key)))

    /** The data, or null if the file is not ours, was changed, or does not make sense. */
    fun decode(text: String, key: ByteArray): BackupData? {
        val f = runCatching { file.decodeFromString(BackupFile.serializer(), text) }.getOrNull() ?: return null
        val ok = MessageDigest.isEqual(hmac(f.data, key).toByteArray(), f.hmac.lowercase().toByteArray())
        return f.data.takeIf { ok && it.version == VERSION && isConsistent(it) }
    }

    /** Basic integrity: prices exist, at most one running attempt, every row points to an existing parent. */
    fun isConsistent(d: BackupData): Boolean {
        val attemptIds = d.attempts.map { it.id }.toSet()
        val itemIds = d.items.map { it.id }.toSet()
        return d.prices.isNotEmpty() && d.attempts.isNotEmpty() &&
            d.attempts.count { it.endAt == null } <= 1 &&
            attemptIds.size == d.attempts.size &&
            d.relapses.all { it.attemptId in attemptIds } &&
            d.declined.all { it.attemptId in attemptIds } &&
            d.sentMilestones.all { it.attemptId in attemptIds } &&
            d.itemPrices.all { it.itemId in itemIds } &&
            d.items.all { item -> d.itemPrices.any { it.itemId == item.id } } &&
            d.settings.sticksPerTree in ForestEngine.MIN_STICKS_PER_TREE..ForestEngine.MAX_STICKS_PER_TREE
    }
}
