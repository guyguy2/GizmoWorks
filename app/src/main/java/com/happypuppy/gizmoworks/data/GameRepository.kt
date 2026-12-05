package com.happypuppy.gizmoworks.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.gizmoworks.sim.ContraptionSaveCodec
import com.happypuppy.gizmoworks.sim.PersistedProgress
import com.happypuppy.gizmoworks.sim.PlayerSettings
import com.happypuppy.gizmoworks.sim.SandboxSlot
import com.happypuppy.gizmoworks.sim.WorkshopBlueprint

/**
 * Corruption-safe local Preferences persistence backed by ContraptionSaveCodec.
 */
class GameRepository {
    private val prefs: Preferences by lazy {
        Gdx.app.getPreferences(PREFS_NAME)
    }

    fun loadProgress(): PersistedProgress =
        try {
            val raw = prefs.getString(KEY_SAVE_DATA, "")
            ContraptionSaveCodec.decode(raw)
        } catch (_: Exception) {
            PersistedProgress()
        }

    fun saveProgress(progress: PersistedProgress) {
        try {
            prefs.putString(KEY_SAVE_DATA, ContraptionSaveCodec.encode(progress))
            prefs.flush()
        } catch (_: Exception) {
            // Ignore write errors gracefully
        }
    }

    fun saveSettings(current: PersistedProgress, settings: PlayerSettings): PersistedProgress {
        val updated = current.copy(settings = settings)
        saveProgress(updated)
        return updated
    }

    fun saveSandboxSlot(
        current: PersistedProgress,
        slotIndex: Int,
        name: String,
        blueprint: WorkshopBlueprint,
    ): PersistedProgress {
        val slots = current.sandboxSlots.toMutableList()
        if (slotIndex in slots.indices) {
            slots[slotIndex] = SandboxSlot(
                index = slotIndex,
                name = name.ifBlank { "Workshop Slot ${slotIndex + 1}" },
                hasData = true,
                blueprint = blueprint,
            )
        }
        val updated = current.copy(sandboxSlots = slots)
        saveProgress(updated)
        return updated
    }

    fun resetCampaignProgress(current: PersistedProgress): PersistedProgress {
        val updated = current.copy(records = emptyMap())
        saveProgress(updated)
        return updated
    }

    companion object {
        private const val PREFS_NAME = "gizmo_works_prefs"
        private const val KEY_SAVE_DATA = "save_v1"
    }
}
