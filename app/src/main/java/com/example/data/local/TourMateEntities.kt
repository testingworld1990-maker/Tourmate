package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_itineraries")
data class CachedItineraryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val city: String,
    val destinationLocalScript: String,
    val durationLabel: String,
    val mustReturnByLabel: String,
    val safetyScore: Int,
    val totalCostInr: Int,
    val stopsSummaryPipe: String,
    val savedAtMillis: Long
)

@Entity(tableName = "offline_emergency_contacts")
data class EmergencyContactEntity(
    @PrimaryKey val id: String,
    val city: String,
    val name: String,
    val category: String,
    val phone: String,
    val notes: String
)

@Entity(tableName = "offline_phrases")
data class PhraseEntity(
    @PrimaryKey val id: String,
    val category: String,
    val english: String,
    val tamil: String,
    val tamilTranslit: String,
    val hindi: String,
    val hindiTranslit: String
)

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey val id: String,
    val tripTitle: String,
    val city: String,
    val note: String,
    val voiceTranscript: String?,
    val photoUriString: String?,
    val timestampMillis: Long
)

@Entity(tableName = "packing_items")
data class PackingChecklistEntity(
    @PrimaryKey val id: String,
    val cityId: String,
    val label: String,
    val reason: String,
    val checked: Boolean
)
