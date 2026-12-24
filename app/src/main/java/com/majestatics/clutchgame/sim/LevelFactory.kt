package com.majestatics.clutchgame.sim

/**
 * Curated MVP training levels. The set scales from these 8 structured levels plus a
 * sandbox free-drive hill to the full 20-level campaign (see README TODO).
 */
object LevelFactory {

    val levels: List<LevelDefinition> = listOf(
        LevelDefinition(
            id = "01_flat_start",
            name = "Flat Start & Gears",
            brief = "Pull away smoothly on flat road and shift up through the gears.",
            terrain = TerrainProfile(listOf(TerrainSegment(300f, 0f)))
        ),
        LevelDefinition(
            id = "02_gentle_hill_start",
            name = "Gentle Hill Start",
            brief = "12% incline. Find the bite point, hold the car with clutch + throttle, no roll-back.",
            terrain = TerrainProfile(
                listOf(TerrainSegment(10f, 0f), TerrainSegment(50f, 12f), TerrainSegment(120f, 0f))
            ),
            startDistanceM = 25f
        ),
        LevelDefinition(
            id = "03_steep_hill_start",
            name = "Steep Hill Start",
            brief = "18% incline. More throttle and a firmer bite point required.",
            terrain = TerrainProfile(
                listOf(TerrainSegment(10f, 0f), TerrainSegment(40f, 18f), TerrainSegment(150f, 0f))
            ),
            startDistanceM = 25f
        ),
        LevelDefinition(
            id = "04_speed_limit",
            name = "Speed Limit Zone",
            brief = "Flat road with a 30 km/h zone. Shift early and keep your speed down.",
            terrain = TerrainProfile(listOf(TerrainSegment(400f, 0f))),
            speedZones = listOf(SpeedZone(100f, 250f, 30f))
        ),
        LevelDefinition(
            id = "05_stop_sign",
            name = "Urban Stop Sign",
            brief = "Come to a complete stop at the sign, then pull away again.",
            terrain = TerrainProfile(listOf(TerrainSegment(300f, 0f))),
            stopSigns = listOf(StopSign(150f))
        ),
        LevelDefinition(
            id = "06_traffic_light",
            name = "Traffic Light",
            brief = "The light starts red. Stop at the line and go when it turns green.",
            terrain = TerrainProfile(listOf(TerrainSegment(350f, 0f))),
            trafficLights = listOf(
                TrafficLight(lineM = 180f, redSeconds = 8f, cycleSeconds = 20f)
            )
        ),
        LevelDefinition(
            id = "07_downhill",
            name = "Downhill Engine Brake",
            brief = "8% descent. Control your speed with gear selection and brakes.",
            terrain = TerrainProfile(
                listOf(TerrainSegment(20f, 0f), TerrainSegment(80f, -8f), TerrainSegment(150f, 0f))
            ),
            startDistanceM = 30f,
            stopSigns = listOf(StopSign(200f))
        ),
        LevelDefinition(
            id = "08_mountain_combined",
            name = "Mountain Combined",
            brief = "Hill start on 10%, urban stop sign, then a 30 km/h zone after the descent.",
            terrain = TerrainProfile(
                listOf(
                    TerrainSegment(10f, 0f),
                    TerrainSegment(60f, 10f),
                    TerrainSegment(130f, 0f),
                    TerrainSegment(60f, -6f),
                    TerrainSegment(140f, 0f)
                )
            ),
            startDistanceM = 30f,
            stopSigns = listOf(StopSign(150f)),
            speedZones = listOf(SpeedZone(260f, 380f, 30f))
        ),
        LevelDefinition(
            id = "90_sandbox",
            name = "Sandbox Free-Drive Hill",
            brief = "No rules, no failures. Verify every mechanic on mixed terrain.",
            terrain = TerrainProfile(
                listOf(
                    TerrainSegment(100f, 0f),
                    TerrainSegment(80f, 12f),
                    TerrainSegment(100f, 0f),
                    TerrainSegment(80f, -10f),
                    TerrainSegment(200f, 0f)
                )
            ),
            defaultSpeedLimitKmh = 999f,
            rollbackFailM = Float.MAX_VALUE,
            sandbox = true
        )
    )
}
