package com.example.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Loads and caches bundled static JSON reference catalogs from `resources/coffee_data/`.
 * Works identically on Android ART and local JVM/Robolectric unit tests without requiring a Context.
 */
object CatalogResourceLoader {

    fun loadText(fileName: String): String {
        val stream = CatalogResourceLoader::class.java.classLoader
            ?.getResourceAsStream("coffee_data/$fileName")
            ?: throw IllegalStateException("Missing bundled resource coffee_data/$fileName")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun loadJsonArray(fileName: String): JSONArray = JSONArray(loadText(fileName))

    fun loadJsonObject(fileName: String): JSONObject = JSONObject(loadText(fileName))

    fun JSONArray.toStringList(): List<String> = List(length()) { optString(it) }

    fun JSONObject?.toStringMap(): Map<String, String> {
        if (this == null || length() == 0) return emptyMap()
        val map = linkedMapOf<String, String>()
        val iter = keys()
        while (iter.hasNext()) {
            val k = iter.next()
            map[k] = optString(k)
        }
        return map
    }

    fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
        List(length()) { idx -> transform(getJSONObject(idx)) }
}
