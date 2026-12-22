package com.acf.standalone.v9.engine

enum class V9ThemeMode { DARK, LIGHT }

enum class V9WorkspacePreset(val label: String) {
    DEFAULT("Default"),
    COMPACT("Compact"),
    AUDIO_FOCUS("Audio Focus"),
    COLOR_GRADE("Color Grade")
}

enum class V9ToolbarItem(val id: String, val label: String) {
    SPLIT("split", "Split"),
    TRIM("trim", "Trim"),
    AUDIO("audio", "Audio"),
    TEXT("text", "Text"),
    EFFECTS("effects", "Effects"),
    OVERLAY("overlay", "PIP"),
    ADJUST("adjust", "Adjust"),
    FILTERS("filters", "Filters"),
    CANVAS("canvas", "Canvas"),
    SPEED("speed", "Speed"),
    DELETE("delete", "Delete")
}

enum class V9ShortcutAction(val shortcut: String, val label: String) {
    PLAY_PAUSE("Space", "Play / Pause"),
    SPLIT_AT_PLAYHEAD("Ctrl+B", "Split Clip"),
    UNDO("Ctrl+Z", "Undo"),
    REDO("Ctrl+Y", "Redo"),
    DUPLICATE("Ctrl+D", "Duplicate"),
    DELETE("Delete", "Delete Clip"),
    FULLSCREEN("F", "Full Screen Preview"),
    SEARCH("Ctrl+K", "Search Tools")
}

data class V9TimelinePrefs(
    val trackHeightDp: Int = 52,
    val showWaveform: Boolean = true,
    val snapEnabled: Boolean = true,
    val zoomPercent: Int = 100
)

data class V9WorkspaceState(
    val themeMode: V9ThemeMode = V9ThemeMode.DARK,
    val preset: V9WorkspacePreset = V9WorkspacePreset.DEFAULT,
    val toolbarOrder: List<V9ToolbarItem> = V9ToolbarItem.values().toList(),
    val hiddenToolbarIds: Set<String> = emptySet(),
    val timelinePrefs: V9TimelinePrefs = V9TimelinePrefs(),
    val isFullScreenPreview: Boolean = false,
    val showInspectorPanel: Boolean = false,
    val showPropertiesPanel: Boolean = false,
    val showTooltips: Boolean = true,
    val selectedClipIds: Set<String> = emptySet(),
    val searchQuery: String = ""
) {
    fun visibleToolbarItems(): List<V9ToolbarItem> =
        toolbarOrder.filter { it.id !in hiddenToolbarIds }

    fun toggleToolbarItem(item: V9ToolbarItem): V9WorkspaceState {
        val next = if (item.id in hiddenToolbarIds) hiddenToolbarIds - item.id else hiddenToolbarIds + item.id
        return copy(hiddenToolbarIds = next)
    }

    fun toggleClipSelection(clipId: String, multiSelect: Boolean): V9WorkspaceState {
        val next = if (!multiSelect) {
            setOf(clipId)
        } else if (clipId in selectedClipIds) {
            selectedClipIds - clipId
        } else {
            selectedClipIds + clipId
        }
        return copy(selectedClipIds = next)
    }

    fun clearSelection(): V9WorkspaceState = copy(selectedClipIds = emptySet())

    fun filterTools(query: String): List<V9ToolbarItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return visibleToolbarItems()
        return toolbarOrder.filter {
            it.label.lowercase().contains(q) || it.id.lowercase().contains(q)
        }
    }

    fun applyPreset(target: V9WorkspacePreset): V9WorkspaceState = when (target) {
        V9WorkspacePreset.DEFAULT -> copy(
            preset = target,
            timelinePrefs = V9TimelinePrefs(trackHeightDp = 52, showWaveform = true, snapEnabled = true),
            showInspectorPanel = false,
            showPropertiesPanel = false
        )
        V9WorkspacePreset.COMPACT -> copy(
            preset = target,
            timelinePrefs = V9TimelinePrefs(trackHeightDp = 38, showWaveform = false, snapEnabled = true),
            showInspectorPanel = false,
            showPropertiesPanel = false
        )
        V9WorkspacePreset.AUDIO_FOCUS -> copy(
            preset = target,
            timelinePrefs = V9TimelinePrefs(trackHeightDp = 64, showWaveform = true, snapEnabled = true),
            showInspectorPanel = true,
            showPropertiesPanel = false
        )
        V9WorkspacePreset.COLOR_GRADE -> copy(
            preset = target,
            timelinePrefs = V9TimelinePrefs(trackHeightDp = 42, showWaveform = false, snapEnabled = true),
            showInspectorPanel = false,
            showPropertiesPanel = true
        )
    }
}
