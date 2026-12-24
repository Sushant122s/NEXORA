package com.acf.standalone.v9.engine

data class CapCutItem(
    val id: String,
    val label: String,
    val category: String,
    val group: String
)

object NexoraV9CapCutCatalog {
    val animCategoriesInOut = listOf("Trending", "Basic")
    val animCategoriesCombo = listOf("Trending", "Basic")
    val videoFxCategories = listOf("Trending", "Basic")
    val bodyFxCategories = listOf("Trending", "Basic")
    val styleFxCategories = listOf("Trending", "Basic")

    val animations: List<CapCutItem> = emptyList()
    val effects: List<CapCutItem> = emptyList()

    fun animationsFor(group: String, category: String): List<CapCutItem> = emptyList()
    fun effectsFor(group: String, category: String): List<CapCutItem> = emptyList()
}
