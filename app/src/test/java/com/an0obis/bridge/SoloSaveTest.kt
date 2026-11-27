package com.an0obis.bridge

import com.an0obis.bridge.model.BoardGame
import com.an0obis.bridge.model.BridgeStorage
import com.an0obis.bridge.model.Deck
import com.an0obis.bridge.model.Phase
import com.an0obis.bridge.model.SeasonRandom
import com.an0obis.bridge.model.sayc.SystemConfig
import com.an0obis.bridge.model.session.SeasonBoard
import com.an0obis.bridge.model.session.Seasons
import com.an0obis.bridge.model.session.SoloSave
import com.an0obis.bridge.model.session.SoloSaves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.nio.file.Files

class SoloSaveTest {

    @Before
    fun setUp() {
        BridgeStorage.init(Files.createTempDirectory("solo").toFile())
    }

    @Test
    fun aSavedSessionComesBackUnchanged() {
        val save = SoloSave(
            seed = "abc123", ns = SystemConfig.ACOL, ew = SystemConfig.PRECISION, board = 3,
            moves = listOf("B11", "P", "B14"),
            records = listOf(SeasonBoard(1, 4, 3, 0, 0, 10, 420, 75.0), SeasonBoard(2, percent = 40.0)),
            posted = false
        )
        SoloSaves.save(save)
        assertEquals(save, SoloSaves.resumable())
        SoloSaves.clear()
        assertNull(SoloSaves.resumable())
    }

    @Test
    fun aFinishedSessionIsNotContinued() {
        SoloSaves.save(SoloSave("s", SystemConfig.SAYC, SystemConfig.SAYC, 16, records = List(16) { SeasonBoard(it + 1) }))
        assertNull(SoloSaves.resumable())
    }

    @Test
    fun aBrokenFileIsIgnored() {
        BridgeStorage.writeText("solo.json", "{not json")
        assertNull(SoloSaves.resumable())
    }

    /** The saved moves rebuild the very same position, as Solo play does when it continues a board. */
    @Test
    fun savedMovesReplayToTheSamePosition() {
        val hands = Deck.deal(SeasonRandom.forPurpose("seed", "deal", 1))
        val game = BoardGame(1, hands)
        val moves = mutableListOf<String>()
        while (game.phase != Phase.DONE && moves.size < 30) {
            val move: Any = if (game.phase == Phase.AUCTION) {
                val legal = game.auction.legalCalls()
                // open once, then pass, so the play starts
                if (moves.isEmpty()) legal.first { it !is com.an0obis.bridge.model.Call.Pass } else com.an0obis.bridge.model.Call.Pass
            } else game.view().legalCards.first()
            when (move) {
                is com.an0obis.bridge.model.Call -> game.call(move)
                is com.an0obis.bridge.model.Card -> game.playCard(move)
            }
            moves += Seasons.encode(move)
        }
        val again = BoardGame(1, hands)
        Seasons.replay(again, moves, 2)
        assertEquals(game.phase, again.phase)
        assertEquals(game.auction.calls, again.auction.calls)
        for (seat in 0..3) assertEquals(game.play!!.cardsOf(seat), again.play!!.cardsOf(seat))
    }
}
