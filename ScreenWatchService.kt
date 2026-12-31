package com.belal.aiscreenpredictor

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.speech.tts.TextToSpeech
import java.util.Locale

class ScreenWatchService : Service(), TextToSpeech.OnInitListener {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var tts: TextToSpeech? = null
    private var lastSignature: Long? = null
    private var lastSpoken = 0L
    private lateinit var handler: Handler
    private var width = 720
    private var height = 1280

    override fun onCreate() {
        super.onCreate()
        val thread = HandlerThread("screen-watch").apply { start() }
        handler = Handler(thread.looper)
        tts = TextToSpeech(this, this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("AI Screen Predictor")
            .setContentText("স্ক্রিন পর্যবেক্ষণ চলছে")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
        startForeground(7, notification)
        val code = intent?.getIntExtra("resultCode", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= 33)
            intent?.getParcelableExtra("resultData", Intent::class.java)
        else @Suppress("DEPRECATION") (intent?.getParcelableExtra("resultData"))
        if (code == Activity.RESULT_OK && data != null) beginCapture(code, data)
        return START_NOT_STICKY
    }

    private fun beginCapture(code: Int, data: Intent) {
        val metrics = resources.displayMetrics
        width = metrics.widthPixels
        height = metrics.heightPixels
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mgr.getMediaProjection(code, data)
        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection?.createVirtualDisplay(
            "AIScreenPredictor", width, height, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, handler
        )
        handler.postDelayed(sampleTask, 10_000)
    }

    private val sampleTask = object : Runnable {
        override fun run() {
            val image = reader?.acquireLatestImage()
            if (image != null) {
                try {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    var hash = 1125899906842597L
                    val step = maxOf(4, buffer.capacity() / 500)
                    var i = 0
                    while (i < buffer.capacity()) {
                        hash = 31 * hash + buffer.get(i).toInt()
                        i += step
                    }
                    val previous = lastSignature
                    lastSignature = hash
                    val now = System.currentTimeMillis()
                    if (previous != null && previous != hash && now - lastSpoken > 9000) {
                        lastSpoken = now
                        speak("স্ক্রিনে পরিবর্তন শনাক্ত হয়েছে। পরবর্তী কয়েক সেকেন্ডে নতুন মেনু, বার্তা অথবা গেমের দৃশ্য আসতে পারে।")
                    }
                } finally { image.close() }
            }
            handler.postDelayed(this, 10_000)
        }
    }

    private fun speak(message: String) {
        tts?.language = Locale("bn", "BD")
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "screen-change")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("bn", "BD")
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "Screen observation", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        virtualDisplay?.release()
        reader?.close()
        projection?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "screen_predictor"
        fun stop(context: Context) { context.stopService(Intent(context, ScreenWatchService::class.java)) }
    }
}
