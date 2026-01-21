package com.programminghut.realtime_object

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.programminghut.realtime_object.ml.SsdMobilenetV11Metadata1
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    lateinit var labels: List<String>

    // Pink-themed colors
    var colors = listOf<Int>(
        Color.parseColor("#FFB6C1"),  // Light Pink
        Color.parseColor("#FFC0CB"),  // Pink
        Color.parseColor("#FF69B4"),  // Hot Pink
        Color.parseColor("#FF1493"),  // Deep Pink
        Color.parseColor("#DB7093"),  // Pale Violet Red
        Color.parseColor("#FFA07A"),  // Light Salmon
        Color.parseColor("#FFB8D9"),  // Baby Pink
        Color.parseColor("#FF77AA")   // Bright Pink
    )

    val paint = Paint()
    lateinit var imageProcessor: ImageProcessor
    lateinit var bitmap: Bitmap
    lateinit var imageView: ImageView
    lateinit var cameraDevice: CameraDevice
    lateinit var handler: Handler
    lateinit var cameraManager: CameraManager
    lateinit var textureView: TextureView
    lateinit var model: SsdMobilenetV11Metadata1

    // Capture button
    private lateinit var captureButton: FloatingActionButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        getPermission()

        labels = FileUtil.loadLabels(this, "labels.txt")
        imageProcessor = ImageProcessor.Builder()
            .add(ResizeOp(300, 300, ResizeOp.ResizeMethod.BILINEAR))
            .build()
        model = SsdMobilenetV11Metadata1.newInstance(this)

        val handlerThread = HandlerThread("videoThread")
        handlerThread.start()
        handler = Handler(handlerThread.looper)

        imageView = findViewById(R.id.imageView)

        // Setup capture button
        captureButton = findViewById(R.id.captureButton)
        captureButton.setOnClickListener {
            captureCurrentFrame()
        }

        textureView = findViewById(R.id.textureView)
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(p0: SurfaceTexture, p1: Int, p2: Int) {
                openCamera()
            }

            override fun onSurfaceTextureSizeChanged(p0: SurfaceTexture, p1: Int, p2: Int) {
                // Do nothing
            }

            override fun onSurfaceTextureDestroyed(p0: SurfaceTexture): Boolean {
                return false
            }

            override fun onSurfaceTextureUpdated(p0: SurfaceTexture) {
                bitmap = textureView.bitmap!!
                var image = TensorImage.fromBitmap(bitmap)
                image = imageProcessor.process(image)

                val outputs = model.process(image)
                val locations = outputs.locationsAsTensorBuffer.floatArray
                val classes = outputs.classesAsTensorBuffer.floatArray
                val scores = outputs.scoresAsTensorBuffer.floatArray
                val numberOfDetections = outputs.numberOfDetectionsAsTensorBuffer.floatArray

                val mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                val canvas = Canvas(mutable)

                val h = mutable.height
                val w = mutable.width

                // Configure paint for better visibility
                paint.textSize = h / 18f
                paint.strokeWidth = h / 100f
                paint.isAntiAlias = true

                // Create text background paint
                val textBgPaint = Paint().apply {
                    color = Color.argb(180, 255, 255, 255)  // Semi-transparent white
                    style = Paint.Style.FILL
                }

                var x: Int
                scores.forEachIndexed { index, fl ->
                    x = index
                    x *= 4
                    if (fl > 0.5) {
                        paint.color = colors[index % colors.size]

                        // Draw bounding box
                        paint.style = Paint.Style.STROKE
                        canvas.drawRect(
                            RectF(
                                locations[x + 1] * w,
                                locations[x] * h,
                                locations[x + 3] * w,
                                locations[x + 2] * h
                            ), paint
                        )

                        // Prepare label text
                        val label = "${labels[classes[index].toInt()]} ${String.format("%.1f", fl)}"
                        val textWidth = paint.measureText(label)
                        val textHeight = paint.textSize

                        // Draw text background for better readability
                        canvas.drawRect(
                            locations[x + 1] * w - 5,
                            locations[x] * h - textHeight - 5,
                            locations[x + 1] * w + textWidth + 10,
                            locations[x] * h + 5,
                            textBgPaint
                        )

                        // Draw label text
                        paint.style = Paint.Style.FILL
                        canvas.drawText(
                            label,
                            locations[x + 1] * w,
                            locations[x] * h,
                            paint
                        )
                    }
                }

                imageView.setImageBitmap(mutable)
            }
        }

        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager

        // Request storage permission for saving photos
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 102)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        model.close()
    }

    @SuppressLint("MissingPermission")
    private fun openCamera() {
        cameraManager.openCamera(
            cameraManager.cameraIdList[0],
            object : CameraDevice.StateCallback() {
                override fun onOpened(p0: CameraDevice) {
                    cameraDevice = p0

                    val surfaceTexture = textureView.surfaceTexture
                    val surface = Surface(surfaceTexture)

                    val captureRequest = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                    captureRequest.addTarget(surface)

                    cameraDevice.createCaptureSession(
                        listOf(surface),
                        object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(p0: CameraCaptureSession) {
                                p0.setRepeatingRequest(captureRequest.build(), null, null)
                            }

                            override fun onConfigureFailed(p0: CameraCaptureSession) {
                                Toast.makeText(
                                    this@MainActivity,
                                    "Camera configuration failed",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        handler
                    )
                }

                override fun onDisconnected(p0: CameraDevice) {
                    cameraDevice.close()
                }

                override fun onError(p0: CameraDevice, p1: Int) {
                    Toast.makeText(
                        this@MainActivity,
                        "Camera error: $p1",
                        Toast.LENGTH_SHORT
                    ).show()
                    cameraDevice.close()
                }
            },
            handler
        )
    }

    private fun getPermission() {
        if (ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 101)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            101 -> { // Camera permission
                if (grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                    getPermission()
                } else {
                    openCamera()
                }
            }
            102 -> { // Storage permission
                if (grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(
                        this,
                        "Storage permission needed to save photos",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun captureCurrentFrame() {
        if (!::bitmap.isInitialized) {
            Toast.makeText(this, "Camera not ready yet", Toast.LENGTH_SHORT).show()
            return
        }

        // Create a unique filename with timestamp
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "RecognitionApp_${timestamp}.jpg"

        // Save the bitmap
        saveBitmapToStorage(bitmap, fileName)

        // Show confirmation
        Toast.makeText(this, "✨ Photo saved: $fileName", Toast.LENGTH_LONG).show()
    }

    @SuppressLint("InlinedApi")
    private fun saveBitmapToStorage(bitmap: Bitmap, fileName: String) {
        try {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,

                        Environment.DIRECTORY_PICTURES + "/PinkVision"
                    )
                }
            }

            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

            uri?.let {
                resolver.openOutputStream(it).use { outputStream ->
                    if (outputStream != null) {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
                        Toast.makeText(
                            this,
                            "📸 Saved to Pictures/PinkVision",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "❌ Failed to save photo", Toast.LENGTH_SHORT).show()
        }
    }
}