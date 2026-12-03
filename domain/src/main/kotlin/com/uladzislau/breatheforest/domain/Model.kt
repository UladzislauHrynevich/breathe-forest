package com.uladzislau.breatheforest.domain

import kotlinx.serialization.Serializable

const val MS_PER_MINUTE = 60_000L
const val MS_PER_HOUR = 3_600_000L
const val MS_PER_DAY = 86_400_000L

/** One row of the pack/habit history. Applies from [effectiveAt] until the next change. */
@Serializable
data class PriceChange(
    val effectiveAt: Long,
    val packPriceCents: Long,
    val sticksPerPack: Int,
    val sticksPerDay: Int,
) {
    val packPrice: Double get() = packPriceCents / 100.0
    val stickPrice: Double get() = packPrice / sticksPerPack
    val sticksPerMs: Double get() = sticksPerDay.toDouble() / MS_PER_DAY
    val moneyPerMs: Double get() = sticksPerMs * stickPrice
}

@Serializable
data class Attempt(
    val id: Long,
    val number: Int,
    val startAt: Long,
    /** null for the current attempt. */
    val endAt: Long?,
    /** When the attempt record was made (start may be backdated in onboarding). */
    val createdAt: Long,
)

enum class RelapseSource { BUMMED, OWN, PACK }

enum class RelapseReason { STRESS, SOCIAL, ALCOHOL, BOREDOM, OTHER }

@Serializable
data class SoftRelapse(
    val id: Long,
    val attemptId: Long,
    val occurredAt: Long,
    val createdAt: Long,
    val sticks: Int,
    val source: RelapseSource,
    /** Only for [RelapseSource.PACK]. */
    val packs: Int = 0,
    val reason: RelapseReason? = null,
    val note: String? = null,
)

@Serializable
data class DeclinedProposal(
    val id: Long,
    val attemptId: Long,
    val at: Long,
    val packs: Int,
    val sticks: Int,
)

enum class EquivalentUnit { PIECE, KG, LITER }

@Serializable
data class EquivalentItem(
    val id: Long,
    val name: String,
    val unit: EquivalentUnit,
    val showOnHome: Boolean,
    val sortOrder: Int,
    val createdAt: Long,
)

@Serializable
data class EquivalentPrice(
    val itemId: Long,
    val effectiveAt: Long,
    val priceCents: Long,
)

@Serializable
data class SentMilestone(
    val attemptId: Long,
    val amountCents: Long,
    val sentAt: Long,
)
