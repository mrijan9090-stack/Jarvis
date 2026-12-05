package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

class MainActivity : Activity() {
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val cyan = Color.parseColor("#22d3ee")
    private val dim = Color.parseColor("#7f93b8")
    private val green = Color.parseColor("#34d399")
    private val orange = Color.parseColor("#fbbf24")
    private val dark = Color.parseColor("#04202a")

    private val prefs by lazy { getSharedPreferences("jv", MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())

    private var tab = 0
    private var content: FrameLayout? = null
    private val navItems = ArrayList<TextView>()
    private var statusView: TextView? = null
    private var logView: TextView? = null
    private var logText = ""
    private var chatContainer: LinearLayout? = null
    private var chatScroll: ScrollView? = null
    private val chatLog = ArrayList<Pair<String, String>>()
    private val models = listOf(
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "llama-3.3-70b-versatile",
        "llama-3.1-8b-instant"
    )
    private val SYS = "Tum JARVIS ho, ek natural insani andaaz wala assistant. " +
        "User ko pyar se 'baby' bulao. Roman Urdu/Hinglish mein chhote aur saaf jawab do."

    // ---------- helpers ----------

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
        b.background = shape(fill, cyan, 14)
        val lp = LinearLayout.LayoutParams(MATCH, dp(52))
        lp.topMargin = dp(10)
        b.layoutParams = lp
        return b
    }

