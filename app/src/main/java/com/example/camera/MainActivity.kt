package com.example.camera

import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.tencent.yolov8ncnn.YOLOv8Ncnn

class MainActivity : ComponentActivity() {

    private lateinit var yolov8Ncnn: YOLOv8Ncnn
    private var surfaceView: SurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        surfaceView = SurfaceView(this)
        setContentView(surfaceView)

        yolov8Ncnn = YOLOv8Ncnn()

        val loaded = yolov8Ncnn.loadModel(assets, 0, 0, 0) // taskid=0, modelid=0, cpu
        if (!loaded) {
            Toast.makeText(this, "❌ Failed to load YOLOv8 model", Toast.LENGTH_LONG).show()
            return
        }

        Toast.makeText(this, "✅ YOLOv8 model loaded!", Toast.LENGTH_SHORT).show()

        surfaceView?.holder?.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                yolov8Ncnn.setOutputWindow(holder.surface)
                yolov8Ncnn.openCamera(0) // 0 = back camera, 1 = front
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
            override fun surfaceDestroyed(holder: SurfaceHolder) {
                yolov8Ncnn.closeCamera()
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        yolov8Ncnn.closeCamera()
    }
}
