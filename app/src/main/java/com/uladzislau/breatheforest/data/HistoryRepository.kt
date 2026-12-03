package com.uladzislau.breatheforest.data

import androidx.room.withTransaction
import com.uladzislau.breatheforest.data.db.AppDatabase
import com.uladzislau.breatheforest.data.db.AttemptEntity
import com.uladzislau.breatheforest.data.db.DeclinedProposalEntity
import com.uladzislau.breatheforest.data.db.EquivalentItemEntity
import com.uladzislau.breatheforest.data.db.EquivalentPriceEntity
import com.uladzislau.breatheforest.data.db.PriceChangeEntity
import com.uladzislau.breatheforest.data.db.SentMilestoneEntity
import com.uladzislau.breatheforest.data.db.SoftRelapseEntity
import com.uladzislau.breatheforest.domain.Attempt
import com.uladzislau.breatheforest.domain.BackupData
import com.uladzislau.breatheforest.domain.DeclinedProposal
import com.uladzislau.breatheforest.domain.EditRules
import com.uladzislau.breatheforest.domain.EquivalentItem
import com.uladzislau.breatheforest.domain.EquivalentPrice
import com.uladzislau.breatheforest.domain.EquivalentUnit
import com.uladzislau.breatheforest.domain.PriceHistory
import com.uladzislau.breatheforest.domain.SentMilestone
import com.uladzislau.breatheforest.domain.SoftRelapse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.combine

/** Everything the domain calculations need, as one snapshot. */
data class History(
    val attempts: List<Attempt>,
    /** null only before onboarding. */
    val prices: PriceHistory?,
    val relapses: List<SoftRelapse>,
    val declined: List<DeclinedProposal>,
    val items: List<EquivalentItem>,
    val itemPrices: List<EquivalentPrice>,
    val sentMilestones: List<SentMilestone>,
) {
    val current: Attempt? get() = attempts.lastOrNull { it.endAt == null }
}

class HistoryRepository(private val db: AppDatabase) {
    private val dao = db.historyDao()

    val history: Flow<History> = combine(
        combine(dao.attempts(), dao.priceChanges(), dao.relapses()) { a, p, r ->
            Triple(a.map { it.toDomain() }, p.map { it.toDomain() }, r.map { it.toDomain() })
        },
        combine(dao.declinedProposals(), dao.equivalentItems(), dao.equivalentPrices(), dao.sentMilestones()) { d, i, ip, m ->
            History(emptyList(), null, emptyList(), d.map { it.toDomain() }, i.map { it.toDomain() }, ip.map { it.toDomain() }, m.map { it.toDomain() })
        },
    ) { (attempts, prices, relapses), rest ->
        rest.copy(attempts = attempts, prices = prices.takeIf { it.isNotEmpty() }?.let(::PriceHistory), relapses = relapses)
    }

    /** Onboarding: the first price row and attempt №1, in one transaction. */
    suspend fun startFirstAttempt(quitAt: Long, now: Long, packPriceCents: Long, sticksPerPack: Int, sticksPerDay: Int) {
        db.withTransaction {
            // If the app was killed after this step but before the onboarding flag was saved, start clean.
            dao.deleteAttempts()
            dao.deletePriceChanges()
            dao.insert(PriceChangeEntity(effectiveAt = quitAt, packPriceCents = packPriceCents, sticksPerPack = sticksPerPack, sticksPerDay = sticksPerDay))
            dao.insert(AttemptEntity(number = 1, startAt = quitAt, endAt = null, createdAt = now))
        }
    }

    suspend fun addSoftRelapse(r: SoftRelapse): Long = dao.insert(
        SoftRelapseEntity(
            attemptId = r.attemptId, occurredAt = r.occurredAt, createdAt = r.createdAt, sticks = r.sticks,
            source = r.source, packs = r.packs, reason = r.reason, note = r.note,
        ),
    )

    suspend fun relapsesOf(attemptId: Long): List<SoftRelapse> = dao.relapsesOf(attemptId).map { it.toDomain() }

    suspend fun declineRestart(attemptId: Long, at: Long, packs: Int, sticks: Int) {
        dao.insert(DeclinedProposalEntity(attemptId = attemptId, at = at, packs = packs, sticks = sticks))
    }

    /** Full relapse: close the current attempt now and start the next one from zero. */
    suspend fun fullRelapse(now: Long) {
        db.withTransaction {
            val current = dao.currentAttempt() ?: return@withTransaction
            dao.endAttempt(current.id, now)
            dao.insert(AttemptEntity(number = current.number + 1, startAt = now, endAt = null, createdAt = now))
        }
    }

    // ---- equivalents ----

    suspend fun addItem(name: String, unit: EquivalentUnit, priceCents: Long, now: Long) {
        db.withTransaction {
            val id = dao.insert(EquivalentItemEntity(name = name, unit = unit, showOnHome = true, sortOrder = dao.maxItemOrder() + 1, createdAt = now))
            dao.insert(EquivalentPriceEntity(itemId = id, effectiveAt = now, priceCents = priceCents))
        }
    }

