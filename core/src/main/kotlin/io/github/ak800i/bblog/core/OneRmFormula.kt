package io.github.ak800i.bblog.core

/**
 * Estimated one-rep-max formulas offered by the original app.
 * Brzycki and Lander diverge for very high rep counts, so reps are capped at [MAX_DIVERGENT_REPS].
 */
enum class OneRmFormula(val label: String) {
    OCONNER("O'Conner et al."),
    BRZYCKI("Brzycki"),
    LANDER("Lander");

    fun estimate(weight: Double, reps: Int): Double {
        if (reps <= 0) return 0.0
        if (reps == 1) return weight
        return when (this) {
            OCONNER -> weight * (1 + 0.025 * reps)
            BRZYCKI -> weight / (1.0278 - 0.0278 * reps.coerceAtMost(MAX_DIVERGENT_REPS))
            LANDER -> 100 * weight / (101.3 - 2.67123 * reps.coerceAtMost(MAX_DIVERGENT_REPS))
        }
    }

    companion object {
        const val MAX_DIVERGENT_REPS = 30
    }
}
