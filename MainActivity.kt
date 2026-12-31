package com.belal.aiscreenpredictor

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private lateinit var status: TextView
    private val captureRequest = 41

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 32)
        }
        val heading = TextView(this).apply {
            text = "AI Screen Predictor"
            textSize = 26f
        }
        status = TextView(this).apply {
            text = "প্রস্তুত। শুরু করতে নিচের বাটনে চাপ দিন।"
            textSize = 17f
            setPadding(0, 28, 0, 28)
        }
        val start = Button(this).apply {
            text = "স্ক্রিন পর্যবেক্ষণ শুরু"
            setOnClickListener { requestCapture() }
        }
        val stop = Button(this).apply {
            text = "বন্ধ করুন"
            setOnClickListener {
                ScreenWatchService.stop(this@MainActivity)
                status.text = "পর্যবেক্ষণ বন্ধ হয়েছে।"
            }
        }
        val note = TextView(this).apply {
            text = "নোট: অ্যাপটি স্ক্রিনের পরিবর্তন দেখে সম্ভাব্য সতর্কতা দেয়; ভবিষ্যৎ নিশ্চিতভাবে বলতে পারে না। Android-এর অনুমতি চাইলে স্ক্রিন শেয়ার শুরু করতে সম্মতি দিন।"
            textSize = 14f
            setPadding(0, 24, 0, 0)
        }
        layout.addView(heading); layout.addView(status); layout.addView(start)
        layout.addView(stop); layout.addView(note)
        setContentView(layout)
    }

    private fun requestCapture() {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mgr.createScreenCaptureIntent(), captureRequest)
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequest && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenWatchService::class.java).apply {
                putExtra("resultCode", resultCode)
                putExtra("resultData", data)
            }
            startForegroundService(service)
            status.text = "স্ক্রিন পর্যবেক্ষণ চলছে। পরিবর্তন হলে ভয়েস অ্যালার্ট দেবে।"
        } else if (requestCode == captureRequest) {
            status.text = "স্ক্রিন পর্যবেক্ষণের অনুমতি দেওয়া হয়নি।"
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts?.language = Locale("bn", "BD")
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
