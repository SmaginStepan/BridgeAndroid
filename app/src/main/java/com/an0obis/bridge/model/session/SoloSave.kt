package com.an0obis.bridge.model.session

import com.an0obis.bridge.model.BridgeStorage
import com.an0obis.bridge.model.sayc.SystemConfig
import kotlinx.serialization.Serializable

/**
 * The solo session in progress, saved after every move so that leaving the table (Back, closing
 * the app) never loses it: the next Solo play continues the same board where it was left.
 */
@Serializable
data class SoloSave(
    /** The session's random seed: deals and bots come from it. */
    val seed: String,
    /** The systems of the session (kept, so a later change in the settings does not alter it). */
    val ns: SystemConfig,
    val ew: SystemConfig,
    /** The board being played, 1..16. */
    val board: Int,
    /** The calls and cards of that board so far, as [Seasons.encode] texts. */
    val moves: List<String> = emptyList(),
    /** The finished boards of the session (deal = board number). */
    val records: List<SeasonBoard> = emptyList(),
    /** The session's result has been queued for Top players. */
    val posted: Boolean = false
) {
    /** All 16 boards are finished: there is nothing to continue. */
    val finished: Boolean get() = records.size >= SESSION_SIZE

    companion object {
        const val SESSION_SIZE = 16
    }
}

object SoloSaves {
    private const val FILE = "solo.json"
    private val lock = Any()

    /** The saved session, or null if there is none or the file is unreadable. */
    fun load(): SoloSave? = synchronized(lock) {
        try {
            BridgeStorage.readText(FILE)?.let { BridgeStorage.json.decodeFromString(SoloSave.serializer(), it) }
        } catch (e: Exception) {
            null
        }
    }

    /** The session that can be continued: saved, valid and not finished. */
    fun resumable(): SoloSave? = load()?.takeIf { !it.finished && it.board in 1..SoloSave.SESSION_SIZE }

    fun save(save: SoloSave) = synchronized(lock) {
        // written aside and renamed, so a crash mid-write never leaves half a file
        val text = BridgeStorage.json.encodeToString(SoloSave.serializer(), save)
        val tmp = java.io.File(BridgeStorage.dir, "$FILE.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(java.io.File(BridgeStorage.dir, FILE))) BridgeStorage.writeText(FILE, text)
    }

    fun clear() = synchronized(lock) { BridgeStorage.delete(FILE) }
}
