package com.acf.standalone.v9.engine

/**
 * Pure-JVM Catalog Integrity Validator (TASK-0009 §8.5).
 * Audits real animation, effect, and transition catalogs without inflating counts.
 */
data class CatalogIntegrityReport(
    val catalogName: String,
    val totalEntries: Int,
    val uniqueIds: Int,
    val uniqueLabels: Int,
    val duplicateIds: List<String>,
    val duplicateLabels: List<String>,
    val blankCategories: Int,
    val targetMinimum: Int
) {
    val meetsTarget: Boolean get() = uniqueIds >= targetMinimum && duplicateIds.isEmpty() && blankCategories == 0
    val remainingToTarget: Int get() = (targetMinimum - uniqueIds).coerceAtLeast(0)
}

object NexoraCatalogValidator {
    const val TARGET_MINIMUM = 150

    fun validateAnimations(): CatalogIntegrityReport {
        val items = NexoraV9AnimAndFxCatalog.ALL_ANIMATIONS
        return buildReport(
            name = "Animations",
            entries = items.map { Triple(it.id, it.label, it.mode) }
        )
    }

    fun validateEffects(): CatalogIntegrityReport {
        val items = NexoraV9AnimAndFxCatalog.ALL_FX
        return buildReport(
            name = "Effects",
            entries = items.map { Triple(it.id, it.label, it.category) }
        )
    }

    fun validateTransitions(): CatalogIntegrityReport {
        val items = NexoraV9TransitionCatalog.ALL_PRESETS
        return buildReport(
            name = "Transitions",
            entries = items.map { Triple(it.id, it.name, it.category) }
        )
    }

    private fun buildReport(name: String, entries: List<Triple<String, String, String>>): CatalogIntegrityReport {
        val idCounts = entries.groupingBy { it.first }.eachCount()
        val labelCounts = entries.groupingBy { it.second }.eachCount()
        return CatalogIntegrityReport(
            catalogName = name,
            totalEntries = entries.size,
            uniqueIds = idCounts.size,
            uniqueLabels = labelCounts.size,
            duplicateIds = idCounts.filterValues { it > 1 }.keys.sorted(),
            duplicateLabels = labelCounts.filterValues { it > 1 }.keys.sorted(),
            blankCategories = entries.count { it.third.isBlank() },
            targetMinimum = TARGET_MINIMUM
        )
    }
}
