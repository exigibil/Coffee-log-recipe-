package com.example.data.espresso

import java.text.Normalizer
import java.util.Locale

internal object ShotCoffeeIdentityMatcher {
    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")
    const val SESSION_WINDOW_MS = 12L * 60L * 60L * 1000L

    fun normalizeToken(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        val stripped = combiningMarksRegex.replace(decomposed, "")
        return stripped
            .lowercase(Locale.ROOT)
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun hasDescriptorFields(shot: LearnerShot): Boolean {
        return normalizeToken(shot.coffeeOrigin).isNotEmpty() ||
            normalizeToken(shot.coffeeVariety).isNotEmpty() ||
            normalizeToken(shot.coffeeProcess).isNotEmpty() ||
            normalizeToken(shot.coffeeName).isNotEmpty()
    }

    fun hasCoffeeIdentity(shot: LearnerShot): Boolean {
        return hasDescriptorFields(shot) || normalizeToken(shot.coffeeKey).isNotEmpty()
    }

    fun shotsMatchCoffee(a: LearnerShot, b: LearnerShot): Boolean {
        val aFields = listOf(
            normalizeToken(a.coffeeOrigin),
            normalizeToken(a.coffeeVariety),
            normalizeToken(a.coffeeProcess),
            normalizeToken(a.coffeeName)
        )
        val bFields = listOf(
            normalizeToken(b.coffeeOrigin),
            normalizeToken(b.coffeeVariety),
            normalizeToken(b.coffeeProcess),
            normalizeToken(b.coffeeName)
        )

        var overlapCount = 0
        for (i in aFields.indices) {
            val fa = aFields[i]
            val fb = bFields[i]
            if (fa.isNotEmpty() && fb.isNotEmpty()) {
                if (fa != fb) return false
                overlapCount++
            }
        }
        if (overlapCount > 0) return true

        val aHasDescriptors = aFields.any { it.isNotEmpty() }
        val bHasDescriptors = bFields.any { it.isNotEmpty() }
        if (aHasDescriptors || bHasDescriptors) {
            return false
        }

        val keyA = normalizeToken(a.coffeeKey)
        val keyB = normalizeToken(b.coffeeKey)
        return keyA.isNotEmpty() && keyA == keyB
    }

    fun sameNoCoffeeSession(a: LearnerShot, b: LearnerShot): Boolean {
        if (hasCoffeeIdentity(a) || hasCoffeeIdentity(b)) return false
        if (a.timestamp <= 0L || b.timestamp <= 0L) return true
        return kotlin.math.abs(a.timestamp - b.timestamp) <= SESSION_WINDOW_MS
    }

    fun strictBucketKey(shot: LearnerShot): String {
        val o = normalizeToken(shot.coffeeOrigin)
        val v = normalizeToken(shot.coffeeVariety)
        val p = normalizeToken(shot.coffeeProcess)
        val n = normalizeToken(shot.coffeeName)
        if (o.isNotEmpty() || v.isNotEmpty() || p.isNotEmpty() || n.isNotEmpty()) {
            return "d:$o|$v|$p|$n"
        }
        val k = normalizeToken(shot.coffeeKey)
        if (k.isNotEmpty()) return "k:$k"
        return "__no_coffee__"
    }

    fun formatCoffeeBasisLabel(shot: LearnerShot): String {
        val seen = linkedSetOf<String>()
        val parts = mutableListOf<String>()
        listOf(
            shot.coffeeName.trim(),
            shot.coffeeOrigin.trim(),
            shot.coffeeVariety.trim(),
            shot.coffeeProcess.trim()
        ).forEach { raw ->
            if (raw.isNotEmpty()) {
                val norm = normalizeToken(raw)
                if (norm.isNotEmpty() && seen.add(norm)) {
                    parts.add(raw)
                }
            }
        }
        return parts.joinToString(" · ")
    }
}
