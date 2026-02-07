# Android Hand Capture App (CameraX + YOLOv8 TFLite)

A small Android app built with Jetpack Compose + CameraX for guided hand photo capture (framing overlay), basic quality checks (too dark / blurry), and on-device YOLOv8 inference using a TFLite model. After capture, the app runs detection, draws the top boxes, and shows a preview where you can save or retake.

## What it does
- Camera preview (back camera) with a fixed 4:3 target resolution (1280×960)
- Red rectangle overlay to guide framing
- Captures a photo and corrects orientation using EXIF
- Runs two quality checks:
  - too dark
  - too blurry
- If quality fails: shows an alert and deletes the image
- If quality passes: runs YOLOv8 TFLite inference and draws up to 5 boxes after NMS
- Shows a preview dialog with **Save** / **Retake**

## How detection works (high level)
- The TFLite model outputs normalized boxes + confidence
- `YoloUtils.parseDetections()`:
  - filters by confidence (default `confThreshold = 0.15`)
  - converts normalized coords to pixel coords
  - applies non-max suppression (default `iouThreshold = 0.6`)
  - keeps up to 5 highest-confidence detections
- `YoloUtils.drawDetections()` draws boxes + confidence on the bitmap

You can adjust thresholds in `parseDetections()` if you want stricter/looser filtering.

## Project structure (main pieces)
- `MainActivity.kt`
  - Compose UI + navigation (Home → Camera)
  - CameraX preview + ImageCapture
  - EXIF rotation handling
  - Calls `ImageQualityChecker` and YOLO inference
  - Shows preview dialog with Save/Retake
- `YoloDetector.kt`
  - Loads the TFLite model from assets and runs inference (Float16/Float32 supported)
- `YoloUtils.kt`
  - Parses raw model output, runs NMS, draws detections on the image


## Notes
- This is a prototype-style capture tool: the UI is intentionally simple and centered around repeatable image acquisition.

