package com.majestatics.clutchgame.sim

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WheelSlipTest {

    private val spec = VehicleSpec()

    @Test
    fun wheelSlipWhenFullThrottleAtPeakTorqueInFirstGear() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        // Speed that puts the engine at its peak-torque rpm in first gear.
        sim.state = sim.state.copy(speedMps = 4.24f, gear = Gear.FIRST)
        sim.step(
            Simulator.FIXED_DT,
            DriverInputs(clutchPedal = 0f, throttle = 1f, gear = Gear.FIRST)
        )
        assertTrue("Full throttle in first gear should exceed tyre grip", sim.state.wheelSlip)
        val maxTraction = spec.tireGripCoeff * spec.massKg * spec.gravity
        assertTrue("Wheel force must be capped by traction", sim.state.wheelForceN <= maxTraction + 1f)
    }

    @Test
    fun noWheelSlipWithGentleThrottle() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.state = sim.state.copy(speedMps = 4.24f, gear = Gear.FIRST)
        sim.step(
            Simulator.FIXED_DT,
            DriverInputs(clutchPedal = 0f, throttle = 0.2f, gear = Gear.FIRST)
        )
        assertFalse(sim.state.wheelSlip)
    }

    @Test
    fun clutchSlippingDuringBitePointLaunch() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        repeat(30) {
            sim.step(
                Simulator.FIXED_DT,
                DriverInputs(clutchPedal = 0.4f, throttle = 0.8f, gear = Gear.FIRST)
            )
        }
        assertTrue("Clutch should be slipping while slipping through the bite point", sim.state.clutchSlipping)
    }

    @Test
    fun noClutchSlipWhenFullyLocked() {
        val sim = Simulator(spec = spec, terrain = TerrainProfile.flat(500f))
        sim.state = sim.state.copy(speedMps = 10f, gear = Gear.FIRST)
        sim.step(
            Simulator.FIXED_DT,
            DriverInputs(clutchPedal = 0f, throttle = 0.5f, gear = Gear.FIRST)
        )
        assertFalse(sim.state.clutchSlipping)
    }
}
