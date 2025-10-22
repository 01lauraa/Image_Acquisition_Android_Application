package com.example.camera

import android.graphics.Bitmap
import android.graphics.Color

object ImageQualityChecker {

    /** Simple brightness check: average pixel value */
    fun isTooDark(bitmap: Bitmap, threshold: Int = 50): Boolean {
        var total = 0L
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (p in pixels) {
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            val avg = (r + g + b) / 3
            total += avg
        }
        val brightness = total / pixels.size
        return brightness < threshold
    }

    /** Basic blur check using pixel differences */
    fun isBlurry(bitmap: Bitmap, threshold: Int = 2): Boolean {
        var diffTotal = 0L
        var count = 0
        for (y in
        0 until bitmap.height - 1 step 10) {
            for (x in 0 until bitmap.width - 1 step 10) {
                val c1 = bitmap.getPixel(x, y)
                val c2 = bitmap.getPixel(x + 1, y)
                val diff = Math.abs(Color.red(c1) - Color.red(c2)) +
                        Math.abs(Color.green(c1) - Color.green(c2)) +
                        Math.abs(Color.blue(c1) - Color.blue(c2))
                diffTotal += diff
                count++
            }
        }
        val avgDiff = diffTotal / count
        return avgDiff < threshold
    }
}
