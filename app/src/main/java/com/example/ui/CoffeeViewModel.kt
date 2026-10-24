package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.ImportMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ViewMode {
    CARDS,
    TABLE
}

class CoffeeViewModel(application: Application) : AndroidViewModel(application) {
    private val database = CoffeeDatabase.getDatabase(application)
    val repository = CoffeeRepository(database.coffeeDao(), database.roasterDao(), viewModelScope)

    val allCoffees: StateFlow<List<CoffeeWithRecipes>> = repository.allCoffees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRoasters: StateFlow<List<RoasterEntity>> = repository.allRoasters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedRoasterFilter = MutableStateFlow("All")
    val selectedRoasterFilter: StateFlow<String> = _selectedRoasterFilter.asStateFlow()

    private val _viewMode = MutableStateFlow(ViewMode.CARDS)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _saveState = MutableStateFlow("saved")
    val saveState: StateFlow<String> = _saveState.asStateFlow()

    // Dialog state
    var isAddCoffeeOpen = MutableStateFlow(false)
    var isManageRoastersOpen = MutableStateFlow(false)
    var isLensOpen = MutableStateFlow(false)
    var isShareSyncOpen = MutableStateFlow(false)
    var activeRecipeAddCoffeeId = MutableStateFlow<String?>(null)
    var editingCoffee = MutableStateFlow<CoffeeWithRecipes?>(null)
    var editingRecipe = MutableStateFlow<Pair<String, RecipeEntity>?>(null) // coffeeId to RecipeEntity
    var copyModalText = MutableStateFlow<String?>(null)

    val filteredCoffees: StateFlow<List<CoffeeWithRecipes>> = combine(
        allCoffees,
        allRoasters,
        _searchQuery,
        _selectedRoasterFilter
    ) { coffees, roasters, query, filter ->
        val q = query.trim().lowercase()
        val roasterOrder = roasters.map { it.name }

        coffees.filter { cwr ->
            (filter == "All" || cwr.coffee.roaster == filter) &&
            (q.isEmpty() || matchQuery(cwr, q))
        }.sortedWith { a, b ->
            val idxA = roasterOrder.indexOf(a.coffee.roaster).let { if (it == -1) 999 else it }
            val idxB = roasterOrder.indexOf(b.coffee.roaster).let { if (it == -1) 999 else it }
            if (idxA != idxB) idxA.compareTo(idxB)
            else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun matchQuery(cwr: CoffeeWithRecipes, q: String): Boolean {
        val c = cwr.coffee
        if (c.name.lowercase().contains(q) ||
            c.roaster.lowercase().contains(q) ||
            c.origin.lowercase().contains(q) ||
            c.process.lowercase().contains(q) ||
            c.variety.lowercase().contains(q) ||
            c.notes.lowercase().contains(q)
        ) return true

        return cwr.recipes.any { r ->
            r.grinder.lowercase().contains(q) ||
            r.machine.lowercase().contains(q) ||
            r.grindSetting.lowercase().contains(q) ||
            r.roast.lowercase().contains(q) ||
            r.grinderUpgrade.lowercase().contains(q)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setRoasterFilter(filter: String) {
        _selectedRoasterFilter.value = filter
    }

    fun setViewMode(mode: ViewMode) {
        _viewMode.value = mode
    }

    fun updateCoffeeField(coffeeId: String, field: String, value: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeField(coffeeId, field, value)
            _saveState.value = "saved"
        }
    }

    fun updateCoffeeRoaster(coffeeId: String, newRoaster: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeField(coffeeId, "roaster", newRoaster)
            _saveState.value = "saved"
        }
    }

    fun updateRecipeField(coffeeId: String, recipeId: String, field: String, value: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateRecipeField(coffeeId, recipeId, field, value)
            _saveState.value = "saved"
        }
    }

    fun addCoffee(roaster: String, name: String, origin: String, process: String, variety: String, notes: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.addCoffee(roaster, name, origin, process, variety, notes)
            _saveState.value = "saved"
            isAddCoffeeOpen.value = false
        }
    }

    fun deleteCoffee(coffeeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteCoffee(coffeeId)
            _saveState.value = "saved"
        }
    }

    fun addRecipe(coffeeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.addRecipe(coffeeId)
            _saveState.value = "saved"
        }
    }

    fun deleteRecipe(coffeeId: String, recipeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteRecipe(coffeeId, recipeId)
            _saveState.value = "saved"
        }
    }

    fun addRoaster(name: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.addRoaster(name)
            _saveState.value = "saved"
        }
    }

    fun renameRoaster(oldName: String, newName: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.renameRoaster(oldName, newName)
            if (_selectedRoasterFilter.value == oldName) {
                _selectedRoasterFilter.value = newName.trim()
            }
            _saveState.value = "saved"
        }
    }

    fun deleteRoaster(name: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteRoaster(name)
            if (_selectedRoasterFilter.value == name) {
                _selectedRoasterFilter.value = "All"
            }
            _saveState.value = "saved"
        }
    }

    fun resetToSeedData() {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.resetToSeedData()
            _selectedRoasterFilter.value = "All"
            _searchQuery.value = ""
            _saveState.value = "saved"
        }
    }

    // Lens Smart Scanning feature
    fun parseLensText(text: String): ParsedLensResult {
        return CoffeeLensParser.parse(text)
    }

    fun addCoffeeFromLens(result: ParsedLensResult) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val recipe = RecipeEntity(
                id = "r" + System.currentTimeMillis(),
                coffeeId = "",
                grinder = result.grinder,
                grinderType = result.grinderType,
                grinderUpgrade = result.grinderUpgrade,
                machine = result.machine,
                dose = result.dose,
                yieldMl = result.yieldMl,
                time = result.time,
                grindSetting = result.grindSetting,
                roast = result.roast,
                notes = result.notes
            )
            repository.addCoffee(
                roaster = result.roaster,
                name = result.name.ifBlank { "Scanned Coffee" },
                origin = result.origin,
                process = result.process,
                variety = result.variety,
                notes = result.notes,
                recipe = recipe
            )
            _saveState.value = "saved"
            isLensOpen.value = false
        }
    }

    // Copy formatted text
    fun openCopyModal(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null) {
        copyModalText.value = repository.buildShareText(coffee, recipe)
    }
}
