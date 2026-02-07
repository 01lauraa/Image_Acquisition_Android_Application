package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder
import android.util.Log
import android.widget.Toast

class YoloDetector(context: Context) {

    private var interpreter: Interpreter

    private val inputSize = 640

    init {
        val model = FileUtil.loadMappedFile(context, "last_float16.tflite")
        val options = Interpreter.Options().apply {
            setNumThreads(4)
        }
        interpreter = Interpreter(model, options)
        Log.d("YOLO", "Model loaded successfully from assets!")

    }

    fun runInference(bitmap: Bitmap): FloatArray {
        Log.d("YOLO", "Running inference on bitmap...")

        val resized = Bitmap.createScaledBitmap(bitmap, inputSize, inputSize, true)
        val inputBuffer = bitmapToFloatBuffer(resized)

        val outputBuffer = Array(1) { Array(5) { FloatArray(8400) } }

        interpreter.run(inputBuffer, outputBuffer)

        val flatOutput = outputBuffer.flatMap { it.flatMap { arr -> arr.toList() } }.toFloatArray()

        Log.d("YOLO", "Inference finished! Output[0..5]=${flatOutput.take(6)}")
        return flatOutput
    }

    private fun bitmapToFloatBuffer(bitmap: Bitmap): ByteBuffer {
        val inputBuffer = ByteBuffer.allocateDirect(1 * inputSize * inputSize * 3 * 4)
        inputBuffer.order(ByteOrder.nativeOrder())

        val intValues = IntArray(inputSize * inputSize)
        bitmap.getPixels(intValues, 0, inputSize, 0, 0, inputSize, inputSize)
        for (pixel in intValues) {
            inputBuffer.putFloat(((pixel shr 16 and 0xFF) / 255.0f))
            inputBuffer.putFloat(((pixel shr 8 and 0xFF) / 255.0f))
            inputBuffer.putFloat(((pixel and 0xFF) / 255.0f))
        }
        return inputBuffer
    }
}
