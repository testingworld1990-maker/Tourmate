package com.example.data.local

import com.example.data.seed.SeedCityCatalog
import com.example.domain.engine.BilingualScriptEngine
import com.example.domain.model.Itinerary
import com.example.domain.model.JournalEntry
import com.example.domain.model.PackingItem
import com.example.domain.model.PhraseItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineRepository @Inject constructor(
    private val dao: TourMateDao,
    private val seedCatalog: SeedCityCatalog,
    private val scriptEngine: BilingualScriptEngine
) {
    val cachedItineraries: Flow<List<CachedItineraryEntity>> = dao.observeCachedItineraries()
    val emergencyContacts: Flow<List<EmergencyContactEntity>> = dao.observeEmergencyContacts()
    val phrases: Flow<List<PhraseItem>> = dao.observePhrases().map { list ->
        if (list.isEmpty()) seedCatalog.getPhrasebook()
        else list.map { PhraseItem(it.id, it.category, it.english, it.tamil, it.tamilTranslit, it.hindi, it.hindiTranslit) }
    }
    val journalEntries: Flow<List<JournalEntry>> = dao.observeJournalEntries().map { list ->
        list.map { JournalEntry(it.id, it.tripTitle, it.city, it.note, it.voiceTranscript, it.photoUriString, it.timestampMillis) }
    }
    val packingItems: Flow<List<PackingItem>> = dao.observePackingItems().map { list ->
        list.map { PackingItem(it.id, it.label, it.reason, it.checked) }
    }

    suspend fun ensureSeededOfflineData() {
        val emergencyList = mutableListOf(
            EmergencyContactEntity("nat_112", "All India", "National Emergency", "SOS", "112", "Police, Fire & Ambulance unified helpline"),
            EmergencyContactEntity("nat_181", "All India", "Women Helpline", "Women Safety", "181", "24x7 Women safety & distress response"),
            EmergencyContactEntity("nat_108", "All India", "Emergency Ambulance", "Medical", "108", "Free state medical ambulance"),
            EmergencyContactEntity("nat_139", "All India", "Railway & Transit Help", "Transit", "139", "Live train status & security")
        )
        seedCatalog.getCities().forEach { city ->
            city.emergencyStations.forEachIndexed { idx, st ->
                emergencyList += EmergencyContactEntity(
                    id = "${city.cityId}_st_$idx",
                    city = city.cityName,
                    name = st.name,
                    category = st.type,
                    phone = st.phone,
                    notes = "${st.area} • ${st.distanceKm} km away"
                )
            }
        }
        dao.insertEmergencyContacts(emergencyList)

        val phraseEntities = seedCatalog.getPhrasebook().map {
            PhraseEntity(it.id, it.category, it.english, it.tamil, it.tamilTranslit, it.hindi, it.hindiTranslit)
        }
        dao.insertPhrases(phraseEntities)
    }

    suspend fun cacheItineraryOffline(itinerary: Itinerary) {
        val stops = itinerary.days.flatMap { it.stops }.joinToString("|") { it.name.userScript }
        dao.upsertItinerary(
            CachedItineraryEntity(
                id = itinerary.id,
                title = itinerary.title,
                city = itinerary.destination,
                destinationLocalScript = itinerary.destinationLocalScript,
                durationLabel = itinerary.durationLabel,
                mustReturnByLabel = scriptEngine.formatMinutesOfDay(itinerary.mustReturnByMinute),
                safetyScore = itinerary.safetyScore,
                totalCostInr = itinerary.budgetBreakdown.totalInr,
                stopsSummaryPipe = stops,
                savedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCachedItinerary(id: String) = dao.deleteItinerary(id)

    suspend fun addJournalEntry(entry: JournalEntry) {
        dao.insertJournalEntry(
            JournalEntryEntity(
                id = entry.id,
                tripTitle = entry.tripTitle,
                city = entry.city,
                note = entry.note,
                voiceTranscript = entry.voiceTranscript,
                photoUriString = entry.photoUriString,
                timestampMillis = entry.timestampMillis
            )
        )
    }

    suspend fun deleteJournalEntry(id: String) = dao.deleteJournalEntry(id)

    suspend fun savePackingChecklist(cityId: String, items: List<PackingItem>) {
        dao.upsertPackingItems(items.map { PackingChecklistEntity("${cityId}_${it.id}", cityId, it.label, it.reason, it.checked) })
    }

    suspend fun togglePackingItem(id: String, checked: Boolean) = dao.updatePackingChecked(id, checked)

    suspend fun clearAllUserLocalData() {
        dao.clearItineraries()
        dao.clearJournal()
        dao.clearPacking()
    }
}
