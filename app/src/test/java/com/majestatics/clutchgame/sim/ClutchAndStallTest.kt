package com.majestatics.clutchgame.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClutchAndStallTest {

    private val spec = VehicleSpec()

    private fun Simulator.run(seconds: Float, inputs: DriverInputs) {
        repeat((seconds / Simulator.FIXED_DT).toInt()) { step(Simulator.FIXED_DT, inputs) }
    }

    @Test
    fun clutchEngagementBoundsAtBiteZoneEdges() {
        assertEquals(1f, spec.clutchEngagement(0f), 0.001f)
        assertEquals(1f, spec.clutchEngagement(spec.clutchBiteStart), 0.001f)
        assertEquals(0f, spec.clutchEngagement(spec.clutchBiteEnd), 0.001f)
        assertEquals(0f, spec.clutchEngagement(1f), 0.001f)
    }

    @Test
    fun clutchEngagementIsHalfWaySquaredInsideBiteZone() {
        val midPedal = (spec.clutchBiteStart + spec.clutchBiteEnd) / 2f
        assertEquals(0.25f, spec.clutchEngagement(midPedal), 0.001f)
    }

    @Test
    fun clutchEngagementDecreasesAsPedalIsPressed() {
        var previous = Float.MAX_VALUE
        for (i in 0..20) {
            val pedal = i / 20f
            val engagement = spec.clutchEngagement(pedal)
            assertTrue(engagement <= previous)
            previous = engagement
        }
    }

    @Test
    fun pressedClutchInGearLetsEngineRevsWithoutMoving() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.run(
            2f,
            DriverInputs(clutchPedal = 1f, throttle = 1f, brake = 0f, gear = Gear.FIRST)
        )
        assertEquals(0f, sim.state.speedMps, 0.01f)
        assertEquals(0f, sim.state.distanceM, 0.01f)
        assertTrue("Engine should rev with the clutch pressed", sim.state.engineRpm > spec.idleRpm)
        assertFalse(sim.state.engineStalled)
    }

    @Test
    fun neutralThrottleRevsEngineWithoutDriveForce() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.run(2f, DriverInputs(clutchPedal = 0f, throttle = 1f, gear = Gear.NEUTRAL))
        assertEquals(0f, sim.state.speedMps, 0.01f)
        assertEquals(0f, sim.state.wheelForceN, 0.01f)
        assertTrue(sim.state.engineRpm > spec.idleRpm)
    }

    @Test
    fun releasingClutchAtStandstillInGearStallsEngine() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.step(
            Simulator.FIXED_DT,
            DriverInputs(clutchPedal = 0f, throttle = 0f, brake = 1f, gear = Gear.FIRST)
        )
        assertTrue("Engine should stall when the locked clutch drags rpm to zero", sim.state.engineStalled)
        assertEquals(0f, sim.state.wheelForceN, 0.001f)
    }

    @Test
    fun idlingInNeutralDoesNotStall() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.run(2f, DriverInputs(clutchPedal = 0f, throttle = 0f, gear = Gear.NEUTRAL))
        assertFalse(sim.state.engineStalled)
        assertEquals(spec.idleRpm, sim.state.engineRpm, 30f)
    }

    @Test
    fun lockedClutchTiesEngineRpmToWheelSpeedThroughGearRatio() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.state = sim.state.copy(speedMps = 10f, gear = Gear.FIRST)
        sim.step(Simulator.FIXED_DT, DriverInputs(clutchPedal = 0f, throttle = 0.5f, gear = Gear.FIRST))
        val expectedRpm = (10f / spec.wheelRadiusM) * Gear.FIRST.ratio *
            spec.finalDriveRatio * 60f / (2f * Math.PI.toFloat())
        assertEquals(expectedRpm, sim.state.engineRpm, 0.5f)
        assertFalse(sim.state.engineStalled)
    }

    @Test
    fun restartEngineCranksStalledEngineBackToLife() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.step(
            Simulator.FIXED_DT,
            DriverInputs(clutchPedal = 0f, throttle = 0f, brake = 1f, gear = Gear.FIRST)
        )
        assertTrue(sim.state.engineStalled)
        sim.restartEngine()
        assertFalse(sim.state.engineStalled)
        assertTrue(sim.state.engineRpm > spec.stallRpm)
    }
}
