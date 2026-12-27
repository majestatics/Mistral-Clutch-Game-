package com.majestatics.clutchgame.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelEvaluatorTest {

    private fun flatLevel(
        stopSigns: List<StopSign> = emptyList(),
        lights: List<TrafficLight> = emptyList()
    ) = LevelDefinition(
        id = "test",
        name = "Test",
        brief = "",
        terrain = TerrainProfile.flat(300f),
        stopSigns = stopSigns,
        trafficLights = lights
    )

    @Test
    fun speedingAboveLimitRecordsViolation() {
        val evaluator = LevelEvaluator(flatLevel())
        evaluator.update(VehicleState(distanceM = 10f, speedMps = 20f), Simulator.FIXED_DT)
        assertTrue(evaluator.violations.any { it.contains("Speeding") })
        assertTrue(evaluator.speedingSeconds > 0f)
    }

    @Test
    fun legalSpeedRecordsNoViolation() {
        val evaluator = LevelEvaluator(flatLevel())
        evaluator.update(VehicleState(distanceM = 10f, speedMps = 10f), Simulator.FIXED_DT)
        assertTrue(evaluator.violations.isEmpty())
    }

    @Test
    fun crossingRedLightFailsLevel() {
        val level = flatLevel(lights = listOf(TrafficLight(lineM = 100f, redSeconds = 10f, cycleSeconds = 20f)))
        val evaluator = LevelEvaluator(level)
        evaluator.update(VehicleState(distanceM = 99f, speedMps = 5f), Simulator.FIXED_DT)
        evaluator.update(VehicleState(distanceM = 101f, speedMps = 5f), Simulator.FIXED_DT)
        assertTrue(evaluator.failed)
        assertEquals("Ran a red light", evaluator.failReason)
        assertTrue(evaluator.violations.any { it.contains("red light") })
    }

    @Test
    fun crossingGreenLightIsLegal() {
        val level = flatLevel(
            lights = listOf(
                TrafficLight(lineM = 100f, redSeconds = 5f, cycleSeconds = 20f, offsetSeconds = 10f)
            )
        )
        val evaluator = LevelEvaluator(level)
        evaluator.update(VehicleState(distanceM = 99f, speedMps = 5f), Simulator.FIXED_DT)
        evaluator.update(VehicleState(distanceM = 101f, speedMps = 5f), Simulator.FIXED_DT)
        assertFalse(evaluator.failed)
        assertTrue(evaluator.violations.isEmpty())
    }

    @Test
    fun crossingStopSignWithoutStoppingIsViolation() {
        val evaluator = LevelEvaluator(flatLevel(stopSigns = listOf(StopSign(100f))))
        evaluator.update(VehicleState(distanceM = 99f, speedMps = 5f), Simulator.FIXED_DT)
        evaluator.update(VehicleState(distanceM = 101f, speedMps = 5f), Simulator.FIXED_DT)
        assertTrue(evaluator.violations.any { it.contains("stop sign") })
    }

    @Test
    fun stoppingAtSignThenCrossingIsLegal() {
        val evaluator = LevelEvaluator(flatLevel(stopSigns = listOf(StopSign(100f))))
        evaluator.update(VehicleState(distanceM = 98f, speedMps = 0f), Simulator.FIXED_DT)
        evaluator.update(VehicleState(distanceM = 99f, speedMps = 0f), Simulator.FIXED_DT)
        evaluator.update(VehicleState(distanceM = 101f, speedMps = 2f), Simulator.FIXED_DT)
        assertTrue(evaluator.violations.isEmpty())
    }

    @Test
    fun cleanRunToEndEarnsThreeStars() {
        val evaluator = LevelEvaluator(flatLevel())
        evaluator.update(VehicleState(distanceM = 299.6f, speedMps = 5f), Simulator.FIXED_DT)
        assertTrue(evaluator.finished)
        assertFalse(evaluator.failed)
        assertEquals(3, evaluator.stars)
    }

    @Test
    fun stallEndsLevel() {
        val evaluator = LevelEvaluator(flatLevel())
        evaluator.update(VehicleState(distanceM = 10f, speedMps = 0f, engineStalled = true), Simulator.FIXED_DT)
        assertEquals(1, evaluator.stallCount)
        assertTrue(evaluator.failed)
        assertTrue(evaluator.finished)
        assertEquals("Engine stalled", evaluator.failReason)
        assertEquals(0, evaluator.stars)
    }

    @Test
    fun sandboxLevelNeverFailsOnRollback() {
        val sandbox = flatLevel().copy(sandbox = true, rollbackFailM = 0.1f)
        val evaluator = LevelEvaluator(sandbox)
        evaluator.update(VehicleState(distanceM = -5f, speedMps = -2f, maxRollbackM = 5f), Simulator.FIXED_DT)
        assertFalse(evaluator.failed)
        assertTrue(evaluator.violations.isEmpty())
    }
}
