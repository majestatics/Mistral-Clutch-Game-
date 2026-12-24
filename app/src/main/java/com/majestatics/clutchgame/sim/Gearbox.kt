package com.majestatics.clutchgame.sim

/**
 * Manual gearbox layout: Reverse, Neutral and six forward gears.
 * [ratio] is the gear ratio (engine speed / wheel speed before the final drive).
 * Neutral has ratio 0, reverse has a negative ratio.
 */
enum class Gear(val label: String, val ratio: Float) {
    REVERSE("R", -3.5f),
    NEUTRAL("N", 0f),
    FIRST("1", 3.8f),
    SECOND("2", 2.2f),
    THIRD("3", 1.5f),
    FOURTH("4", 1.1f),
    FIFTH("5", 0.85f),
    SIXTH("6", 0.7f);

    val isNeutral: Boolean get() = ratio == 0f
    val isReverse: Boolean get() = ratio < 0f
    val isForward: Boolean get() = ratio > 0f

    companion object {
        private val byLabel = entries.associateBy { it.label }

        /** Order used by the HUD gear selector: R, N, 1..6. */
        val selectors: List<Gear> = listOf(
            REVERSE, NEUTRAL, FIRST, SECOND, THIRD, FOURTH, FIFTH, SIXTH
        )

        fun fromLabel(label: String): Gear = byLabel.getValue(label.uppercase())
    }
}
