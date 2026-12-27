package com.majestatics.clutchgame.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.majestatics.clutchgame.GameController
import com.majestatics.clutchgame.UiState
import com.majestatics.clutchgame.render.GameSurfaceView
import com.majestatics.clutchgame.sim.Gear

private val Accent = Color(0xFFFF8A50)
private val PanelColor = Color(0xE6191922)
private val PanelBorder = Color(0x33FFFFFF)
private val MutedText = Color(0xFFB0B0B8)

private val GameColorScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF5A2E14),
    onPrimaryContainer = Color(0xFFFFE0CC),
    surface = Color(0xFF1E1E24),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C34),
    onSurfaceVariant = Color(0xFFE0E0E6)
)

/** Root composable: SurfaceView renderer with the Compose HUD layered on top. */
@Composable
fun ClutchGameApp() {
    val controller = remember { GameController() }
    val ui = controller.uiState

    DisposableEffect(Unit) {
        onDispose { controller.dispose() }
    }

    MaterialTheme(colorScheme = GameColorScheme) {
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                factory = { GameSurfaceView(it, controller) },
                modifier = Modifier.fillMaxSize()
            )
            HudOverlay(controller, ui)
        }
    }
}

@Composable
private fun HudOverlay(controller: GameController, ui: UiState) {
    var showLevels by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(10.dp)) {
        StatusBar(controller, ui, onLevels = { showLevels = true }, onMenu = { showPause = true })

        Spacer(Modifier.weight(1f))

        ControlPanel(
            controller = controller,
            ui = ui,
            onRestart = controller::restartEngine
        )
    }

    if (showPause || ui.paused) {
        AppDialog {
            Text("Paused", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                showPause = false
                if (ui.paused) controller.togglePause()
            }) { Text("Resume") }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                showPause = false
                controller.retryLevel()
            }) { Text("Restart level") }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                showPause = false
                showLevels = true
            }) { Text("Level select") }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = controller::toggleMute) {
                Text(if (ui.muted) "Unmute audio" else "Mute audio")
            }
        }
    }

    if (showLevels) {
        AppDialog {
            Text("Training levels", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            controller.levels.forEachIndexed { index, level ->
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    onClick = {
                        controller.loadLevel(index)
                        showLevels = false
                    }
                ) {
                    Text("${level.name}${if (level.sandbox) "  ·  sandbox" else ""}")
                }
            }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = { showLevels = false }) {
                Text("Close")
            }
        }
    }

    ui.result?.let { result ->
        AppDialog {
            Text(
                if (result.failed) "Level failed: ${result.failReason}" else ui.levelName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${"★".repeat(result.stars)}${"☆".repeat(3 - result.stars)}",
                color = Accent,
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(8.dp))
            Text("Stalls: ${result.stallCount}")
            Text("Max roll-back: %.2f m".format(result.maxRollbackM))
            Text("Speeding time: %.1f s".format(result.speedingSeconds))
            Text("Time: %.1f s".format(result.elapsedSeconds))
            if (result.violations.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Violations:", fontWeight = FontWeight.SemiBold)
                result.violations.forEach { Text("• $it", color = MutedText) }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { controller.retryLevel() }) { Text("Retry") }
                FilledTonalButton(onClick = { controller.nextLevel() }) { Text("Next level") }
                OutlinedButton(onClick = { controller.loadLevel(controller.levels.lastIndex) }) {
                    Text("Sandbox")
                }
            }
        }
    }
}

@Composable
private fun StatusBar(
    controller: GameController,
    ui: UiState,
    onLevels: () -> Unit,
    onMenu: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PanelColor),
        border = androidx.compose.foundation.BorderStroke(1.dp, PanelBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    ui.levelName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Limit ${ui.limitKmh.toInt()} km/h   ·   ${ui.distanceM.toInt()} m   ·   ${ui.elapsedSeconds.toInt()} s",
                    color = MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${ui.speedKmh.toInt()}",
                        color = Accent,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("km/h", color = MutedText, style = MaterialTheme.typography.labelSmall)
                }
                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF3A3A44)) {
                    Text(
                        ui.gearLabel,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "${ui.rpm.toInt()} rpm",
                    color = MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = controller::toggleMute, contentPadding = ButtonDefaults.ContentPadding) {
                    Text(if (ui.muted) "🔇" else "🔊", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = onLevels, contentPadding = ButtonDefaults.ContentPadding) {
                    Text("Levels", style = MaterialTheme.typography.bodySmall)
                }
                FilledTonalButton(onClick = onMenu, contentPadding = ButtonDefaults.ContentPadding) {
                    Text("Menu", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ControlPanel(
    controller: GameController,
    ui: UiState,
    onRestart: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PanelColor),
        border = androidx.compose.foundation.BorderStroke(1.dp, PanelBorder)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (ui.stalled && !ui.finished) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Button(onClick = onRestart) {
                        Text("Ignition / Restart engine", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                LabeledSlider(
                    label = if (ui.biteActive) "Clutch · BITE" else "Clutch",
                    value = ui.clutchPedal,
                    onValueChange = controller::setClutch,
                    highlight = ui.biteActive,
                    modifier = Modifier.weight(1f)
                )
                LabeledSlider(
                    label = "Throttle",
                    value = ui.throttle,
                    onValueChange = controller::setThrottle,
                    highlight = false,
                    modifier = Modifier.weight(1f)
                )
                LabeledSlider(
                    label = "Brake",
                    value = ui.brake,
                    onValueChange = controller::setBrake,
                    highlight = false,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(6.dp))
            GearSelector(
                selected = controller.inputs.gear,
                onSelect = controller::selectGear,
                enabled = !ui.finished && !ui.paused
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                label,
                color = if (highlight) Accent else Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "${(value * 100).toInt()}%",
                color = MutedText,
                style = MaterialTheme.typography.labelLarge
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = if (highlight) Accent else Color.White,
                activeTrackColor = Accent,
                inactiveTrackColor = Color(0xFF55555E)
            )
        )
    }
}

@Composable
private fun GearSelector(selected: Gear, onSelect: (Gear) -> Unit, enabled: Boolean) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "GEAR",
            color = MutedText,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(end = 10.dp)
        )
        Gear.selectors.forEach { gear ->
            val isSelected = gear == selected
            if (isSelected) {
                Button(
                    onClick = { onSelect(gear) },
                    enabled = enabled,
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) { Text(gear.label, fontWeight = FontWeight.Bold) }
            } else {
                OutlinedButton(
                    onClick = { onSelect(gear) },
                    enabled = enabled,
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) { Text(gear.label) }
            }
        }
    }
}

@Composable
private fun AppDialog(content: @Composable () -> Unit) {
    Dialog(onDismissRequest = { }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(Modifier.padding(20.dp)) { content() }
        }
    }
}