    /** A new price applies from [now] on; what was already converted keeps the old price. */
    suspend fun setItemPrice(itemId: Long, priceCents: Long, now: Long) {
        dao.insert(EquivalentPriceEntity(itemId = itemId, effectiveAt = now, priceCents = priceCents))
    }

    suspend fun renameItem(itemId: Long, name: String) = dao.renameItem(itemId, name)

    suspend fun showItem(itemId: Long, shown: Boolean) = dao.showItem(itemId, shown)

    /** Swap the order of two items. */
    suspend fun swapItems(a: EquivalentItem, b: EquivalentItem) {
        db.withTransaction {
            dao.orderItem(a.id, b.sortOrder)
            dao.orderItem(b.id, a.sortOrder)
        }
    }

    /** Removes the item and its price history everywhere. */
    suspend fun deleteItem(itemId: Long) = dao.deleteItem(itemId)

    // ---- corrections (24 h windows) and settings ----

    /** Fixes a soft relapse while its 24 h window is open; returns false if it is locked. */
    suspend fun updateRelapse(r: SoftRelapse, now: Long): Boolean = db.withTransaction {
        val old = dao.relapse(r.id)?.toDomain() ?: return@withTransaction false
        if (EditRules.relapseEditableFor(old, now) <= 0) return@withTransaction false
        dao.update(
            SoftRelapseEntity(
                id = old.id, attemptId = old.attemptId, occurredAt = r.occurredAt, createdAt = old.createdAt, sticks = r.sticks,
                source = r.source, packs = r.packs, reason = r.reason, note = r.note,
            ),
        )
        true
    }

    suspend fun deleteRelapse(id: Long, now: Long): Boolean = db.withTransaction {
        val old = dao.relapse(id)?.toDomain() ?: return@withTransaction false
        if (EditRules.relapseEditableFor(old, now) <= 0) return@withTransaction false
        dao.deleteRelapse(id)
        true
    }

    /** Moves the start of the current attempt, inside the rules of [EditRules]. */
    suspend fun setAttemptStart(attemptId: Long, start: Long, now: Long): Boolean = db.withTransaction {
        val a = dao.attempt(attemptId)?.toDomain() ?: return@withTransaction false
        val previousEnd = dao.attemptsOnce().map { it.toDomain() }.filter { it.number < a.number }.mapNotNull { it.endAt }.maxOrNull()
        val earliest = dao.relapsesOf(attemptId).minOfOrNull { it.occurredAt }
        if (!EditRules.canEditAttemptStart(a, now) || !EditRules.isValidAttemptStart(start, previousEnd, earliest, now)) {
            return@withTransaction false
        }
        dao.setAttemptStart(attemptId, start)
        true
    }

    /** New pack price / sticks: applies from [now] on, earlier periods keep the old values. */
    suspend fun changePrice(packPriceCents: Long, sticksPerPack: Int, sticksPerDay: Int, now: Long) {
        dao.insert(PriceChangeEntity(effectiveAt = now, packPriceCents = packPriceCents, sticksPerPack = sticksPerPack, sticksPerDay = sticksPerDay))
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) { db.clearAllTables() }

    suspend fun markMilestonesSent(attemptId: Long, amounts: List<Long>, now: Long) {
        db.withTransaction { amounts.forEach { dao.insert(SentMilestoneEntity(attemptId, it, now)) } }
    }

    // ---- export / import ----

    /** Import: all current rows are replaced by [d] in one transaction (ids kept, so links stay intact). */
    suspend fun replaceAll(d: BackupData) {
        db.withTransaction {
            dao.deleteRelapses(); dao.deleteDeclined(); dao.deleteSent()
            dao.deleteItemPrices(); dao.deleteItems()
            dao.deleteAttempts(); dao.deletePriceChanges()
            dao.insertAttempts(d.attempts.map { AttemptEntity(it.id, it.number, it.startAt, it.endAt, it.createdAt) })
            dao.insertPrices(d.prices.map { PriceChangeEntity(effectiveAt = it.effectiveAt, packPriceCents = it.packPriceCents, sticksPerPack = it.sticksPerPack, sticksPerDay = it.sticksPerDay) })
            dao.insertRelapses(d.relapses.map { SoftRelapseEntity(it.id, it.attemptId, it.occurredAt, it.createdAt, it.sticks, it.source, it.packs, it.reason, it.note) })
            dao.insertDeclined(d.declined.map { DeclinedProposalEntity(it.id, it.attemptId, it.at, it.packs, it.sticks) })
            dao.insertItems(d.items.map { EquivalentItemEntity(it.id, it.name, it.unit, it.showOnHome, it.sortOrder, it.createdAt) })
            dao.insertItemPrices(d.itemPrices.map { EquivalentPriceEntity(itemId = it.itemId, effectiveAt = it.effectiveAt, priceCents = it.priceCents) })
            dao.insertSent(d.sentMilestones.map { SentMilestoneEntity(it.attemptId, it.amountCents, it.sentAt) })
        }
    }
}
