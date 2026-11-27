package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface TourMateDao {

    @Query("SELECT * FROM cached_itineraries ORDER BY savedAtMillis DESC")
    fun observeCachedItineraries(): Flow<List<CachedItineraryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItinerary(item: CachedItineraryEntity)

    @Query("DELETE FROM cached_itineraries WHERE id = :id")
    suspend fun deleteItinerary(id: String)

    @Query("SELECT * FROM offline_emergency_contacts ORDER BY city ASC")
    fun observeEmergencyContacts(): Flow<List<EmergencyContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmergencyContacts(items: List<EmergencyContactEntity>)

    @Query("SELECT * FROM offline_phrases ORDER BY category ASC")
    fun observePhrases(): Flow<List<PhraseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhrases(items: List<PhraseEntity>)

    @Query("SELECT * FROM journal_entries ORDER BY timestampMillis DESC")
    fun observeJournalEntries(): Flow<List<JournalEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntry(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteJournalEntry(id: String)

    @Query("SELECT * FROM packing_items ORDER BY id ASC")
    fun observePackingItems(): Flow<List<PackingChecklistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackingItems(items: List<PackingChecklistEntity>)

    @Query("UPDATE packing_items SET checked = :checked WHERE id = :id")
    suspend fun updatePackingChecked(id: String, checked: Boolean)

    @Query("DELETE FROM cached_itineraries")
    suspend fun clearItineraries()

    @Query("DELETE FROM journal_entries")
    suspend fun clearJournal()

    @Query("DELETE FROM packing_items")
    suspend fun clearPacking()
}

@Database(
    entities = [
        CachedItineraryEntity::class,
        EmergencyContactEntity::class,
        PhraseEntity::class,
        JournalEntryEntity::class,
        PackingChecklistEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TourMateDatabase : RoomDatabase() {
    abstract fun tourMateDao(): TourMateDao
}
