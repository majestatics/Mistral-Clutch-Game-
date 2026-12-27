package com.majestatics.clutchgame.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GearboxTest {

    @Test
    fun selectorOrderIsReverseNeutralThenOneToSix() {
        assertEquals(
            listOf("R", "N", "1", "2", "3", "4", "5", "6"),
            Gear.selectors.map { it.label }
        )
    }

    @Test
    fun forwardRatiosDescendFromFirstToSixth() {
        val forward = listOf(
            Gear.FIRST, Gear.SECOND, Gear.THIRD, Gear.FOURTH, Gear.FIFTH, Gear.SIXTH
        )
        for (i in 0 until forward.lastIndex) {
            assertTrue(
                "Gear ${forward[i].label} should have a higher ratio than ${forward[i + 1].label}",
                forward[i].ratio > forward[i + 1].ratio
            )
        }
        assertTrue(Gear.SIXTH.ratio > 0f)
    }

    @Test
    fun neutralHasZeroRatioAndReverseIsNegative() {
        assertEquals(0f, Gear.NEUTRAL.ratio, 0f)
        assertTrue(Gear.REVERSE.ratio < 0f)
        assertTrue(Gear.FIRST.isForward)
        assertTrue(Gear.REVERSE.isReverse)
        assertTrue(Gear.NEUTRAL.isNeutral)
    }

    @Test
    fun fromLabelResolvesAllGears() {
        for (gear in Gear.entries) {
            assertEquals(gear, Gear.fromLabel(gear.label))
        }
    }
}
