package com.maisagip.app.inference

import kotlin.math.abs

enum class PnsSize(val label: String, val range: String) {
    ExtraLarge("Extra Large", ">25 cm"),
    Large("Large", ">20–25 cm"),
    Medium("Medium", ">15–20 cm"),
    Small("Small", "10–15 cm"),
    ;

    companion object {
        const val BORDERLINE_CM = 1f
        private val boundaries = listOf(15f, 20f, 25f)

        fun classify(lengthCm: Float): PnsSize? = when {
            lengthCm > 25f -> ExtraLarge
            lengthCm > 20f -> Large
            lengthCm > 15f -> Medium
            lengthCm >= 10f -> Small
            else -> null
        }

        fun isBorderline(lengthCm: Float): Boolean = boundaries.any { abs(lengthCm - it) <= BORDERLINE_CM }
    }
}

sealed interface SizeReading {
    data class Calibrated(val size: PnsSize, val lengthCm: Float, val borderline: Boolean) : SizeReading
    data class Approximate(val size: PnsSize, val lengthCm: Float, val borderline: Boolean) : SizeReading
    data object NotDetermined : SizeReading
    data object Unavailable : SizeReading

    companion object {
        fun fromLength(lengthCm: Float, approximate: Boolean): SizeReading {
            val size = PnsSize.classify(lengthCm) ?: return Unavailable
            val borderline = PnsSize.isBorderline(lengthCm)
            return if (approximate) Approximate(size, lengthCm, borderline) else Calibrated(size, lengthCm, borderline)
        }
    }
}

fun interface EarSizeProvider {
    fun measure(mode: InspectionMode, ear: EarGeometry?, scale: ScaleReference?): SizeReading
}

object MarkerSizeProvider : EarSizeProvider {
    override fun measure(mode: InspectionMode, ear: EarGeometry?, scale: ScaleReference?): SizeReading = when {
        mode != InspectionMode.WithoutHusk -> SizeReading.NotDetermined
        scale == null || ear == null -> SizeReading.Unavailable
        ear.touchesEdge -> SizeReading.NotDetermined
        else -> SizeReading.fromLength(ear.lengthPx / scale.pixelsPerCm, approximate = !scale.consistent)
    }
}
