package com.example.data.process

import com.example.data.local.entity.CoffeeProcessEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CoffeeProcessManager {
    private val comparator = compareBy<CoffeeProcessEntity, String>(String.CASE_INSENSITIVE_ORDER) {
        it.canonicalName
    }

    private val _processesFlow = MutableStateFlow(
        CoffeeProcessEntity.defaultEntities().sortedWith(comparator)
    )
    val processesFlow: StateFlow<List<CoffeeProcessEntity>> = _processesFlow.asStateFlow()

    fun syncProcesses(entities: List<CoffeeProcessEntity>) {
        _processesFlow.value = entities.sortedWith(comparator)
    }

    fun resetDefaultsInMemory() {
        _processesFlow.value = CoffeeProcessEntity.defaultEntities().sortedWith(comparator)
    }

    fun addProcessLocal(rawName: String): CoffeeProcessEntity? {
        val clean = CoffeeProcessEntity.cleanDisplayName(rawName)
        val key = CoffeeProcessEntity.normalizeKey(clean)
        if (clean.isBlank() || key.isBlank()) return null

        val existing = _processesFlow.value.firstOrNull { it.processKey == key }
        val entity = existing?.copy(canonicalName = clean) ?: CoffeeProcessEntity(
            processKey = key,
            canonicalName = clean,
            isDefault = false
        )
        _processesFlow.value = (_processesFlow.value.filterNot { it.processKey == key } + entity)
            .sortedWith(comparator)
        return entity
    }

    fun deleteProcessLocal(processKeyOrName: String) {
        val targetKey = CoffeeProcessEntity.normalizeKey(processKeyOrName)
        if (targetKey.isBlank()) return
        _processesFlow.value = _processesFlow.value.filterNot {
            it.processKey == targetKey || it.canonicalName.equals(processKeyOrName.trim(), ignoreCase = true)
        }
    }
}
