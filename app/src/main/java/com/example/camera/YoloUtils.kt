package com.example.camera

import android.graphics.*
import android.util.Log
import kotlin.math.max
import kotlin.math.min

data class Detection(
    val box: RectF,
    val confidence: Float
)

object YoloUtils {

    /**
     * Parse raw YOLOv8 output into bounding boxes with confidence + IoU filtering.
     * Mirrors Python: model.predict(conf=0.15, iou=0.6)
     */
    fun parseDetections(
        output: FloatArray,
        imageWidth: Int,
        imageHeight: Int,
        confThreshold: Float = 0.15f,
        iouThreshold: Float = 0.6f
    ): List<Detection> {

        val detections = mutableListOf<Detection>()
        val numAnchors = output.size / 5

        // YOLOv8 TFLite output layout: [1, 5, 8400]
        val offsetX = 0
        val offsetY = numAnchors
        val offsetW = numAnchors * 2
        val offsetH = numAnchors * 3
        val offsetC = numAnchors * 4

        // 🔹 Step 1: Confidence filtering and box conversion
        for (i in 0 until numAnchors) {
            val x = output[offsetX + i]
            val y = output[offsetY + i]
            val w = output[offsetW + i]
            val h = output[offsetH + i]
            val conf = output[offsetC + i]

            if (conf >= confThreshold) {
                val cx = x * imageWidth
                val cy = y * imageHeight
                val bw = w * imageWidth
                val bh = h * imageHeight

                val left = (cx - bw / 2f).coerceAtLeast(0f)
                val top = (cy - bh / 2f).coerceAtLeast(0f)
                val right = (cx + bw / 2f).coerceAtMost(imageWidth.toFloat())
                val bottom = (cy + bh / 2f).coerceAtMost(imageHeight.toFloat())

                detections.add(Detection(RectF(left, top, right, bottom), conf))
            }
        }

        if (detections.isEmpty()) {
            Log.d("YOLO", "No detections above confidence $confThreshold")
            return emptyList()
        }

        // 🔹 Step 2: Apply Non-Max Suppression (IoU filtering)
        val suppressed = nms(detections, iouThreshold)

        // 🔹 Step 3: Keep up to 5 highest-confidence boxes
        val finalBoxes = suppressed.sortedByDescending { it.confidence }.take(5)

        Log.d("YOLO", "Filtered ${finalBoxes.size} boxes after NMS (conf ≥ $confThreshold, iou ≤ $iouThreshold)")
        return finalBoxes
    }

    /** Non-Max Suppression (IoU filtering) */
    private fun nms(detections: List<Detection>, iouThreshold: Float): List<Detection> {
        if (detections.isEmpty()) return emptyList()
        val selected = mutableListOf<Detection>()
        val sorted = detections.sortedByDescending { it.confidence }.toMutableList()

        while (sorted.isNotEmpty()) {
            val best = sorted.removeAt(0)
            selected.add(best)

            val remaining = mutableListOf<Detection>()
            for (det in sorted) {
                val iou = intersectionOverUnion(best.box, det.box)
                if (iou < iouThreshold) remaining.add(det)
            }

            sorted.clear()
            sorted.addAll(remaining)
        }
        return selected
    }

    /** Compute Intersection-over-Union (IoU) between two boxes */
    private fun intersectionOverUnion(a: RectF, b: RectF): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)

        val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        val unionArea = a.width() * a.height() + b.width() * b.height() - interArea
        return if (unionArea <= 0f) 0f else interArea / unionArea
    }

    /** Draw bounding boxes and confidence scores on the bitmap */
    fun drawDetections(bitmap: Bitmap, detections: List<Detection>): Bitmap {
        val mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val boxPaint = Paint().apply {
            color = Color.GREEN
            style = Paint.Style.STROKE
            strokeWidth = 4f
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            color = Color.WHITE
            textSize = 32f
            style = Paint.Style.FILL
            setShadowLayer(3f, 1f, 1f, Color.BLACK)
        }

        for ((i, det) in detections.withIndex()) {
            canvas.drawRect(det.box, boxPaint)
            canvas.drawText(
                "Nail ${i + 1}: ${"%.2f".format(det.confidence)}",
                det.box.left,
                det.box.top - 8,
                textPaint
            )
        }

        return mutable
    }
}
