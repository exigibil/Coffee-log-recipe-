package com.example.ui

import com.example.data.local.entity.buildCustomRegionId
import com.example.data.origin.CoffeeCountries
import kotlinx.coroutines.launch

internal object CoffeeOriginCrudHelper {
    fun addCustomRegion(env: CoffeeVmEnv, country: String, region: String) {
        if (country.isBlank() || region.isBlank()) return
        env.scope.launch {
            val saved = env.repository.addCustomRegion(country, region) ?: return@launch
            CoffeeDeleteTombstones.clearCustomRegionTombstone(env, saved.id)
            env.executeFirebaseSync { uid ->
                env.firestoreRepo?.saveCustomRegion(uid, saved)
            }
        }
    }

    fun deleteCustomRegion(env: CoffeeVmEnv, country: String, region: String) {
        if (country.isBlank() || region.isBlank()) return
        val removed = CoffeeCountries.unregisterCustomRegion(country, region)
        val canonicalCountry = removed?.first ?: CoffeeCountries.findCountry(country)?.canonicalName ?: return
        val cleanRegion = removed?.second ?: CoffeeCountries.cleanTitleCasePlace(region)
        if (cleanRegion.isBlank()) return
        val regionId = buildCustomRegionId(canonicalCountry, cleanRegion)
        CoffeeDeleteTombstones.recordDeletedCustomRegion(env, regionId)
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.deleteCustomRegion(canonicalCountry, cleanRegion)
            env.executeFirebaseSync { uid ->
                CoffeeDeleteTombstones.deleteRemoteCustomRegion(env, uid, regionId)
            }
            env.saveState.value = "saved"
        }
    }

    fun addProcess(env: CoffeeVmEnv, name: String) {
        if (name.isBlank()) return
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.addProcess(name)
            env.saveState.value = "saved"
        }
    }

    fun deleteProcess(env: CoffeeVmEnv, processKeyOrName: String) {
        if (processKeyOrName.isBlank()) return
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.deleteProcess(processKeyOrName)
            env.saveState.value = "saved"
        }
    }
}
