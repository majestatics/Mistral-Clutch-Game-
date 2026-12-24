package com.majestatics.clutchgame.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.majestatics.clutchgame.GameController
import com.majestatics.clutchgame.UiState
import com.majestatics.clutchgame.render.GameSurfaceView
import com.majestatics.clutchgame.sim.Gear

/** Root composable: SurfaceView renderer with the Compose HUD layered on top. */
@Composable
fun ClutchGameApp() {
    val controller = remember { GameController() }
    val ui = controller.uiState

    DisposableEffect(Unit) {
        onDispose { controller.dispose() }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { GameSurfaceView(it, controller) },
            modifier = Modifier.fillMaxSize()
        )
        HudOverlay(controller, ui)
    }
}

@Composable
private fun HudOverlay(controller: GameController, ui: UiState) {
    var showLevels by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(ui.levelName, color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Limit ${ui.limitKmh.toInt()} km/h  |  ${ui.distanceM.toInt()} m  |  ${ui.elapsedSeconds.toInt()} s",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ui.speedKmh.toInt()} km/h  ${ui.rpm.toInt()} rpm  Gear ${ui.gearLabel}",
                    color = Color.White
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { controller.toggleMute() }) {
                    Text(if (ui.muted) "Unmute" else "Mute")
                }
                Spacer(Modifier.width(4.dp))
                Button(onClick = { showLevels = true }) { Text("Levels") }
                Spacer(Modifier.width(4.dp))
                Button(onClick = { showPause = true }) { Text("Menu") }
            }
        }

        Spacer(Modifier.weight(1f))

        if (ui.stalled && !ui.finished) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Button(onClick = { controller.restartEngine() }) {
                    Text("Ignition / Restart engine")
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            LabeledSlider(
                label = "Clutch (${if (ui.biteActive) "BITE" else "pedal"})",
                value = ui.clutchPedal,
                onValueChange = controller::setClutch,
                modifier = Modifier.weight(1f)
            )
            LabeledSlider(
                label = "Throttle",
                value = ui.throttle,
                onValueChange = controller::setThrottle,
                modifier = Modifier.weight(1f)
            )
            LabeledSlider(
                label = "Brake",
                value = ui.brake,
                onValueChange = controller::setBrake,
                modifier = Modifier.weight(1f)
            )
        }

        GearSelector(
            selected = controller.inputs.gear,
            onSelect = controller::selectGear,
            enabled = !ui.finished && !ui.paused
        )
    }

    if (showPause || ui.paused) {
        Dialog(onDismissRequest = { showPause = false; if (ui.paused) controller.togglePause() }) {
            Column(Modifier.padding(24.dp)) {
                Text("Paused", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(Modifier.padding(8.dp))
                TextButton(onClick = {
                    showPause = false
                    if (ui.paused) controller.togglePause()
                }) { Text("Resume", color = Color.White) }
                TextButton(onClick = { showPause = false; controller.retryLevel() }) {
                    Text("Restart level", color = Color.White)
                }
                TextButton(onClick = { showPause = false; showLevels = true }) {
                    Text("Level select", color = Color.White)
                }
                TextButton(onClick = { controller.toggleMute() }) {
                    Text(if (ui.muted) "Unmute audio" else "Mute audio", color = Color.White)
                }
            }
        }
    }

    if (showLevels) {
        Dialog(onDismissRequest = { showLevels = false }) {
            Column(Modifier.padding(24.dp)) {
                Text("Training levels", style = MaterialTheme.typography.titleLarge, color = Color.White)
                controller.levels.forEachIndexed { index, level ->
                    TextButton(onClick = {
                        controller.loadLevel(index)
                        showLevels = false
                    }) {
                        Text("${level.name}${if (level.sandbox) " (sandbox)" else ""}", color = Color.White)
                    }
                }
                TextButton(onClick = { showLevels = false }) { Text("Close", color = Color.White) }
            }
        }
    }

    ui.result?.let { result ->
        Dialog(onDismissRequest = { }) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    if (result.failed) "Level failed: ${result.failReason}" else ui.levelName,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(Modifier.padding(8.dp))
                Text("Stars: ${"★".repeat(result.stars)}${"☆".repeat(3 - result.stars)}", color = Color.White)
                Text("Stalls: ${result.stallCount}", color = Color.White)
                Text("Max roll-back: %.2f m".format(result.maxRollbackM), color = Color.White)
                Text("Speeding time: %.1f s".format(result.speedingSeconds), color = Color.White)
                Text("Time: %.1f s".format(result.elapsedSeconds), color = Color.White)
                if (result.violations.isNotEmpty()) {
                    Text("Violations:", color = Color.White)
                    result.violations.forEach { Text(" - $it", color = Color.White) }
                }
                Spacer(Modifier.padding(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { controller.retryLevel() }) { Text("Retry") }
                    Button(onClick = { controller.nextLevel() }) { Text("Next level") }
                    Button(onClick = { controller.loadLevel(controller.levels.lastIndex) }) {
                        Text("Sandbox")
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Text("$label: ${(value * 100).toInt()}%", color = Color.White, style = MaterialTheme.typography.bodySmall)
        Slider(value = value, onValueChange = onValueChange)
    }
}

@Composable
private fun GearSelector(selected: Gear, onSelect: (Gear) -> Unit, enabled: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Gear:", color = Color.White, modifier = Modifier.padding(end = 8.dp))
        Gear.selectors.forEach { gear ->
            Button(
                onClick = { onSelect(gear) },
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (gear == selected) Color(0xFFFF6F00) else Color.DarkGray
                ),
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                Text(gear.label)
            }
        }
    }
}
