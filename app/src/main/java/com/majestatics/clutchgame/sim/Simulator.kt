package com.majestatics.clutchgame.sim

import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin vehicle simulation: longitudinal dynamics on a slope profile, a manual
 * gearbox with a slipping clutch, engine rpm dynamics and stall behaviour.
 *
 * The simulation advances in fixed [FIXED_DT] steps; [advance] accumulates variable
 * frame times so gameplay is frame-rate independent. No Android dependencies.
 *
 * Sign conventions:
 * - [VehicleState.distanceM] / [VehicleState.speedMps] are positive forward.
 * - Clutch torque is positive when the engine drives the wheels.
 * - On a positive (uphill) gradient, gravity opposes forward motion.
 */
class Simulator @JvmOverloads constructor(
    val spec: VehicleSpec = VehicleSpec(),
    val terrain: TerrainProfile,
    startDistanceM: Float = 0f
) {

    companion object {
        const val FIXED_DT: Float = 1f / 60f
        private const val TWO_PI = 2f * Math.PI.toFloat()
        private const val RPM_PER_RAD_PER_S = 60f / TWO_PI
        /** Nm of clutch torque per rpm of clutch slip while the clutch is slipping. */
        private const val CLUTCH_SLIP_GAIN = 0.05f
        /** Roll-back is tracked whenever the car is nearly stationary. */
        private const val SLOW_SPEED_MPS = 0.15f
    }

    var state: VehicleState = VehicleState(
        distanceM = startDistanceM,
        engineRpm = spec.idleRpm,
        gear = Gear.NEUTRAL
    )

    private var lastSlowDistanceM = startDistanceM
    private var accumulator = 0f

    /** Accumulates frame time and runs fixed simulation steps. */
    fun advance(frameDtSeconds: Float, inputs: DriverInputs) {
        accumulator += frameDtSeconds.coerceIn(0f, 0.25f)
        while (accumulator >= FIXED_DT) {
            step(FIXED_DT, inputs)
            accumulator -= FIXED_DT
        }
    }

    /** Starter motor: cranks a stalled engine back to life. */
    fun restartEngine() {
        if (!state.engineStalled) return
        state = state.copy(engineStalled = false, engineRpm = spec.idleRpm * 1.3f)
    }

    /**
     * Requests a gear change. Shifting is only possible with the clutch fully pressed
     * (pedal at/above [VehicleSpec.clutchBiteEnd]); shifting with the clutch released
     * stalls the engine and is rejected. Returns true when the gear was changed.
     */
    fun shiftGear(gear: Gear, clutchPedal: Float): Boolean {
        if (gear == state.gear) return true
        val clutchPressed = clutchPedal.coerceIn(0f, 1f) >= spec.clutchBiteEnd
        if (!clutchPressed && !state.engineStalled) {
            state = state.copy(engineStalled = true)
            return false
        }
        state = state.copy(gear = gear)
        return true
    }

    private fun signOf(x: Float): Float = if (x < 0f) -1f else 1f

    /** Runs exactly one fixed simulation step. Exposed for unit tests. */
    fun step(dt: Float, inputs: DriverInputs) {
        val throttle = inputs.throttle.coerceIn(0f, 1f)
        val brake = inputs.brake.coerceIn(0f, 1f)
        val ratio = inputs.gear.ratio
        val engagement = spec.clutchEngagement(inputs.clutchPedal.coerceIn(0f, 1f))
        val capacity = spec.maxClutchTorqueNm * engagement
        val v = state.speedMps

        val wheelRpmEquivalent =
            (v / spec.wheelRadiusM) * ratio * spec.finalDriveRatio * RPM_PER_RAD_PER_S
        val clutchConnected = ratio != 0f && engagement > 0f

        var clutchTorque = 0f

        if (state.engineStalled) {
            // A stalled engine freewheels down to rest and transmits no torque.
            val rpm = (state.engineRpm - 400f * dt).coerceAtLeast(0f)
            state = state.copy(engineRpm = rpm, clutchEngagement = engagement, gear = inputs.gear)
        } else {
            val locked = clutchConnected && engagement >= 0.999f
            val engineTorque: Float
            if (locked) {
                // Clutch fully locked: engine speed is kinematically tied to the wheels.
                val rpm = wheelRpmEquivalent.coerceIn(0f, spec.maxRpm * 1.15f)
                engineTorque = if (wheelRpmEquivalent > spec.maxRpm) {
                    0f // rev limiter
                } else {
                    spec.torqueCurve(rpm) * throttle - spec.engineFrictionTorqueNm +
                        spec.idleBoostTorqueNm(rpm, throttle)
                }
                clutchTorque = engineTorque.coerceIn(-capacity, capacity)
                state = state.copy(engineRpm = rpm)
            } else {
                engineTorque = spec.torqueCurve(state.engineRpm) * throttle -
                    spec.engineFrictionTorqueNm + spec.idleBoostTorqueNm(state.engineRpm, throttle)
                val limitedTorque = if (state.engineRpm >= spec.maxRpm && throttle > 0f) {
                    minOf(engineTorque, 0f) // rev limiter
                } else {
                    engineTorque
                }
                clutchTorque = if (clutchConnected) {
                    ((state.engineRpm - wheelRpmEquivalent) * CLUTCH_SLIP_GAIN)
                        .coerceIn(-capacity, capacity)
                } else {
                    0f
                }
                val rpm = (state.engineRpm +
                    (limitedTorque - clutchTorque) * dt / spec.engineInertiaKgM2 *
                    RPM_PER_RAD_PER_S)
                    .coerceIn(0f, spec.maxRpm * 1.2f)
                state = state.copy(engineRpm = rpm)
            }

            if (clutchConnected && state.engineRpm < spec.stallRpm) {
                // Lugging the engine below its stall threshold while the clutch is connected.
                state = state.copy(engineStalled = true)
                clutchTorque = 0f
            }
        }

        // Longitudinal vehicle dynamics on the current gradient.
        val theta = atan(terrain.gradientAt(state.distanceM))
        val weight = spec.massKg * spec.gravity
        val normalForce = weight * cos(theta)
        val gravityForce = weight * sin(theta)
        val rollingForce = spec.rollingResistanceCoeff * normalForce
        val dragForce = spec.aeroDragCoeff * v * kotlin.math.abs(v)
        val brakeForce = brake * spec.maxBrakeForceN

        // Clutch slip: torque is being transferred while the clutch is not fully locked.
        val clutchSlipping = clutchConnected && !state.engineStalled &&
            engagement < 0.999f && kotlin.math.abs(clutchTorque) > 0.5f

        // Tyre traction limit: demanding more force than the tyres can transmit
        // (too much throttle in a low gear, or dumping the clutch) causes wheelspin.
        val demandedDriveForce = clutchTorque * ratio * spec.finalDriveRatio / spec.wheelRadiusM
        val maxTractionForce = spec.tireGripCoeff * normalForce
        val wheelSlip = kotlin.math.abs(demandedDriveForce) > maxTractionForce &&
            kotlin.math.abs(demandedDriveForce) > 1f
        val driveForce = if (wheelSlip) {
            val excessRatio = (kotlin.math.abs(demandedDriveForce) - maxTractionForce) / maxTractionForce
            // Wheelspin makes the engine rev freely instead of accelerating the car.
            if (!state.engineStalled) {
                state = state.copy(
                    engineRpm = (state.engineRpm + excessRatio * 600f * dt)
                        .coerceAtMost(spec.maxRpm * 1.2f)
                )
            }
            signOf(demandedDriveForce) * maxTractionForce
        } else {
            demandedDriveForce
        }

        // Unified longitudinal model: rolling resistance and brakes always oppose the
        // direction of (attempted) motion; at near standstill they can hold the car
        // statically when the remaining force is too weak to overcome them.
        val withoutResistance = driveForce - gravityForce - dragForce
        val resistance = rollingForce + brakeForce
        val moving = kotlin.math.abs(v) > 0.05f
        val newSpeed: Float
        if (!moving && kotlin.math.abs(withoutResistance) <= resistance) {
            newSpeed = 0f
        } else {
            val direction = if (moving) signOf(v) else signOf(withoutResistance)
            val total = withoutResistance - direction * resistance
            val candidate = v + total / spec.massKg * dt
            newSpeed = if (moving && signOf(candidate) != signOf(v)) 0f else candidate
        }

        val newDistance = state.distanceM + (v + newSpeed) * 0.5f * dt
        var lastSlow = lastSlowDistanceM
        var maxRollback = state.maxRollbackM
        if (kotlin.math.abs(newSpeed) < SLOW_SPEED_MPS) lastSlow = newDistance
        if (newDistance < lastSlow) {
            maxRollback = maxOf(maxRollback, lastSlow - newDistance)
        }
        lastSlowDistanceM = lastSlow

        state = state.copy(
            distanceM = newDistance,
            speedMps = newSpeed,
            gear = inputs.gear,
            clutchEngagement = engagement,
            clutchTorqueNm = clutchTorque,
            wheelForceN = driveForce,
            maxRollbackM = maxRollback,
            wheelSlip = wheelSlip,
            clutchSlipping = clutchSlipping
        )
    }
}
