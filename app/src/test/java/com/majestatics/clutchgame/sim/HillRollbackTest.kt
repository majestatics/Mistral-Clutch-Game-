package com.majestatics.clutchgame.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HillRollbackTest {

    /** A continuous 20% uphill profile. */
    private val hill = TerrainProfile(listOf(TerrainSegment(300f, 20f)))

    private fun Simulator.run(seconds: Float, inputs: DriverInputs) {
        repeat((seconds / Simulator.FIXED_DT).toInt()) { step(Simulator.FIXED_DT, inputs) }
    }

    @Test
    fun lightBiteOnSteepHillRollsBackwards() {
        val sim = Simulator(terrain = hill)
        sim.run(
            3f,
            DriverInputs(clutchPedal = 0.5f, throttle = 0f, brake = 0f, gear = Gear.FIRST)
        )
        assertTrue("Car should roll back on a steep hill with light clutch bite", sim.state.speedMps < 0f)
        assertTrue("Car should move behind its start position", sim.state.distanceM < 0f)
        assertTrue("Roll-back distance should be tracked", sim.state.maxRollbackM > 0.1f)
        assertFalse("Light bite with idle governor should not stall the engine", sim.state.engineStalled)
    }

    @Test
    fun firmBiteWithThrottlePullsAwayUphill() {
        val sim = Simulator(terrain = hill)
        sim.run(
            3f,
            DriverInputs(clutchPedal = 0.3f, throttle = 0.8f, brake = 0f, gear = Gear.FIRST)
        )
        assertTrue("Car should move forward with enough throttle", sim.state.speedMps > 0f)
        assertTrue(sim.state.distanceM > 0f)
        assertFalse(sim.state.engineStalled)
    }

    @Test
    fun brakeHoldsCarOnHillWithoutStalling() {
        val sim = Simulator(terrain = hill)
        sim.run(
            2f,
            DriverInputs(clutchPedal = 0.5f, throttle = 0f, brake = 1f, gear = Gear.FIRST)
        )
        assertEquals(0f, sim.state.speedMps, 0.001f)
        assertEquals(0f, sim.state.distanceM, 0.001f)
        assertFalse(sim.state.engineStalled)
    }

    @Test
    fun flatRoadPullAwayWithBitePoint() {
        val sim = Simulator(terrain = TerrainProfile.flat(500f))
        sim.run(
            3f,
            DriverInputs(clutchPedal = 0.3f, throttle = 0.8f, brake = 0f, gear = Gear.FIRST)
        )
        assertTrue(sim.state.distanceM > 0f)
        assertFalse(sim.state.engineStalled)
    }

    @Test
    fun fixedTimestepAccumulatorMatchesDirectStepping() {
        val direct = Simulator(terrain = TerrainProfile.flat(500f))
        val accumulated = Simulator(terrain = TerrainProfile.flat(500f))
        val inputs = DriverInputs(clutchPedal = 0.3f, throttle = 0.8f, gear = Gear.FIRST)
        repeat(60) { direct.step(Simulator.FIXED_DT, inputs) }
        repeat(60) { accumulated.advance(Simulator.FIXED_DT, inputs) }
        assertEquals(direct.state.distanceM, accumulated.state.distanceM, 0.001f)
        assertEquals(direct.state.engineRpm, accumulated.state.engineRpm, 0.001f)
    }
}
