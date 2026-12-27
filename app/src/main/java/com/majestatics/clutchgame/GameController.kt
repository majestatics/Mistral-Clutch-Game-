package com.majestatics.clutchgame

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.majestatics.clutchgame.audio.EngineAudio
import com.majestatics.clutchgame.sim.DriverInputs
import com.majestatics.clutchgame.sim.Gear
import com.majestatics.clutchgame.sim.LevelDefinition
import com.majestatics.clutchgame.sim.LevelEvaluator
import com.majestatics.clutchgame.sim.LevelFactory
import com.majestatics.clutchgame.sim.LevelResult
import com.majestatics.clutchgame.sim.Simulator

/** Snapshot of everything the Compose HUD needs to render. */
data class UiState(
    val levelIndex: Int = 0,
    val levelName: String = "",
    val levelBrief: String = "",
    val speedKmh: Float = 0f,
    val rpm: Float = 0f,
    val gearLabel: String = "N",
    val clutchPedal: Float = 1f,
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val stalled: Boolean = false,
    val clutchEngagement: Float = 0f,
    val biteActive: Boolean = false,
    val limitKmh: Float = 50f,
    val distanceM: Float = 0f,
    val elapsedSeconds: Float = 0f,
    val paused: Boolean = false,
    val muted: Boolean = false,
    val finished: Boolean = false,
    val result: LevelResult? = null
)

/**
 * Owns the simulator, the current level, driver inputs and the audio engine.
 * Called once per rendered frame from the render thread; [UiState] updates are
 * posted to the main thread for Compose.
 */
class GameController {

    val levels: List<LevelDefinition> = LevelFactory.levels
    val audio = EngineAudio()

    var uiState by mutableStateOf(UiState())
        private set

    var inputs: DriverInputs = DriverInputs()
        private set

    lateinit var sim: Simulator
        private set
    lateinit var evaluator: LevelEvaluator
        private set

    private val mainHandler = Handler(Looper.getMainLooper())
    private var prevStalled = false
    private var currentLevelIndex = 0

    init {
        loadLevel(0)
        audio.start()
    }

    fun loadLevel(index: Int) {
        currentLevelIndex = index.coerceIn(0, levels.lastIndex)
        val level = levels[currentLevelIndex]
        sim = Simulator(terrain = level.terrain, startDistanceM = level.startDistanceM)
        evaluator = LevelEvaluator(level)
        // Start each level with the brake engaged and the clutch pressed for safety.
        inputs = DriverInputs(clutchPedal = 1f, brake = 1f, gear = Gear.NEUTRAL)
        prevStalled = false
        publish()
    }

    /** Advances the simulation by one rendered frame. */
    fun stepFrame(dtSeconds: Float) {
        if (uiState.paused || uiState.finished) return
        sim.advance(dtSeconds, inputs)
        evaluator.update(sim.state, dtSeconds)
        if (sim.state.engineStalled && !prevStalled) audio.playStall()
        prevStalled = sim.state.engineStalled
        audio.update(
            sim.state.engineRpm,
            inputs.throttle,
            sim.state.engineStalled
        )
        if (evaluator.finished && !uiState.finished) audio.playClick()
        publish()
    }

    fun setClutch(value: Float) {
        inputs = inputs.copy(clutchPedal = value)
    }

    fun setThrottle(value: Float) {
        inputs = inputs.copy(throttle = value)
    }

    fun setBrake(value: Float) {
        inputs = inputs.copy(brake = value)
    }

    fun selectGear(gear: Gear) {
        val changed = sim.shiftGear(gear, inputs.clutchPedal)
        if (changed) {
            inputs = inputs.copy(gear = gear)
            audio.playClick()
        } else {
            // Shifted without pressing the clutch: engine stalls.
            audio.playStall()
        }
        publish()
    }

    fun restartEngine() {
        sim.restartEngine()
        audio.playStarter()
    }

    fun togglePause() {
        publish(paused = !uiState.paused)
    }

    fun toggleMute() {
        audio.setMuted(!uiState.muted)
        publish(muted = !uiState.muted)
    }

    fun retryLevel() {
        loadLevel(currentLevelIndex)
    }

    fun nextLevel() {
        loadLevel((currentLevelIndex + 1).coerceAtMost(levels.lastIndex))
    }

    fun dispose() {
        audio.release()
    }

    private fun publish(paused: Boolean = uiState.paused, muted: Boolean = uiState.muted) {
        val level = levels[currentLevelIndex]
        val state = sim.state
        val snapshot = UiState(
            levelIndex = currentLevelIndex,
            levelName = level.name,
            levelBrief = level.brief,
            speedKmh = state.speedKmh,
            rpm = state.engineRpm,
            gearLabel = inputs.gear.label,
            clutchPedal = inputs.clutchPedal,
            throttle = inputs.throttle,
            brake = inputs.brake,
            stalled = state.engineStalled,
            clutchEngagement = state.clutchEngagement,
            biteActive = state.clutchEngagement > 0.02f && state.clutchEngagement < 0.98f,
            limitKmh = evaluator.currentLimitKmh(state.distanceM),
            distanceM = state.distanceM,
            elapsedSeconds = evaluator.elapsedSeconds,
            paused = paused,
            muted = muted,
            finished = evaluator.finished,
            result = if (evaluator.finished) evaluator.result() else null
        )
        mainHandler.post { uiState = snapshot }
    }
}
