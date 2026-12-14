package com.twix.app

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var pick: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pick = Button(this).apply { text = "Anime clip chuno" }
        status = TextView(this).apply { textSize = 18f }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(pick)
            addView(status)
        }
        setContentView(layout)
        pick.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "video/*"
            }
            startActivityForResult(intent, 1)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode == 1 && resultCode == RESULT_OK) analyze(uri)
    }

    private fun analyze(uri: Uri) {
        pick.isEnabled = false
        status.text = "Shuru ho raha hai..."
        Thread {
            val result = try {
                findDeadFrames(uri)
            } catch (e: Exception) {
                "Error: ${e.message}"
            }
            runOnUiThread {
                status.text = result
                pick.isEnabled = true
            }
        }.start()
    }

    private fun findDeadFrames(uri: Uri): String {
        val video = MediaMetadataRetriever()
        try {
            video.setDataSource(this, uri)
            val total = video.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT
            )?.toInt() ?: return "Frame count nahi mila"
            val kept = mutableListOf<Int>()
            var last: IntArray? = null
            for (i in 0 until total) {
                val frame = video.getFrameAtIndex(i) ?: continue
                val current = signature(frame)
                frame.recycle()
                val previous = last
                if (previous == null || difference(previous, current) > THRESHOLD) {
                    kept.add(i)
                    last = current
                }
                if (i % 5 == 0) runOnUiThread { status.text = "Frame ${i + 1} / $total" }
            }
            return "Total frames: $total\nAsli frames: ${kept.size}\nDead frames: ${total - kept.size}"
        } finally {
            video.release()
        }
    }

    // Chhoti grayscale copy, taaki compare tez ho
    private fun signature(frame: Bitmap): IntArray {
        val small = Bitmap.createScaledBitmap(frame, 64, 36, true)
        val pixels = IntArray(64 * 36)
        small.getPixels(pixels, 0, 64, 0, 0, 64, 36)
        if (small !== frame) small.recycle()
        return IntArray(pixels.size) {
            val p = pixels[it]
            (((p shr 16) and 255) * 30 + ((p shr 8) and 255) * 59 + (p and 255) * 11) / 100
        }
    }

    private fun difference(a: IntArray, b: IntArray): Double {
        var sum = 0L
        for (i in a.indices) sum += abs(a[i] - b[i])
        return sum.toDouble() / a.size
    }

    companion object {
        // Zyada frames hat rahe hon to kam karo, kam hat rahe hon to badhao
        private const val THRESHOLD = 1.5
    }
}