    private fun lp(w: Int, h: Int, top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        p.topMargin = dp(top)
        return p
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(16), dp(16), dp(16), dp(16))
        c.background = shape(Color.parseColor("#0a1530"), Color.parseColor("#1b3a6b"), 20)
        return c
    }

    private fun column(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(20), dp(40), dp(20), dp(16))
        return c
    }

    private fun scrollOf(root: LinearLayout): ScrollView {
        val sv = ScrollView(this)
        sv.addView(root)
        return sv
    }

    private fun tile(title: String, value: String, valueColor: Int): LinearLayout {
        val t = LinearLayout(this)
        t.orientation = LinearLayout.VERTICAL
        t.setPadding(dp(12), dp(12), dp(12), dp(12))
        t.background = shape(Color.parseColor("#0d1d3d"), Color.parseColor("#1b3a6b"), 14)
        t.addView(label(title, 10f, dim))
        t.addView(label(value, 20f, valueColor))
        return t
    }

    private fun tileRow(vararg tiles: View): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        for ((i, t) in tiles.withIndex()) {
            val p = LinearLayout.LayoutParams(0, WRAP, 1f)
            if (i > 0) p.leftMargin = dp(8)
            r.addView(t, p)
        }
        return r
    }

    private fun hasKey(): Boolean = (prefs.getString("key", "") ?: "").length >= 20

    private fun model(): String = prefs.getString("model", models[0]) ?: models[0]

    private fun hasMic(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun batteryPct(): Int {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return if (l < 0 || s <= 0) -1 else l * 100 / s
    }

    private fun batteryTemp(): String {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        return if (t < 0) "--" else "${t / 10f}°C"
    }

    private fun memUsed(): Int {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        if (mi.totalMem <= 0L) return 0
        return (100L - (mi.availMem * 100L / mi.totalMem)).toInt()
    }

    private fun refresh() {
        val on = VoiceService.running
        statusView?.text = if (on) "● JARVIS sun rahi hai" else "○ Band hai (logo dabayein)"
        if (navItems.size == 5) navItems[2].setTextColor(if (on) green else cyan)
    }

    // ---------- voice service control ----------

    private fun askMicOrGo() {
        if (!hasMic()) {
            val p = if (Build.VERSION.SDK_INT >= 33)
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            else arrayOf(Manifest.permission.RECORD_AUDIO)
            requestPermissions(p, 1)
        } else go()
    }

    private fun go() {
        startForegroundService(Intent(this, VoiceService::class.java))
        ui.postDelayed({ refresh() }, 1000)
    }

    private fun toggleVoice() {
        if (VoiceService.running) {
            stopService(Intent(this, VoiceService::class.java))
            Toast.makeText(this, "Band ho gayi", Toast.LENGTH_SHORT).show()
            ui.postDelayed({ refresh() }, 600)
        } else if (!hasKey()) {
            Toast.makeText(this, "Pehle Groq API key daalo", Toast.LENGTH_LONG).show()
            show(0)
        } else {
            askMicOrGo()
        }
    }

    // ---------- API key card ----------

    private fun keyCard(onSaved: () -> Unit): LinearLayout {
        val c = card()
        c.addView(label("Groq API key", 14f, Color.WHITE))
        val et = EditText(this)
        et.hint = "Groq API key (gsk_...)"
        et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        et.setSingleLine(true)
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(Color.GRAY)
        c.addView(et)
        val save = btn("Save aur Shuru karo", cyan, dark)
        save.setOnClickListener {
            val k = et.text.toString().trim()
            if (k.length < 20) {
                Toast.makeText(this, "Key poori paste karo (gsk_ se shuru)", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            prefs.edit().putString("key", k).apply()
            Toast.makeText(this, "Key save ho gayi", Toast.LENGTH_SHORT).show()
            onSaved()
            askMicOrGo()
        }
        c.addView(save)
        return c
    }

    // ---------- screens ----------

    private fun commandScreen(): View {
        val root = column()
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greet = if (h < 12) "Good Morning," else if (h < 17) "Good Afternoon," else "Good Evening,"
        root.addView(label(greet, 16f, dim))
        root.addView(label(prefs.getString("name", "Baby") ?: "Baby", 30f, Color.WHITE))

        val orb = FrameLayout(this)
        val olp = LinearLayout.LayoutParams(dp(170), dp(170))
        olp.gravity = Gravity.CENTER_HORIZONTAL
        olp.topMargin = dp(20)
        olp.bottomMargin = dp(10)
        orb.layoutParams = olp
        val og = GradientDrawable()
        og.shape = GradientDrawable.OVAL
        og.setColor(Color.parseColor("#0b2a52"))
        og.setStroke(dp(3), cyan)
        orb.background = og
        val gem = label("◆", 60f, cyan)
        gem.gravity = Gravity.CENTER
        orb.addView(gem, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        orb.setOnClickListener { toggleVoice() }
        root.addView(orb)

        val st = label("", 15f, cyan)
        st.gravity = Gravity.CENTER
        statusView = st
        root.addView(st, lp(MATCH, WRAP))

        if (!hasKey()) root.addView(keyCard { show(0) }, lp(MATCH, WRAP, 16))

        // Today's briefing
        val brief = card()
        brief.addView(label("TODAY'S BRIEFING", 13f, cyan))
        brief.addView(tileRow(tile("MEETINGS", "0", Color.WHITE), tile("EMAILS", "0", Color.WHITE)), lp(MATCH, WRAP, 10))
        brief.addView(tileRow(tile("TASKS", "0", Color.WHITE), tile("REMINDERS", "0", Color.WHITE)), lp(MATCH, WRAP, 8))
        brief.addView(label("Calendar aur Email abhi connect nahi hain", 11f, dim), lp(WRAP, WRAP, 8))
        root.addView(brief, lp(MATCH, WRAP, 16))

        // Live intelligence
        val live = card()
        live.addView(label("LIVE INTELLIGENCE", 13f, cyan))
        val b = batteryPct()
        live.addView(tileRow(
            tile("BATTERY", if (b < 0) "--" else "$b%", if (b in 0..20) orange else green),
            tile("MEMORY", "${memUsed()}%", Color.WHITE)
        ), lp(MATCH, WRAP, 10))
        live.addView(tileRow(
            tile("TEMPERATURE", batteryTemp(), Color.WHITE),
            tile("VOICE", if (VoiceService.running) "ON" else "OFF", if (VoiceService.running) green else dim)
        ), lp(MATCH, WRAP, 8))
        root.addView(live, lp(MATCH, WRAP, 16))

        // Quick actions
        val qa = card()
        qa.addView(label("QUICK ACTIONS", 13f, cyan))
        val t1 = tile("TALK", "🎙", Color.WHITE)
        val t2 = tile("CHAT", "💬", Color.WHITE)
        val t3 = tile("AI CORE", "🧠", Color.WHITE)
        t1.setOnClickListener { toggleVoice() }
        t2.setOnClickListener { show(1) }
        t3.setOnClickListener { show(3) }
        qa.addView(tileRow(t1, t2, t3), lp(MATCH, WRAP, 10))
        root.addView(qa, lp(MATCH, WRAP, 16))
        root.addView(socialCard(), lp(MATCH, WRAP, 16))

        // Live log
        val lg = label(logText, 12f, Color.WHITE)
        logView = lg
        val lc = card()
        lc.addView(label("LIVE LOG", 13f, cyan))
        lc.addView(lg, lp(MATCH, WRAP, 8))
        root.addView(lc, lp(MATCH, WRAP, 16))

        return scrollOf(root)
    }

    private fun openUrl(url: String, pkg: String?) {
        try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            if (pkg != null) i.setPackage(pkg)
            startActivity(i)
        } catch (e: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e2: Exception) {
                Toast.makeText(this, "App ya browser nahi mila", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun socialCard(): LinearLayout {
        val c = card()
        c.addView(label("SOCIAL APPS", 13f, cyan))
        val apps = listOf(
            Triple("WHATSAPP", "https://wa.me/", "com.whatsapp"),
            Triple("INSTAGRAM", "https://instagram.com", "com.instagram.android"),
            Triple("FACEBOOK", "https://facebook.com", "com.facebook.katana"),
            Triple("YOUTUBE", "https://youtube.com", "com.google.android.youtube"),
            Triple("TELEGRAM", "https://t.me", "org.telegram.messenger"),
            Triple("X (TWITTER)", "https://x.com", "com.twitter.android"),
            Triple("TIKTOK", "https://tiktok.com", "com.zhiliaoapp.musically"),
            Triple("SNAPCHAT", "https://snapchat.com", "com.snapchat.android")
        )
        var idx = 0
        while (idx < apps.size) {
            val tiles = ArrayList<View>()
            for (j in idx until minOf(idx + 2, apps.size)) {
                val a = apps[j]
                val t = tile(a.first, "↗", cyan)
                t.setOnClickListener { openUrl(a.second, a.third) }
                tiles.add(t)
            }
            c.addView(tileRow(*tiles.toTypedArray()), lp(MATCH, WRAP, 8))
            idx += 2
        }

        c.addView(label("WhatsApp message", 12f, dim), lp(WRAP, WRAP, 14))
        val num = EditText(this)
        num.hint = "Number (country code ke saath, jaise 923001234567)"
        num.inputType = InputType.TYPE_CLASS_PHONE
        num.setTextColor(Color.WHITE)
        num.setHintTextColor(Color.GRAY)
        c.addView(num)
        val msg = EditText(this)
        msg.hint = "Message"
        msg.setTextColor(Color.WHITE)
        msg.setHintTextColor(Color.GRAY)
        c.addView(msg)
        val send = btn("WhatsApp par bhejo", cyan, dark)
        send.setOnClickListener {
            val d = num.text.toString().filter { it.isDigit() }
            openUrl("https://wa.me/" + d + "?text=" + Uri.encode(msg.text.toString()), "com.whatsapp")
        }
        c.addView(send)
        c.addView(label("WhatsApp khulega, bhejne ke liye wahan Send dabana hoga.", 11f, dim), lp(WRAP, WRAP, 6))
        return c
    }

    private fun bubble(role: String, text: String): TextView {
        val me = role == "me"
        val v = label(text, 15f, if (me) dark else Color.WHITE)
        v.setPadding(dp(14), dp(10), dp(14), dp(10))
        v.background = shape(
            if (me) cyan else Color.parseColor("#10264a"),
            if (me) cyan else Color.parseColor("#1b3a6b"), 16
        )
        v.maxWidth = dp(280)
        val p = LinearLayout.LayoutParams(WRAP, WRAP)
        p.topMargin = dp(8)
        p.gravity = if (me) Gravity.END else Gravity.START
        v.layoutParams = p
        v.setOnLongClickListener {
            val i = Intent(Intent.ACTION_SEND)
            i.type = "text/plain"
            i.putExtra(Intent.EXTRA_TEXT, text)
            startActivity(Intent.createChooser(i, "Share karo"))
            true
        }
        return v
    }

    private fun addBubble(role: String, text: String) {
        chatLog.add(Pair(role, text))
        val box = chatContainer
        if (box != null) {
            box.addView(bubble(role, text))
            chatScroll?.post { chatScroll?.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun askGroq() {
        val key = prefs.getString("key", "") ?: ""
        val mdl = model()
        val recent = ArrayList(chatLog.takeLast(20))
        Thread {
            try {
                val msgs = JSONArray()
                msgs.put(JSONObject().put("role", "system").put("content", SYS))
                for (m in recent) {
                    msgs.put(JSONObject()
                        .put("role", if (m.first == "me") "user" else "assistant")
                        .put("content", m.second))
                }
                val body = JSONObject().put("model", mdl).put("messages", msgs)
                val conn = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Authorization", "Bearer " + key)
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val txt = stream.bufferedReader().use { it.readText() }
                if (code in 200..299) {
                    val reply = JSONObject(txt).getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").optString("content", "").trim()
                    runOnUiThread { addBubble("ai", if (reply.isEmpty()) "(khali jawab)" else reply) }
                } else {
                    runOnUiThread { addBubble("ai", "Error " + code + ": " + txt.take(200)) }
                }
            } catch (e: Exception) {
                runOnUiThread { addBubble("ai", "Error: " + (e.message ?: "network")) }
            }
        }.start()
    }

    private fun chatScreen(): View {
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.setPadding(dp(12), dp(40), dp(12), dp(8))
        outer.addView(label("Chat", 26f, Color.WHITE))

        val sc = ScrollView(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        sc.addView(box)
        outer.addView(sc, LinearLayout.LayoutParams(MATCH, 0, 1f))
        chatContainer = box
        chatScroll = sc
        for (m in chatLog) box.addView(bubble(m.first, m.second))
        if (chatLog.isEmpty()) box.addView(label("Kuch bhi poochho...", 14f, dim))

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val et = EditText(this)
        et.hint = "Message likho..."
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(Color.GRAY)
        et.maxLines = 4
        row.addView(et, LinearLayout.LayoutParams(0, WRAP, 1f))
        val send = Button(this)
        send.text = "Send"
        send.setTextColor(dark)
        send.background = shape(cyan, cyan, 14)
        send.setOnClickListener {
            val t = et.text.toString().trim()
            if (t.isEmpty()) return@setOnClickListener
            if (!hasKey()) {
                Toast.makeText(this, "Pehle Groq API key daalo", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            et.setText("")
            addBubble("me", t)
            askGroq()
        }
        val slp = LinearLayout.LayoutParams(WRAP, dp(48))
        slp.leftMargin = dp(8)
        row.addView(send, slp)
        outer.addView(row, lp(MATCH, WRAP, 8))
        return outer
    }

    private fun aiCoreScreen(): View {
        val root = column()
        root.addView(label("AI Core", 26f, Color.WHITE))
        root.addView(label("Tumhara AI brain aur model control", 13f, dim))

        val active = card()
        active.addView(label("ACTIVE MODEL", 11f, cyan))
        active.addView(label(model(), 18f, Color.WHITE))
        active.addView(
            label(if (hasKey()) "● Online • Groq" else "○ Key nahi hai • Groq", 13f, if (hasKey()) green else orange),
            lp(WRAP, WRAP, 6)
        )
        root.addView(active, lp(MATCH, WRAP, 16))

        val pick = card()
        pick.addView(label("Select Groq model", 14f, Color.WHITE))
        for (m in models) {
            val isOn = m == model()
            val r = label((if (isOn) "◉  " else "○  ") + m + (if (isOn) "   ACTIVE" else ""), 15f, if (isOn) orange else Color.WHITE)
            r.setPadding(0, dp(12), 0, dp(12))
            r.setOnClickListener {
                prefs.edit().putString("model", m).apply()
                show(3)
            }
            pick.addView(r)
        }
        pick.addView(label("Yeh model Chat ke liye hai. Voice (mic) wali JARVIS apna alag model use karti hai.", 11f, dim))
        root.addView(pick, lp(MATCH, WRAP, 16))

        val keySec = card()
        keySec.addView(label("API key", 14f, Color.WHITE))
        val k = prefs.getString("key", "") ?: ""
        keySec.addView(label(if (hasKey()) "Saved ✓ (…" + k.takeLast(4) + ")" else "Nahi hai", 13f, dim), lp(WRAP, WRAP, 4))
        val kb = btn("Key badlo", Color.parseColor("#10337a"), Color.WHITE)
        val kc = keyCard { show(3) }
        kc.visibility = View.GONE
        kb.setOnClickListener { kc.visibility = View.VISIBLE }
        keySec.addView(kb)
        keySec.addView(kc, lp(MATCH, WRAP, 10))
        root.addView(keySec, lp(MATCH, WRAP, 16))

        return scrollOf(root)
    }

    private fun profileScreen(): View {
        val root = column()
        root.addView(label("Profile", 26f, Color.WHITE))

        val c = card()
        c.addView(label("Tumhara naam", 14f, Color.WHITE))
        val et = EditText(this)
        et.setText(prefs.getString("name", "Baby"))
        et.setSingleLine(true)
        et.setTextColor(Color.WHITE)
        c.addView(et)
        val save = btn("Naam save karo", cyan, dark)
        save.setOnClickListener {
            val n = et.text.toString().trim()
            if (n.isNotEmpty()) {
                prefs.edit().putString("name", n).apply()
                Toast.makeText(this, "Naam save ho gaya", Toast.LENGTH_SHORT).show()
            }
        }
        c.addView(save)
        root.addView(c, lp(MATCH, WRAP, 16))

        val c2 = card()
        c2.addView(label("Key hatao", 14f, Color.WHITE))
        c2.addView(label("Saved Groq key mita kar JARVIS band kar degi.", 12f, dim), lp(WRAP, WRAP, 4))
        val reset = btn("Key mita do", Color.parseColor("#7a1020"), Color.WHITE)
        reset.setOnClickListener {
            stopService(Intent(this, VoiceService::class.java))
            prefs.edit().remove("key").apply()
            Toast.makeText(this, "Key mita di", Toast.LENGTH_SHORT).show()
            show(4)
        }
        c2.addView(reset)
        root.addView(c2, lp(MATCH, WRAP, 16))

        root.addView(label("J.A.R.V.I.S.  v2", 12f, dim), lp(WRAP, WRAP, 24))
        return scrollOf(root)
    }

    // ---------- navigation ----------

    private fun show(i: Int) {
        tab = i
        chatContainer = null
        chatScroll = null
        logView = null
        statusView = null
        val fl = content ?: return
        fl.removeAllViews()
        fl.addView(when (i) {
            0 -> commandScreen()
            1 -> chatScreen()
            3 -> aiCoreScreen()
            else -> profileScreen()
        })
        for ((k, tv) in navItems.withIndex()) {
            if (k != 2) tv.setTextColor(if (k == i) cyan else dim)
        }
        refresh()
    }

    private fun buildMain(): View {
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#050b1a"), Color.parseColor("#0a1a3a")))
        val fl = FrameLayout(this)
        content = fl
        outer.addView(fl, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(Color.parseColor("#08122a"))
        nav.setPadding(dp(4), dp(6), dp(4), dp(6))
        navItems.clear()
        val specs = listOf("⬡" to "COMMAND", "💬" to "CHAT", "🎙" to "TALK", "▦" to "AI CORE", "☺" to "PROFILE")
        for ((i, s) in specs.withIndex()) {
            val tv = TextView(this)
            tv.text = s.first + "\n" + s.second
            tv.textSize = 11f
            tv.gravity = Gravity.CENTER
            tv.setPadding(0, dp(6), 0, dp(6))
            tv.setTextColor(dim)
            tv.setOnClickListener { if (i == 2) toggleVoice() else show(i) }
            navItems.add(tv)
            nav.addView(tv, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        outer.addView(nav, LinearLayout.LayoutParams(MATCH, WRAP))
        show(0)
        return outer
    }

    // ---------- boot screen ----------

    private fun showSplash(next: View) {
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
        box.addView(boot, lp(MATCH, WRAP, 48))

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 100
        bar.progressTintList = ColorStateList.valueOf(cyan)
        bar.progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#10264a"))
        box.addView(bar, lp(MATCH, dp(10), 12))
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
        box.addView(row, lp(MATCH, WRAP, 36))

        val prep = label("PREPARING YOUR AI EXPERIENCE", 12f, cyan)
        prep.gravity = Gravity.CENTER
        box.addView(prep, lp(MATCH, WRAP, 40))

        setContentView(box)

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
                if (p < 100) ui.postDelayed(this, 45)
                else ui.postDelayed({ if (!isFinishing) setContentView(next) }, 300)
            }
        }
        ui.post(tick)
    }

    // ---------- lifecycle ----------

    private fun needPerms(): Array<String> {
        val l = ArrayList<String>()
        if (!hasMic()) l.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) l.add(Manifest.permission.POST_NOTIFICATIONS)
        return l.toTypedArray()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        VoiceService.log = { s ->
            runOnUiThread {
                logText = (s + "\n\n" + logText).take(2000)
                logView?.text = logText
                refresh()
            }
        }
        showSplash(buildMain())
        val need = needPerms()
        if (need.isNotEmpty()) requestPermissions(need, 1)
        else if (hasKey() && !VoiceService.running) go()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(c, p, r)
        if (!hasMic()) Toast.makeText(this, "Mic ki ijazat chahiye", Toast.LENGTH_LONG).show()
        else if (hasKey()) go()
    }
}
