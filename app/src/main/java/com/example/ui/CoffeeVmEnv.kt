package com.example.ui

import android.app.Application
import android.content.SharedPreferences
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.equipment.EquipmentPrefs
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.FirestoreCoffeeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal const val KEY_FRESH_EMPTY_DATABASE = "fresh_empty_database"

internal class CoffeeVmEnv(
    val application: Application,
    val database: CoffeeDatabase,
    val prefs: SharedPreferences,
    val repository: CoffeeRepository,
    val scope: CoroutineScope,
    val allCoffees: StateFlow<List<CoffeeWithRecipes>>,
    val allRoasters: StateFlow<List<RoasterEntity>>,
    val allCustomRegions: StateFlow<List<CustomRegionEntity>>,
    val equipmentState: MutableStateFlow<EquipmentMemoryState>,
    val stopwatchState: MutableStateFlow<BrewStopwatchState>,
    val saveState: MutableStateFlow<String>,
    val startupWarning: MutableStateFlow<String?>,
    val searchQuery: MutableStateFlow<String>,
    val selectedRoasterFilter: MutableStateFlow<String>,
    val viewMode: MutableStateFlow<ViewMode>,
    val publicRecipes: MutableStateFlow<List<PublicRecipe>>,
    val starredPublicRecipeIds: MutableStateFlow<Set<String>>,
    val isSavingStopwatch: MutableStateFlow<Boolean>,
    val stopwatchFeedback: MutableSharedFlow<StopwatchSaveFeedback>,
    val openCoffeeRequest: MutableSharedFlow<String>,
    val isAddCoffeeOpen: MutableStateFlow<Boolean>,
    val isManageRoastersOpen: MutableStateFlow<Boolean>,
    val isLensOpen: MutableStateFlow<Boolean>,
    val isCommunityRecipesOpen: MutableStateFlow<Boolean>,
    val copyModalText: MutableStateFlow<String?>
) {
    val dirtyRecipeIds = mutableSetOf<String>()
    val pendingDeletedCoffeeIds: MutableSet<String> = prefs.getStringSet("pending_deleted_coffee_ids", emptySet())
        ?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
    val pendingDeletedRecipeIds: MutableSet<String> = prefs.getStringSet("pending_deleted_recipe_ids", emptySet())
        ?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
    val pendingDeletedCustomRegionIds: MutableSet<String> = prefs.getStringSet("pending_deleted_custom_region_ids", emptySet())
        ?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
    var cachedRemoteCoffees: List<CoffeeEntity>? = null
    var cachedRemoteRecipes: List<RecipeEntity>? = null
    var cachedRemoteRoasters: List<RoasterEntity>? = null

    var activeUserId: String? = null
    var firestoreRepo: FirestoreCoffeeRepository? = null
    var syncDelegateOverride: CoffeeViewModel.FirestoreSyncDelegate? = null
    var currentAuthorName: String = "Coffee Barista"

    lateinit var executeFirebaseSync: suspend (suspend (String) -> Unit) -> Unit
    lateinit var checkDuplicatesOnce: suspend () -> Unit

    fun rememberEquipmentUsed(grinder: String, machine: String) {
        if (grinder.isNotBlank()) EquipmentPrefs.rememberGrinder(prefs, grinder)
        if (machine.isNotBlank()) EquipmentPrefs.rememberMachine(prefs, machine)
        if (grinder.isNotBlank() || machine.isNotBlank()) {
            equipmentState.value = EquipmentPrefs.loadState(prefs, allCoffees.value)
        }
    }
}
