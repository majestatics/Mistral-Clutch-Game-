package com.majestatics.clutchgame.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.majestatics.clutchgame.GameController
import com.majestatics.clutchgame.UiState
import com.majestatics.clutchgame.render.GameSurfaceView
import com.majestatics.clutchgame.sim.Gear
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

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

/**
 * Portrait layout: status bar, then the side-view scene on the top half, pedal and
 * gear controls on the bottom half. Pedals are vertical sliders — push up to increase.
 */
@Composable
fun ClutchGameApp(controller: GameController) {
    val ui = controller.uiState
    var showLevels by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = GameColorScheme) {
        Column(Modifier.fillMaxSize()) {
            StatusBar(
                controller = controller,
                ui = ui,
                onLevels = { showLevels = true },
                onMenu = { showPause = true },
                modifier = Modifier.fillMaxWidth().padding(8.dp)
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                AndroidView(
                    factory = { GameSurfaceView(it, controller) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            ControlPanel(controller, ui, Modifier.fillMaxWidth().weight(1f))
        }
        Dialogs(
            controller = controller,
            ui = ui,
            showPause = showPause,
            showLevels = showLevels,
            onPauseDismiss = { showPause = false },
            onLevelsDismiss = { showLevels = false },
            onOpenLevels = { showLevels = true }
        )
    }
}

@Composable
private fun Dialogs(
    controller: GameController,
    ui: UiState,
    showPause: Boolean,
    showLevels: Boolean,
    onPauseDismiss: () -> Unit,
    onLevelsDismiss: () -> Unit,
    onOpenLevels: () -> Unit
) {
    if (showPause || ui.paused) {
        AppDialog {
            Text("Paused", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                onPauseDismiss()
                if (ui.paused) controller.togglePause()
            }) { Text("Resume") }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                onPauseDismiss()
                controller.retryLevel()
            }) { Text("Restart level") }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                onPauseDismiss()
                onOpenLevels()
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
                        onLevelsDismiss()
                    }
                ) {
                    Text("${level.name}${if (level.sandbox) "  ·  sandbox" else ""}")
                }
            }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = onLevelsDismiss) {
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
                FilledTonalButton(onClick = { controller.nextLevel() }) { Text("Next") }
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
    onMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PanelColor),
        border = BorderStroke(1.dp, PanelBorder)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    ui.levelName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${ui.speedKmh.toInt()} km/h",
                        color = Accent,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.padding(horizontal = 6.dp))
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF3A3A44)) {
                        Text(
                            ui.gearLabel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Limit ${ui.limitKmh.toInt()}  ·  ${ui.distanceM.toInt()} m  ·  ${ui.rpm.toInt()} rpm",
                    color = MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = controller::toggleMute, contentPadding = ButtonDefaults.ContentPadding) {
                        Text(if (ui.muted) "🔇" else "🔊", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onLevels, contentPadding = ButtonDefaults.ContentPadding) {
                        Text("Levels", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(onClick = onMenu, contentPadding = ButtonDefaults.ContentPadding) {
                        Text("Menu", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlPanel(controller: GameController, ui: UiState, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        colors = CardDefaults.cardColors(containerColor = PanelColor),
        border = BorderStroke(1.dp, PanelBorder)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
            if (ui.stalled && !ui.finished) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Button(onClick = controller::restartEngine) {
                        Text("Ignition / Restart engine", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                VerticalPedalSlider(
                    label = if (ui.biteActive) "Clutch · BITE" else "Clutch",
                    value = ui.clutchPedal,
                    onValueChange = controller::setClutch,
                    highlight = ui.biteActive,
                    modifier = Modifier.weight(1f).fillMaxSize()
                )
                VerticalPedalSlider(
                    label = "Throttle",
                    value = ui.throttle,
                    onValueChange = controller::setThrottle,
                    highlight = false,
                    modifier = Modifier.weight(1f).fillMaxSize()
                )
                VerticalPedalSlider(
                    label = "Brake",
                    value = ui.brake,
                    onValueChange = controller::setBrake,
                    highlight = false,
                    modifier = Modifier.weight(1f).fillMaxSize()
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

/** Vertical pedal slider: push up to increase the value, down to release. */
@Composable
private fun VerticalPedalSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Text(
            label,
            color = if (highlight) Accent else Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Text(
            "${(value * 100).toInt()}%",
            color = MutedText,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Box(
            Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                fun update(y: Float) {
                    onValueChange((1f - y / size.height.toFloat()).coerceIn(0f, 1f))
                }
                coroutineScope {
                    launch { detectDragGestures { change, _ -> update(change.position.y) } }
                    launch { detectTapGestures { pos -> update(pos.y) } }
                }
            }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val trackWidth = 22.dp.toPx()
                val centerX = size.width / 2f
                val thumbY = (1f - value) * size.height
                drawRoundRect(
                    color = Color(0xFF55555E),
                    topLeft = Offset(centerX - trackWidth / 2f, 0f),
                    size = Size(trackWidth, size.height),
                    cornerRadius = CornerRadius(trackWidth / 2f)
                )
                drawRoundRect(
                    color = Accent,
                    topLeft = Offset(centerX - trackWidth / 2f, thumbY),
                    size = Size(trackWidth, (size.height - thumbY).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(trackWidth / 2f)
                )
                drawCircle(
                    color = if (highlight) Accent else Color.White,
                    radius = 17.dp.toPx(),
                    center = Offset(centerX, thumbY)
                )
            }
        }
    }
}

@Composable
private fun GearSelector(selected: Gear, onSelect: (Gear) -> Unit, enabled: Boolean) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "GEAR",
            color = MutedText,
            style = MaterialTheme.typography.labelMedium
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Gear.selectors.forEach { gear ->
                val isSelected = gear == selected
                val buttonModifier = Modifier.padding(horizontal = 1.dp)
                    .width(36.dp).height(38.dp)
                if (isSelected) {
                    Button(
                        onClick = { onSelect(gear) },
                        enabled = enabled,
                        modifier = buttonModifier,
                        contentPadding = PaddingValues(0.dp)
                    ) { Text(gear.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge) }
                } else {
                    OutlinedButton(
                        onClick = { onSelect(gear) },
                        enabled = enabled,
                        modifier = buttonModifier,
                        contentPadding = PaddingValues(0.dp)
                    ) { Text(gear.label, style = MaterialTheme.typography.labelLarge) }
                }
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
