package com.maisagip.app.inference

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class ScaleReference(val pixelsPerCm: Float, val markerCount: Int, val spread: Float) {
    val consistent: Boolean get() = markerCount == 1 || spread <= MAX_SPREAD

    companion object {
        const val MAX_SPREAD = 0.10f
    }
}

data class EarGeometry(val lengthPx: Float, val touchesEdge: Boolean)

object ScaleMarker {
    const val SIDE_CM = 5f
    private const val DARK_LUMA = 70
    private const val BRIGHT_LUMA = 140
    private const val MIN_AREA_FRACTION = 0.0002f
    private const val MAX_AREA_FRACTION = 0.08f
    private const val MIN_FILL = 0.90f
    private const val MIN_ASPECT = 0.85f
    private const val MIN_RING_BRIGHT = 0.75f
    private const val MAX_MARKERS = 6
    private const val SIZE_TOLERANCE = 0.25f
    private const val ANGLE_STEP_DEGREES = 2

    fun detect(image: RgbImage, excluded: BooleanArray? = null, sideCm: Float = SIDE_CM): ScaleReference? {
        require(sideCm > 0f) { "Marker side must be positive." }
        val width = image.width
        val height = image.height
        val total = width * height
        require(excluded == null || excluded.size == total) { "Exclusion mask does not match the image." }
        val luma = IntArray(total)
        val dark = BooleanArray(total)
        for (index in 0 until total) {
            val base = index * 3
            val value = (299 * (image.pixels[base].toInt() and 0xff) +
                587 * (image.pixels[base + 1].toInt() and 0xff) +
                114 * (image.pixels[base + 2].toInt() and 0xff)) / 1000
            luma[index] = value
            dark[index] = value < DARK_LUMA && excluded?.get(index) != true
        }
        val minArea = (total * MIN_AREA_FRACTION).toInt().coerceAtLeast(64)
        val maxArea = (total * MAX_AREA_FRACTION).toInt()
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        val sides = mutableListOf<Float>()
        for (start in 0 until total) {
            if (!dark[start] || visited[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = true
            while (head < tail) {
                val current = queue[head++]
                val x = current % width
                val y = current / width
                if (x > 0 && dark[current - 1] && !visited[current - 1]) { visited[current - 1] = true; queue[tail++] = current - 1 }
                if (x < width - 1 && dark[current + 1] && !visited[current + 1]) { visited[current + 1] = true; queue[tail++] = current + 1 }
                if (y > 0 && dark[current - width] && !visited[current - width]) { visited[current - width] = true; queue[tail++] = current - width }
                if (y < height - 1 && dark[current + width] && !visited[current + width]) { visited[current + width] = true; queue[tail++] = current + width }
            }
            if (tail < minArea || tail > maxArea) continue
            val side = squareSide(queue, tail, width, height, dark, luma, excluded)
            if (side != null) sides += side
        }
        if (sides.isEmpty()) return null
        sides.sort()
        val median = sides[sides.size / 2]
        val kept = sides.filter { abs(it - median) / median <= SIZE_TOLERANCE }.take(MAX_MARKERS)
        if (kept.isEmpty()) return null
        val typical = kept[kept.size / 2]
        val spread = (kept.max() - kept.min()) / typical
        return ScaleReference(pixelsPerCm = typical / sideCm, markerCount = kept.size, spread = spread)
    }

    private fun squareSide(
        pixels: IntArray,
        count: Int,
        width: Int,
        height: Int,
        dark: BooleanArray,
        luma: IntArray,
        excluded: BooleanArray?,
    ): Float? {
        var boundary = 0
        val xs = FloatArray(count)
        val ys = FloatArray(count)
        for (i in 0 until count) {
            val index = pixels[i]
            val x = index % width
            val y = index / width
            val edge = x == 0 || y == 0 || x == width - 1 || y == height - 1 ||
                !dark[index - 1] || !dark[index + 1] || !dark[index - width] || !dark[index + width]
            if (edge) {
                xs[boundary] = x.toFloat()
                ys[boundary] = y.toFloat()
                boundary++
            }
        }
        if (boundary < 8) return null
        var bestArea = Float.MAX_VALUE
        var bestAngle = 0.0
        var bestU = 0f
        var bestV = 0f
        var bestMinU = 0f
        var bestMinV = 0f
        var degrees = 0
        while (degrees < 90) {
            val angle = Math.toRadians(degrees.toDouble())
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            var minU = Float.MAX_VALUE
            var maxU = -Float.MAX_VALUE
            var minV = Float.MAX_VALUE
            var maxV = -Float.MAX_VALUE
            for (i in 0 until boundary) {
                val u = xs[i] * c + ys[i] * s
                val v = -xs[i] * s + ys[i] * c
                minU = min(minU, u)
                maxU = max(maxU, u)
                minV = min(minV, v)
                maxV = max(maxV, v)
            }
            val du = maxU - minU + 1f
            val dv = maxV - minV + 1f
            if (du * dv < bestArea) {
                bestArea = du * dv
                bestAngle = angle
                bestU = du
                bestV = dv
                bestMinU = minU
                bestMinV = minV
            }
            degrees += ANGLE_STEP_DEGREES
        }
        if (count / bestArea < MIN_FILL) return null
        if (min(bestU, bestV) / max(bestU, bestV) < MIN_ASPECT) return null
        val c = cos(bestAngle).toFloat()
        val s = sin(bestAngle).toFloat()
        val centerU = bestMinU + (bestU - 1f) / 2f
        val centerV = bestMinV + (bestV - 1f) / 2f
        val side = sqrt(count.toFloat())
        val gap = max(4f, side * 0.2f)
        val halfU = bestU / 2f + gap
        val halfV = bestV / 2f + gap
        var valid = 0
        var bright = 0
        val steps = 16
        for (edgeIndex in 0 until 4) {
            for (step in 0 until steps) {
                val t = -1f + 2f * step / (steps - 1)
                val (du, dv) = when (edgeIndex) {
                    0 -> t * halfU to -halfV
                    1 -> t * halfU to halfV
                    2 -> -halfU to t * halfV
                    else -> halfU to t * halfV
                }
                val u = centerU + du
                val v = centerV + dv
                val x = (u * c - v * s).toInt()
                val y = (u * s + v * c).toInt()
                if (x < 0 || y < 0 || x >= width || y >= height) continue
                val index = y * width + x
                if (excluded?.get(index) == true) continue
                valid++
                if (luma[index] >= BRIGHT_LUMA) bright++
            }
        }
        if (valid < 24 || bright.toFloat() / valid < MIN_RING_BRIGHT) return null
        return side
    }
}

object EarMeasure {
    private const val MIN_PIXELS = 50

    fun majorAxisLengthPx(mask: BooleanArray, width: Int, height: Int): Float? {
        require(mask.size == width * height) { "Mask does not match the image." }
        var n = 0L
        var sumX = 0.0
        var sumY = 0.0
        for (index in mask.indices) {
            if (!mask[index]) continue
            n++
            sumX += index % width
            sumY += index / width
        }
        if (n < MIN_PIXELS) return null
        val meanX = sumX / n
        val meanY = sumY / n
        var sxx = 0.0
        var syy = 0.0
        var sxy = 0.0
        for (index in mask.indices) {
            if (!mask[index]) continue
            val dx = index % width - meanX
            val dy = index / width - meanY
            sxx += dx * dx
            syy += dy * dy
            sxy += dx * dy
        }
        val angle = 0.5 * atan2(2.0 * sxy, sxx - syy)
        val c = cos(angle)
        val s = sin(angle)
        var minP = Double.MAX_VALUE
        var maxP = -Double.MAX_VALUE
        for (index in mask.indices) {
            if (!mask[index]) continue
            val projection = (index % width) * c + (index / width) * s
            minP = min(minP, projection)
            maxP = max(maxP, projection)
        }
        return (maxP - minP + 1.0).toFloat()
    }
}
