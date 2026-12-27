package com.majestatics.clutchgame.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GearShiftTest {

    private fun newSimulator() = Simulator(terrain = TerrainProfile.flat(500f))

    @Test
    fun shiftWithClutchFullyPressedChangesGear() {
        val sim = newSimulator()
        val changed = sim.shiftGear(Gear.FIRST, clutchPedal = 1f)
        assertTrue(changed)
        assertEquals(Gear.FIRST, sim.state.gear)
        assertFalse(sim.state.engineStalled)
    }

    @Test
    fun shiftWithoutClutchStallsEngineAndKeepsGear() {
        val sim = newSimulator()
        val changed = sim.shiftGear(Gear.FIRST, clutchPedal = 0f)
        assertFalse(changed)
        assertTrue("Shifting with the clutch released must stall the engine", sim.state.engineStalled)
        assertEquals(Gear.NEUTRAL, sim.state.gear)
    }

    @Test
    fun shiftAtBitePointWithoutFullPressAlsoStalls() {
        val sim = newSimulator()
        val spec = VehicleSpec()
        val changed = sim.shiftGear(Gear.FIRST, clutchPedal = spec.clutchBiteEnd - 0.01f)
        assertFalse(changed)
        assertTrue(sim.state.engineStalled)
    }

    @Test
    fun shiftingWhileAlreadyStalledIsAllowed() {
        val sim = newSimulator()
        sim.state = sim.state.copy(engineStalled = true)
        assertTrue(sim.shiftGear(Gear.SECOND, clutchPedal = 0f))
        assertEquals(Gear.SECOND, sim.state.gear)
    }
}
