package com.majestatics.clutchgame.sim

/** Driver inputs for one simulation step. All pedal values are in [0, 1]. */
data class DriverInputs(
    /** Clutch pedal: 0 = released (locked), 1 = pressed (open). */
    val clutchPedal: Float = 1f,
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val gear: Gear = Gear.NEUTRAL
)

/** Mutable telemetry produced by the [Simulator]. */
data class VehicleState(
    /** Position along the terrain in meters; negative values mean roll-back before the start. */
    val distanceM: Float = 0f,
    val speedMps: Float = 0f,
    val engineRpm: Float = 900f,
    val engineStalled: Boolean = false,
    val gear: Gear = Gear.NEUTRAL,
    /** Current clutch engagement in [0, 1] (0 = open, 1 = locked). */
    val clutchEngagement: Float = 0f,
    val clutchTorqueNm: Float = 0f,
    val wheelForceN: Float = 0f,
    /** Deepest roll-back measured from the last near-standstill position. */
    val maxRollbackM: Float = 0f,
    /** True when demanded drive force exceeds tyre grip (wheelspin). */
    val wheelSlip: Boolean = false,
    /** True while the clutch is connected but slipping (bite-point torque transfer). */
    val clutchSlipping: Boolean = false
) {
    val speedKmh: Float get() = speedMps * 3.6f
}
