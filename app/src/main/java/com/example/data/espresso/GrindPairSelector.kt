package com.example.data.espresso

import kotlin.math.abs

internal object GrindPairSelector {
    private const val SUBCLUSTER_GRIND_GAP = 1.5
    private const val SESSION_GAP_MS = 6L * 60L * 60L * 1000L

    fun resolveMinPairDiff(grindStep: Double): Double {
        return if (grindStep > 0.0 && grindStep.isFinite()) {
            maxOf(GrindTimeLearner.MIN_PAIR_GRIND_DIFF, grindStep * 0.5)
        } else {
            GrindTimeLearner.MIN_PAIR_GRIND_DIFF
        }
    }

    fun countDistinctValidGrinds(shots: List<LearnerShot>, minPairDiff: Double): Int {
        val valid = GrindSlopeEstimator.filterSessionShots(shots)
        return countDistinctGrinds(valid.mapNotNull { it.grindSetting }, minPairDiff)
    }

    fun countDistinctGrinds(grinds: List<Double>, minPairDiff: Double): Int {
        val sorted = grinds.filter { it.isFinite() }.sorted()
        var count = 0
        var prev: Double? = null
        for (g in sorted) {
            if (prev == null || abs(g - prev) >= minPairDiff - 1e-9) {
                count++
                prev = g
            }
        }
        return count
    }

    fun canonicalSortShots(shots: List<LearnerShot>): List<LearnerShot> {
        return shots.sortedWith(
            compareBy<LearnerShot>(
                { it.grindSetting ?: Double.MAX_VALUE },
                { it.timeSec },
                { it.doseGrams ?: Double.MAX_VALUE },
                { it.yieldGrams ?: Double.MAX_VALUE }
            )
        )
    }

    fun buildEqualWeightPairs(
        shots: List<LearnerShot>,
        minPairDiff: Double,
        requireSameCoffeePairs: Boolean = true
    ): List<Pair<LearnerShot, LearnerShot>> {
        val sorted = canonicalSortShots(shots)
        val pairs = mutableListOf<Pair<LearnerShot, LearnerShot>>()
        for (i in sorted.indices) {
            for (j in i + 1 until sorted.size) {
                val si = sorted[i]
                val sj = sorted[j]
                if (requireSameCoffeePairs && ShotCoffeeIdentityMatcher.hasCoffeeIdentity(si) &&
                    ShotCoffeeIdentityMatcher.hasCoffeeIdentity(sj) &&
                    !ShotCoffeeIdentityMatcher.shotsMatchCoffee(si, sj)
                ) {
                    continue
                }
                val gi = si.grindSetting ?: continue
                val gj = sj.grindSetting ?: continue
                if (abs(gj - gi) < minPairDiff - 1e-9) continue

                val di = si.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
                val dj = sj.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
                if (di != null && dj != null && abs(dj - di) > GrindTimeLearner.MAX_DOSE_DIFF_GRAMS + 1e-9) continue

                pairs.add(si to sj)
            }
        }
        return pairs
    }

    fun splitByTemporalSessions(validShots: List<LearnerShot>): List<List<LearnerShot>> {
        val positiveTimed = validShots.filter { it.timestamp > 0L }
        if (positiveTimed.size < 2) return listOf(validShots)
        val sortedByTime = validShots.sortedBy { it.timestamp }
        val sessions = mutableListOf<MutableList<LearnerShot>>()
        for (shot in sortedByTime) {
            val prev = sessions.lastOrNull()?.lastOrNull()
            if (prev == null || (prev.timestamp > 0L && shot.timestamp > 0L && shot.timestamp - prev.timestamp > SESSION_GAP_MS)) {
                sessions.add(mutableListOf(shot))
            } else {
                sessions.last().add(shot)
            }
        }
        return sessions
    }

    fun buildWithinSessionPairs(
        validShots: List<LearnerShot>,
        minPairDiff: Double,
        requireSameCoffeePairs: Boolean
    ): Pair<List<Pair<LearnerShot, LearnerShot>>, Boolean> {
        val sessions = splitByTemporalSessions(validShots)
        if (sessions.size <= 1) {
            return buildEqualWeightPairs(validShots, minPairDiff, requireSameCoffeePairs) to false
        }
        val withinPairs = mutableListOf<Pair<LearnerShot, LearnerShot>>()
        for (session in sessions) {
            if (session.size >= 2) {
                withinPairs.addAll(buildEqualWeightPairs(session, minPairDiff, requireSameCoffeePairs))
            }
        }
        return withinPairs to true
    }

    fun targetSessionHasMultipleGrinds(
        validShots: List<LearnerShot>,
        targetShot: LearnerShot?,
        minPairDiff: Double
    ): Boolean {
        if (targetShot == null) return false
        val sessions = splitByTemporalSessions(validShots)
        if (sessions.size <= 1) return false
        val targetSession = sessions.firstOrNull { session ->
            session.any { it.timestamp == targetShot.timestamp && it.grindSetting == targetShot.grindSetting }
        } ?: sessions.lastOrNull() ?: return false
        return countDistinctGrinds(targetSession.mapNotNull { it.grindSetting }, minPairDiff) >= 2
    }

    fun splitByGrindClusters(validShots: List<LearnerShot>): List<List<LearnerShot>> {
        val sorted = canonicalSortShots(validShots)
        if (sorted.size < 2) return listOf(sorted)
        val clusters = mutableListOf<MutableList<LearnerShot>>()
        for (shot in sorted) {
            val g = shot.grindSetting ?: continue
            val lastCluster = clusters.lastOrNull()
            val lastG = lastCluster?.lastOrNull()?.grindSetting
            if (lastCluster == null || lastG == null || abs(g - lastG) < SUBCLUSTER_GRIND_GAP - 1e-9) {
                if (lastCluster == null) {
                    clusters.add(mutableListOf(shot))
                } else {
                    lastCluster.add(shot)
                }
            } else {
                clusters.add(mutableListOf(shot))
            }
        }
        return clusters
    }
}
