package com.uladzislau.breatheforest.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM attempts ORDER BY startAt")
    fun attempts(): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM price_changes ORDER BY effectiveAt")
    fun priceChanges(): Flow<List<PriceChangeEntity>>

    @Query("SELECT * FROM soft_relapses ORDER BY occurredAt")
    fun relapses(): Flow<List<SoftRelapseEntity>>

    @Query("SELECT * FROM declined_proposals ORDER BY at")
    fun declinedProposals(): Flow<List<DeclinedProposalEntity>>

    @Query("SELECT * FROM equivalent_items ORDER BY sortOrder")
    fun equivalentItems(): Flow<List<EquivalentItemEntity>>

    @Query("SELECT * FROM equivalent_prices ORDER BY effectiveAt")
    fun equivalentPrices(): Flow<List<EquivalentPriceEntity>>

    @Query("SELECT * FROM sent_milestones")
    fun sentMilestones(): Flow<List<SentMilestoneEntity>>

    @Query("DELETE FROM attempts")
    suspend fun deleteAttempts()

    @Query("DELETE FROM price_changes")
    suspend fun deletePriceChanges()

    @Insert
    suspend fun insert(attempt: AttemptEntity): Long

    @Insert
    suspend fun insert(price: PriceChangeEntity): Long

    @Insert
    suspend fun insert(relapse: SoftRelapseEntity): Long

    @Insert
    suspend fun insert(declined: DeclinedProposalEntity): Long

    @Query("SELECT * FROM attempts WHERE endAt IS NULL LIMIT 1")
    suspend fun currentAttempt(): AttemptEntity?

    @Query("SELECT * FROM soft_relapses WHERE attemptId = :attemptId")
    suspend fun relapsesOf(attemptId: Long): List<SoftRelapseEntity>

    @Query("UPDATE attempts SET endAt = :endAt WHERE id = :id")
    suspend fun endAttempt(id: Long, endAt: Long)

    @Insert
    suspend fun insert(item: EquivalentItemEntity): Long

    @Insert
    suspend fun insert(price: EquivalentPriceEntity): Long

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM equivalent_items")
    suspend fun maxItemOrder(): Int

    @Query("UPDATE equivalent_items SET name = :name WHERE id = :id")
    suspend fun renameItem(id: Long, name: String)

    @Query("UPDATE equivalent_items SET showOnHome = :shown WHERE id = :id")
    suspend fun showItem(id: Long, shown: Boolean)

    @Query("UPDATE equivalent_items SET sortOrder = :order WHERE id = :id")
    suspend fun orderItem(id: Long, order: Int)

    @Query("DELETE FROM equivalent_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("SELECT * FROM soft_relapses WHERE id = :id")
    suspend fun relapse(id: Long): SoftRelapseEntity?

    @androidx.room.Update
    suspend fun update(relapse: SoftRelapseEntity)

    @Query("DELETE FROM soft_relapses WHERE id = :id")
    suspend fun deleteRelapse(id: Long)

    @Query("SELECT * FROM attempts WHERE id = :id")
    suspend fun attempt(id: Long): AttemptEntity?

    @Query("UPDATE attempts SET startAt = :startAt WHERE id = :id")
    suspend fun setAttemptStart(id: Long, startAt: Long)

    @Query("SELECT * FROM attempts ORDER BY startAt")
    suspend fun attemptsOnce(): List<AttemptEntity>

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insert(sent: SentMilestoneEntity)

    // ---- import: replace everything ----

    @Query("DELETE FROM soft_relapses") suspend fun deleteRelapses()
    @Query("DELETE FROM declined_proposals") suspend fun deleteDeclined()
    @Query("DELETE FROM sent_milestones") suspend fun deleteSent()
    @Query("DELETE FROM equivalent_prices") suspend fun deleteItemPrices()
    @Query("DELETE FROM equivalent_items") suspend fun deleteItems()

    @Insert suspend fun insertAttempts(rows: List<AttemptEntity>)
    @Insert suspend fun insertPrices(rows: List<PriceChangeEntity>)
    @Insert suspend fun insertRelapses(rows: List<SoftRelapseEntity>)
    @Insert suspend fun insertDeclined(rows: List<DeclinedProposalEntity>)
    @Insert suspend fun insertItems(rows: List<EquivalentItemEntity>)
    @Insert suspend fun insertItemPrices(rows: List<EquivalentPriceEntity>)
    @Insert suspend fun insertSent(rows: List<SentMilestoneEntity>)
}
