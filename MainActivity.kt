package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var keyBox: EditText

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = getSharedPreferences("jv", MODE_PRIVATE)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(40, 100, 40, 40)
        root.setBackgroundColor(Color.parseColor("#050b1a"))
        val title = TextView(this)
        title.text = "J.A.R.V.I.S."
        title.textSize = 28f
        title.setTextColor(Color.parseColor("#22d3ee"))
        keyBox = EditText(this)
        keyBox.hint = "Groq API key (gsk_...)"
        keyBox.setText(prefs.getString("key", ""))
        keyBox.setTextColor(Color.WHITE)
        keyBox.setHintTextColor(Color.GRAY)
        val start = Button(this)
        start.text = "Save aur Shuru karo"
        val stop = Button(this)
        stop.text = "Band karo"
        val log = TextView(this)
        log.setTextColor(Color.WHITE)
        log.setPadding(0, 30, 0, 0)
        root.addView(title); root.addView(keyBox); root.addView(start); root.addView(stop); root.addView(log)
        setContentView(root)
        VoiceService.log = { s -> runOnUiThread { log.text = s + "\n\n" + log.text } }
        start.setOnClickListener {
            prefs.edit().putString("key", keyBox.text.toString().trim()).apply()
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                val p = if (Build.VERSION.SDK_INT >= 33)
                    arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
                else arrayOf(Manifest.permission.RECORD_AUDIO)
                requestPermissions(p, 1)
            } else go()
        }
        stop.setOnClickListener { stopService(Intent(this, VoiceService::class.java)) }
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(c, p, r)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) go()
    }

    private fun go() {
        startForegroundService(Intent(this, VoiceService::class.java))
    }
}
