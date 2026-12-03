package com.uladzislau.breatheforest.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.uladzislau.breatheforest.domain.Attempt
import com.uladzislau.breatheforest.domain.DeclinedProposal
import com.uladzislau.breatheforest.domain.EquivalentItem
import com.uladzislau.breatheforest.domain.EquivalentPrice
import com.uladzislau.breatheforest.domain.EquivalentUnit
import com.uladzislau.breatheforest.domain.PriceChange
import com.uladzislau.breatheforest.domain.RelapseReason
import com.uladzislau.breatheforest.domain.RelapseSource
import com.uladzislau.breatheforest.domain.SentMilestone
import com.uladzislau.breatheforest.domain.SoftRelapse

// Rows are only appended (history), never rewritten, except the 24 h correction windows.
// Sums and the forest are computed from these rows by the domain module.

@Entity(tableName = "attempts")
data class AttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: Int,
    val startAt: Long,
    val endAt: Long?,
    val createdAt: Long,
) {
    fun toDomain() = Attempt(id, number, startAt, endAt, createdAt)
}

@Entity(tableName = "price_changes")
data class PriceChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val effectiveAt: Long,
    val packPriceCents: Long,
    val sticksPerPack: Int,
    val sticksPerDay: Int,
) {
    fun toDomain() = PriceChange(effectiveAt, packPriceCents, sticksPerPack, sticksPerDay)
}

@Entity(
    tableName = "soft_relapses",
    foreignKeys = [ForeignKey(AttemptEntity::class, ["id"], ["attemptId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("attemptId")],
)
data class SoftRelapseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attemptId: Long,
    val occurredAt: Long,
    val createdAt: Long,
    val sticks: Int,
    val source: RelapseSource,
    val packs: Int,
    val reason: RelapseReason?,
    val note: String?,
) {
    fun toDomain() = SoftRelapse(id, attemptId, occurredAt, createdAt, sticks, source, packs, reason, note)
}

@Entity(
    tableName = "declined_proposals",
    foreignKeys = [ForeignKey(AttemptEntity::class, ["id"], ["attemptId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("attemptId")],
)
data class DeclinedProposalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attemptId: Long,
    val at: Long,
    val packs: Int,
    val sticks: Int,
) {
    fun toDomain() = DeclinedProposal(id, attemptId, at, packs, sticks)
}

@Entity(tableName = "equivalent_items")
data class EquivalentItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unit: EquivalentUnit,
    val showOnHome: Boolean,
    val sortOrder: Int,
    val createdAt: Long,
) {
    fun toDomain() = EquivalentItem(id, name, unit, showOnHome, sortOrder, createdAt)
}

@Entity(
    tableName = "equivalent_prices",
    foreignKeys = [ForeignKey(EquivalentItemEntity::class, ["id"], ["itemId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("itemId")],
)
data class EquivalentPriceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val effectiveAt: Long,
    val priceCents: Long,
) {
    fun toDomain() = EquivalentPrice(itemId, effectiveAt, priceCents)
}

@Entity(
    tableName = "sent_milestones",
    primaryKeys = ["attemptId", "amountCents"],
    foreignKeys = [ForeignKey(AttemptEntity::class, ["id"], ["attemptId"], onDelete = ForeignKey.CASCADE)],
)
data class SentMilestoneEntity(
    val attemptId: Long,
    val amountCents: Long,
    val sentAt: Long,
) {
    fun toDomain() = SentMilestone(attemptId, amountCents, sentAt)
}
