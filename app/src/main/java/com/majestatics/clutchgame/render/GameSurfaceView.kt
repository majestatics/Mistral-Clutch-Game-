package com.majestatics.clutchgame.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.majestatics.clutchgame.GameController
import com.majestatics.clutchgame.sim.SpeedZone
import com.majestatics.clutchgame.sim.StopSign
import com.majestatics.clutchgame.sim.TerrainProfile
import com.majestatics.clutchgame.sim.TrafficLight
import kotlin.math.atan

/**
 * Side-view 2D renderer. Draws the terrain profile, the car with rotating wheels,
 * speed-limit signs, stop signs, traffic lights and the clutch bite-point indicator.
 * The simulation is advanced once per rendered frame by [GameController].
 */
class GameSurfaceView(
    context: Context,
    private val controller: GameController
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private val skyPaint = Paint().apply { color = Color.rgb(140, 200, 235) }
    private val groundPaint = Paint().apply { color = Color.rgb(110, 90, 60) }
    private val grassPaint = Paint().apply { color = Color.rgb(90, 140, 70) }
    private val carPaint = Paint().apply { color = Color.rgb(200, 40, 40); isAntiAlias = true }
    private val wheelPaint = Paint().apply { color = Color.rgb(30, 30, 30); isAntiAlias = true }
    private val spokePaint = Paint().apply { color = Color.rgb(180, 180, 180); isAntiAlias = true; strokeWidth = 3f }
    private val textPaint = Paint().apply { color = Color.WHITE; isAntiAlias = true; textSize = 34f; textAlign = Paint.Align.CENTER }
    private val signPaint = Paint().apply { isAntiAlias = true }
    private val bitePaint = Paint().apply { color = Color.argb(90, 255, 213, 79); isAntiAlias = true }

    @Volatile private var running = false
    private var renderThread: Thread? = null
    private var lastFrameNanos = 0L

    init {
        holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        lastFrameNanos = 0L
        renderThread = Thread(this, "game-render").also { it.start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        try {
            renderThread?.join(500)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        renderThread = null
    }

    override fun run() {
        while (running) {
            val now = System.nanoTime()
            val dt = if (lastFrameNanos == 0L) {
                1f / 60f
            } else {
                ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
            }
            lastFrameNanos = now

            controller.stepFrame(dt)

            val canvas = holder.lockCanvas()
            if (canvas != null) {
                try {
                    drawFrame(canvas)
                } finally {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
            Thread.sleep(16)
        }
    }

    private fun drawFrame(canvas: Canvas) {
        val width = canvas.width
        val height = canvas.height
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)

        val sim = controller.sim
        val terrain = sim.terrain
        val level = controller.levels[controller.uiState.levelIndex]
        val distance = sim.state.distanceM

        // ~10 m of elevation visible vertically; the car stays at 35% of the screen width.
        val scale = height / 10f
        val carScreenX = width * 0.35f
        val baseElevation = terrain.elevationAt(distance)
        fun groundYAt(x: Float): Float {
            val worldDistance = distance + (x - carScreenX) / scale
            val relativeElevation = terrain.elevationAt(worldDistance) - baseElevation
            return height * 0.65f - relativeElevation * scale
        }

        // Terrain fill.
        val ground = Path()
        ground.moveTo(0f, groundYAt(0f))
        var x = 0f
        while (x < width) {
            x += 24f
            ground.lineTo(x.coerceAtMost(width.toFloat()), groundYAt(x.coerceAtMost(width.toFloat())))
        }
        ground.lineTo(width.toFloat(), height.toFloat())
        ground.lineTo(0f, height.toFloat())
        ground.close()
        canvas.drawPath(ground, groundPaint)

        // Grass strip along the surface.
        val grass = Path()
        grass.moveTo(0f, groundYAt(0f))
        x = 0f
        while (x < width) {
            x += 24f
            grass.lineTo(x.coerceAtMost(width.toFloat()), groundYAt(x.coerceAtMost(width.toFloat())))
        }
        canvas.drawPath(grass, grassPaint)

        drawRoadsideObjects(canvas, level, distance, carScreenX, scale, ::groundYAt)
        drawCar(canvas, terrain, distance, carScreenX, ::groundYAt)
        drawBiteIndicator(canvas, carScreenX)
    }

    private fun drawRoadsideObjects(
        canvas: Canvas,
        level: com.majestatics.clutchgame.sim.LevelDefinition,
        distance: Float,
        carScreenX: Float,
        scale: Float,
        groundYAt: (Float) -> Float
    ) {
        val viewStart = distance - carScreenX / scale - 10f
        val viewEnd = distance + (canvas.width - carScreenX) / scale + 10f

        fun screenX(worldM: Float) = carScreenX + (worldM - distance) * scale

        level.speedZones.forEach { zone: SpeedZone ->
            if (zone.startM in viewStart..viewEnd) drawSpeedLimitSign(canvas, zone, screenX(zone.startM), groundYAt)
        }
        level.stopSigns.forEach { sign: StopSign ->
            if (sign.lineM in viewStart..viewEnd) drawStopSign(canvas, screenX(sign.lineM), groundYAt)
        }
        level.trafficLights.forEach { light: TrafficLight ->
            if (light.lineM in viewStart..viewEnd) {
                drawTrafficLight(canvas, light, screenX(light.lineM), groundYAt, controller.evaluator.elapsedSeconds)
            }
        }
    }

    private fun drawSpeedLimitSign(canvas: Canvas, zone: SpeedZone, x: Float, groundYAt: (Float) -> Float) {
        val groundY = groundYAt(x)
        signPaint.color = Color.DKGRAY
        canvas.drawRect(x - 4f, groundY - 120f, x + 4f, groundY, signPaint)
        signPaint.color = Color.WHITE
        canvas.drawCircle(x, groundY - 140f, 30f, signPaint)
        signPaint.color = Color.rgb(200, 30, 30)
        signPaint.style = Paint.Style.STROKE
        signPaint.strokeWidth = 8f
        canvas.drawCircle(x, groundY - 140f, 27f, signPaint)
        signPaint.style = Paint.Style.FILL
        signPaint.color = Color.BLACK
        textPaint.color = Color.BLACK
        textPaint.textSize = 30f
        canvas.drawText(zone.limitKmh.toInt().toString(), x, groundY - 130f, textPaint)
        textPaint.color = Color.WHITE
        textPaint.textSize = 34f
    }

    private fun drawStopSign(canvas: Canvas, x: Float, groundYAt: (Float) -> Float) {
        val groundY = groundYAt(x)
        signPaint.color = Color.DKGRAY
        canvas.drawRect(x - 4f, groundY - 120f, x + 4f, groundY, signPaint)
        signPaint.color = Color.rgb(200, 30, 30)
        canvas.drawCircle(x, groundY - 140f, 30f, signPaint)
        textPaint.textSize = 22f
        canvas.drawText("STOP", x, groundY - 133f, textPaint)
        textPaint.textSize = 34f
    }

    private fun drawTrafficLight(
        canvas: Canvas,
        light: TrafficLight,
        x: Float,
        groundYAt: (Float) -> Float,
        elapsedSeconds: Float
    ) {
        val groundY = groundYAt(x)
        signPaint.color = Color.DKGRAY
        canvas.drawRect(x - 4f, groundY - 150f, x + 4f, groundY, signPaint)
        signPaint.color = Color.BLACK
        canvas.drawRect(x - 22f, groundY - 210f, x + 22f, groundY - 140f, signPaint)
        val red = light.isRed(elapsedSeconds)
        signPaint.color = if (red) Color.rgb(255, 60, 60) else Color.rgb(70, 20, 20)
        canvas.drawCircle(x, groundY - 190f, 13f, signPaint)
        signPaint.color = if (red) Color.rgb(20, 60, 20) else Color.rgb(60, 255, 60)
        canvas.drawCircle(x, groundY - 160f, 13f, signPaint)
    }

    private fun drawCar(
        canvas: Canvas,
        terrain: TerrainProfile,
        distance: Float,
        carScreenX: Float,
        groundYAt: (Float) -> Float
    ) {
        val groundY = groundYAt(carScreenX)
        val angle = atan(terrain.gradientAt(distance)) * 180f / Math.PI.toFloat()
        val wheelAngle = (distance / 0.30f * 180f / Math.PI.toFloat()) % 360f

        canvas.save()
        canvas.translate(carScreenX, groundY)
        canvas.rotate(-angle)

        // Bite-point glow under the car.
        if (controller.uiState.biteActive) {
            canvas.drawCircle(0f, -30f, 90f, bitePaint)
        }

        // Body + cabin.
        canvas.drawRect(-70f, -55f, 70f, -18f, carPaint)
        canvas.drawRect(-35f, -85f, 25f, -55f, carPaint)

        // Wheels with rotating spokes.
        for (wheelX in listOf(-42f, 42f)) {
            canvas.drawCircle(wheelX, -18f, 20f, wheelPaint)
            canvas.save()
            canvas.translate(wheelX, -18f)
            canvas.rotate(wheelAngle)
            canvas.drawLine(-14f, 0f, 14f, 0f, spokePaint)
            canvas.drawLine(0f, -14f, 0f, 14f, spokePaint)
            canvas.restore()
        }
        canvas.restore()

        if (controller.uiState.biteActive) {
            textPaint.color = Color.rgb(255, 213, 79)
            canvas.drawText("BITE POINT", carScreenX, groundY - 110f, textPaint)
            textPaint.color = Color.WHITE
        }
    }

    private fun drawBiteIndicator(canvas: Canvas, carScreenX: Float) {
        val state = controller.sim.state
        if (state.wheelSlip) {
            textPaint.color = Color.rgb(255, 80, 80)
            canvas.drawText("WHEELSLIP", canvas.width / 2f, 70f, textPaint)
            textPaint.color = Color.WHITE
        }
        // RPM / clutch gauge strip along the top of the view.
        val barWidth = 300f
        val left = carScreenX - barWidth / 2f
        val top = 24f
        signPaint.color = Color.argb(120, 0, 0, 0)
        canvas.drawRect(left, top, left + barWidth, top + 22f, signPaint)
        signPaint.color = Color.rgb(255, 180, 60)
        val rpmFraction = (state.engineRpm / 6000f).coerceIn(0f, 1f)
        canvas.drawRect(left, top, left + barWidth * rpmFraction, top + 22f, signPaint)
        signPaint.color = Color.rgb(120, 220, 255)
        val clutchX = left + barWidth * state.clutchEngagement
        canvas.drawRect(clutchX - 4f, top - 6f, clutchX + 4f, top + 28f, signPaint)
    }
}
