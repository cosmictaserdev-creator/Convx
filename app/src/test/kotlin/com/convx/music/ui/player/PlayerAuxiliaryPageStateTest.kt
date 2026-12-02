package com.convx.music.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerAuxiliaryPageStateTest {
    @Test
    fun returningToCoverRetainsTheOutgoingPane() {
        val pages = PlayerAuxiliaryPageState()
        assertFalse(pages.showing)
        pages.value = PlayerInternalState.LYRICS
        assertTrue(pages.showing)
        pages.value = PlayerInternalState.COVER
        assertFalse(pages.showing)
        assertEquals(PlayerInternalState.LYRICS, pages.value)
    }

    @Test
    fun reopeningDuringExitSelectsTheRequestedPane() {
        val pages = PlayerAuxiliaryPageState()
        pages.value = PlayerInternalState.QUEUE
        pages.value = PlayerInternalState.COVER
        pages.value = PlayerInternalState.LYRICS
        assertTrue(pages.showing)
        assertEquals(PlayerInternalState.LYRICS, pages.value)
    }

    @Test
    fun switchingBetweenPanesKeepsThePlayerOpen() {
        val pages = PlayerAuxiliaryPageState()
        pages.value = PlayerInternalState.LYRICS
        pages.value = PlayerInternalState.QUEUE
        assertTrue(pages.showing)
        assertEquals(PlayerInternalState.QUEUE, pages.value)
    }

    @Test
    fun tappingTheActiveTabReturnsToTheCoverAndTappingAgainOpensIt() {
        val pages = PlayerAuxiliaryPageState()

        pages.toggle(PlayerInternalState.LYRICS)
        assertTrue(pages.showing)
        pages.toggle(PlayerInternalState.QUEUE)
        assertTrue(pages.showing)
        assertEquals(PlayerInternalState.QUEUE, pages.value)
        pages.toggle(PlayerInternalState.QUEUE)
        assertFalse(pages.showing)
        pages.toggle(PlayerInternalState.QUEUE)
        assertTrue(pages.showing)
        assertEquals(PlayerInternalState.QUEUE, pages.value)
    }
}
