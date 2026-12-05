package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.res.ColorStateList
import android.widget.ProgressBar
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {
    private lateinit var keyBox: EditText
    private lateinit var status: TextView
    private lateinit var logView: TextView
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun shape(fill: Int, stroke: Int, radius: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(fill)
        g.setStroke(dp(1), stroke)
        g.cornerRadius = dp(radius).toFloat()
        return g
    }

    private fun label(t: String, size: Float, color: Int): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size
        v.setTextColor(color)
        return v
    }

    private fun btn(t: String, fill: Int, txt: Int): Button {
        val b = Button(this)
        b.text = t
        b.setTextColor(txt)
        b.background = shape(fill, Color.parseColor("#22d3ee"), 14)
        val lp = LinearLayout.LayoutParams(MATCH, dp(52))
        lp.topMargin = dp(10)
        b.layoutParams = lp
        return b
    }

    private fun refresh() {
        status.text = if (VoiceService.running) "● JARVIS sun rahi hai" else "○ Band hai (logo dabayein)"
    }

    private fun hasMic(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun askMicOrGo() {
        if (!hasMic()) {
            val p = if (Build.VERSION.SDK_INT >= 33)
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            else arrayOf(Manifest.permission.RECORD_AUDIO)
            requestPermissions(p, 1)
        } else go()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = getSharedPreferences("jv", MODE_PRIVATE)
        val cyan = Color.parseColor("#22d3ee")
        val sv = ScrollView(this)
        sv.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#050b1a"), Color.parseColor("#0a1a3a")))
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(48), dp(20), dp(24))
        sv.addView(root)

        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greet = if (h < 12) "Good Morning," else if (h < 17) "Good Afternoon," else "Good Evening,"
        root.addView(label(greet, 16f, Color.parseColor("#7f93b8")))
        root.addView(label("Baby", 30f, Color.WHITE))

        val orb = FrameLayout(this)
        val olp = LinearLayout.LayoutParams(dp(190), dp(190))
        olp.gravity = Gravity.CENTER_HORIZONTAL
        olp.topMargin = dp(24)
        olp.bottomMargin = dp(12)
        orb.layoutParams = olp
        val og = GradientDrawable()
        og.shape = GradientDrawable.OVAL
        og.setColor(Color.parseColor("#0b2a52"))
        og.setStroke(dp(3), cyan)
        orb.background = og
        val gem = label("◆", 64f, cyan)
        gem.gravity = Gravity.CENTER
        orb.addView(gem, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(orb)

        status = label("", 15f, cyan)
        status.gravity = Gravity.CENTER
        root.addView(status, LinearLayout.LayoutParams(MATCH, WRAP))

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(16), dp(16), dp(16))
        card.background = shape(Color.parseColor("#0a1530"), Color.parseColor("#1b3a6b"), 20)
        val clp = LinearLayout.LayoutParams(MATCH, WRAP)
        clp.topMargin = dp(16)
        root.addView(card, clp)

        keyBox = EditText(this)
        keyBox.hint = "Groq API key (gsk_...)"
        keyBox.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        keyBox.setSingleLine(true)
        keyBox.setTextColor(Color.WHITE)
        keyBox.setHintTextColor(Color.GRAY)
        keyBox.setText(prefs.getString("key", ""))
        card.addView(keyBox)
        val start = btn("Save aur Shuru karo", cyan, Color.parseColor("#04202a"))
        val stop = btn("Band karo", Color.parseColor("#10337a"), Color.WHITE)
        card.addView(start)
        card.addView(stop)

        logView = label("", 14f, Color.WHITE)
        logView.setPadding(0, dp(16), 0, 0)
        root.addView(logView)
        showSplash(sv)

        // Key pehle se saved hai to box aur buttons chhupa do
        val saved = prefs.getString("key", "") ?: ""
        val hasKey = saved.length >= 20
        if (hasKey) card.visibility = View.GONE
        refresh()

        VoiceService.log = { s -> runOnUiThread { logView.text = s + "\n\n" + logView.text; refresh() } }

        start.setOnClickListener {
            val k = keyBox.text.toString().trim()
            if (k.length < 20) {
                Toast.makeText(this, "Key poori paste karo (gsk_ se shuru)", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            prefs.edit().putString("key", k).apply()
            Toast.makeText(this, "Key save ho gayi", Toast.LENGTH_SHORT).show()
            card.visibility = View.GONE
            askMicOrGo()
        }
        stop.setOnClickListener {
            stopService(Intent(this, VoiceService::class.java))
            Toast.makeText(this, "Band ho gayi", Toast.LENGTH_SHORT).show()
            status.postDelayed({ refresh() }, 500)
        }

        // Logo dabao: chalao ya band karo
        orb.setOnClickListener {
            if (VoiceService.running) {
                stopService(Intent(this, VoiceService::class.java))
                status.postDelayed({ refresh() }, 500)
            } else {
                val k = prefs.getString("key", "") ?: ""
                if (k.length < 20) card.visibility = View.VISIBLE else askMicOrGo()
            }
        }
        // Logo ko der tak dabao: key badalne ke liye box wapas aa jayega
        orb.setOnLongClickListener {
            card.visibility = View.VISIBLE
            true
        }

        // App khulte hi key saved ho aur mic ki ijazat ho to khud shuru
        if (hasKey && hasMic() && !VoiceService.running) go()
    }

    private fun showSplash(next: View) {
        val cyan = Color.parseColor("#22d3ee")
        val dim = Color.parseColor("#7f93b8")
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setPadding(dp(24), dp(60), dp(24), dp(40))
        box.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#02060f"), Color.parseColor("#06183a")))

        val top = label("INITIALIZING J.A.R.V.I.S.", 13f, dim)
        top.letterSpacing = 0.2f
        top.gravity = Gravity.CENTER
        box.addView(top, LinearLayout.LayoutParams(MATCH, WRAP))

        val orb = FrameLayout(this)
        val olp = LinearLayout.LayoutParams(dp(170), dp(170))
        olp.topMargin = dp(48)
        olp.bottomMargin = dp(36)
        orb.layoutParams = olp
        val og = GradientDrawable()
        og.shape = GradientDrawable.OVAL
        og.setColor(Color.parseColor("#06214a"))
        og.setStroke(dp(3), cyan)
        orb.background = og
        val gem = label("◆", 60f, cyan)
        gem.gravity = Gravity.CENTER
        orb.addView(gem, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        box.addView(orb)

        val title = label("J.A.R.V.I.S.", 34f, Color.WHITE)
        title.letterSpacing = 0.15f
        title.gravity = Gravity.CENTER
        box.addView(title, LinearLayout.LayoutParams(MATCH, WRAP))
        val sub = label("JUST A RATHER VERY INTELLIGENT SYSTEM", 11f, dim)
        sub.letterSpacing = 0.1f
        sub.gravity = Gravity.CENTER
        box.addView(sub, LinearLayout.LayoutParams(MATCH, WRAP))

        val boot = label("SYSTEM BOOTING...", 14f, cyan)
        boot.gravity = Gravity.CENTER
        val blp = LinearLayout.LayoutParams(MATCH, WRAP)
        blp.topMargin = dp(48)
        box.addView(boot, blp)

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 100
        bar.progressTintList = ColorStateList.valueOf(cyan)
        bar.progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#10264a"))
        val barLp = LinearLayout.LayoutParams(MATCH, dp(10))
        barLp.topMargin = dp(12)
        box.addView(bar, barLp)
        val pct = label("0%", 13f, cyan)
        pct.gravity = Gravity.END
        box.addView(pct, LinearLayout.LayoutParams(MATCH, WRAP))

        val names = listOf("CORE", "MEMORY", "NETWORK", "AI MODULES", "SECURITY")
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val states = ArrayList<TextView>()
        for (n in names) {
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            val a = label(n, 9f, Color.WHITE)
            a.gravity = Gravity.CENTER
            val st = label("LOADING", 9f, dim)
            st.gravity = Gravity.CENTER
            col.addView(a)
            col.addView(st)
            states.add(st)
            row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        val rlp = LinearLayout.LayoutParams(MATCH, WRAP)
        rlp.topMargin = dp(36)
        box.addView(row, rlp)

        val prep = label("PREPARING YOUR AI EXPERIENCE", 12f, cyan)
        prep.gravity = Gravity.CENTER
        val plp = LinearLayout.LayoutParams(MATCH, WRAP)
        plp.topMargin = dp(40)
        box.addView(prep, plp)

        setContentView(box)

        val handler = Handler(Looper.getMainLooper())
        var p = 0
        val tick = object : Runnable {
            override fun run() {
                p += 2
                bar.progress = p
                pct.text = "$p%"
                for (i in states.indices) {
                    if (p >= (i + 1) * 20) {
                        states[i].text = "ONLINE ✓"
                        states[i].setTextColor(cyan)
                    }
                }
                if (p < 100) handler.postDelayed(this, 45)
                else handler.postDelayed({ if (!isFinishing) setContentView(next) }, 300)
            }
        }
        handler.post(tick)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(c, p, r)
        if (hasMic()) go()
        else Toast.makeText(this, "Mic ki ijazat chahiye", Toast.LENGTH_LONG).show()
    }

    private fun go() {
        startForegroundService(Intent(this, VoiceService::class.java))
        status.postDelayed({ refresh() }, 1000)
    }
}
