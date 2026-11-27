package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FirestoreRepository
import com.example.domain.engine.BudgetOptimizerEngine
import com.example.domain.engine.SettlementLine
import com.example.domain.model.CommunityTipDoc
import com.example.domain.model.Expense
import com.example.domain.model.ExpenseCategory
import com.example.domain.model.GroupTrip
import com.example.domain.model.PlaceCapacityDoc
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "GroupCommunityVM"

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GroupAndCommunityViewModel @Inject constructor(
    private val firestoreRepo: FirestoreRepository,
    private val budgetEngine: BudgetOptimizerEngine
) : ViewModel() {

    private val activeUid = MutableStateFlow("")
    private val selectedGroupId = MutableStateFlow("")

    val groupTrips: StateFlow<List<GroupTrip>> = activeUid
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList())
            else firestoreRepo.observeGroupTrips(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Group trips error: ${fsErr?.message ?: error.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeExpenses: StateFlow<List<Expense>> = combine(activeUid, selectedGroupId, groupTrips) { uid, selId, trips ->
        val targetId = selId.ifBlank { trips.firstOrNull()?.id.orEmpty() }
        uid to targetId
    }.flatMapLatest { (uid, groupId) ->
        if (uid.isBlank() || groupId.isBlank()) flowOf(emptyList())
        else firestoreRepo.observeGroupExpenses(groupId, uid)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Expenses stream error: ${fsErr?.message ?: error.message}")
                emit(emptyList())
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val placeCapacities: StateFlow<List<PlaceCapacityDoc>> = activeUid
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList())
            else firestoreRepo.observePlaceCapacities(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Capacity error: ${fsErr?.message ?: error.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val communityTips: StateFlow<List<CommunityTipDoc>> = activeUid
        .flatMapLatest { uid ->
            if (uid.isBlank()) flowOf(emptyList())
            else firestoreRepo.observeCommunityTips(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Community tips error: ${fsErr?.message ?: error.message}")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun bindUser(uid: String) {
        activeUid.value = uid
    }

    fun selectGroup(groupId: String) {
        selectedGroupId.value = groupId
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun createGroupTrip(
        title: String,
        destination: String,
        commonBudgetInr: Int,
        friendsCsv: String
    ) {
        viewModelScope.launch {
            val friends = friendsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val defaultPlaces = when (destination.lowercase()) {
                "kodaikanal" -> listOf("Coaker's Walk", "Poombarai Village", "Kodaikanal Lake")
                "madurai" -> listOf("Meenakshi Temple", "Vandiyur Teppakulam", "Gandhi Museum")
                else -> listOf("Marudhamalai Temple", "Gedee Car Museum", "Race Course & Annapoorna")
            }
            val res = firestoreRepo.createGroupTrip(title, destination, commonBudgetInr, friends, defaultPlaces)
            res.onSuccess { id ->
                selectedGroupId.value = id
                _statusBanner.value = "Group trip created! Share the invite code with friends."
            }.onFailure {
                _statusBanner.value = "Could not create group trip: ${it.localizedMessage}"
            }
        }
    }

    fun voteForPlace(trip: GroupTrip, placeName: String) {
        viewModelScope.launch {
            firestoreRepo.voteForGroupPlace(trip, placeName)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun addExpense(
        trip: GroupTrip,
        paidByName: String,
        title: String,
        category: ExpenseCategory,
        amountInr: Int
    ) {
        viewModelScope.launch {
            val res = firestoreRepo.addGroupExpense(trip, paidByName, title, category, amountInr)
            res.onSuccess { _statusBanner.value = "Expense ₹$amountInr split across ${trip.memberNames.size} members." }
                .onFailure { _statusBanner.value = "Failed to add expense: ${it.localizedMessage}" }
        }
    }

    fun calculateSettlements(trip: GroupTrip, expenses: List<Expense>): List<SettlementLine> =
        budgetEngine.calculateGroupBalances(expenses, trip.memberNames)

    fun registerStayDemand(placeId: String, city: String, placeName: String, maxCapacity: Int) {
        viewModelScope.launch {
            val res = firestoreRepo.registerStayInterest(placeId, city, placeName, maxCapacity)
            res.onSuccess { _statusBanner.value = "Checked availability & updated live crowd counter for $placeName." }
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun postTip(city: String, placeName: String, tipText: String) {
        viewModelScope.launch {
            val res = firestoreRepo.postCommunityTip(city, placeName, tipText)
            res.onSuccess { _statusBanner.value = "Community tip published!" }
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun upvoteTip(tipId: String) {
        viewModelScope.launch { firestoreRepo.upvoteCommunityTip(tipId) }
    }

    fun reportTip(tip: CommunityTipDoc) {
        viewModelScope.launch {
            firestoreRepo.reportCommunityTip(tip)
                .onSuccess { _statusBanner.value = "Tip flagged for moderation review." }
        }
    }
}
