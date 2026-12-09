package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.provider.Settings
import android.provider.CalendarContract
import android.content.ContentUris
import android.speech.tts.TextToSpeech
import android.os.PowerManager
import android.widget.SeekBar
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.graphics.Canvas
import android.provider.MediaStore
import android.media.MediaPlayer
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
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

object JvCfg {
    @Volatile var model: String = "openai/gpt-oss-120b"
    const val STT = "whisper-large-v3"

    private fun sp(c: Context) = c.getSharedPreferences("jv", Context.MODE_PRIVATE)

    fun chatPrompt(c: Context): String {
        val p = sp(c)
        val name = p.getString("ai_name", "MYRA") ?: "MYRA"
        val base = when (p.getString("soul", "friend")) {
            "friend" -> "Tum user ki helpful AI dost ho. Saaf, respectful aur friendly Roman Urdu mein baat karo."
            "funny" -> "Tum ek mazaakiya, shararti aur expressive AI dost ho. Halka phulka mazaaq, playful teasing aur kabhi kabhi nakhray ya halka gussa natural andaaz mein dikhao, magar hamesha izzat aur hudood ka khayal rakho."
            "pro" -> "Tum ek samajhdar professional assistant ho. Seedhe, saaf aur adab se jawab do."
            else -> "Tum user ki madadgar aur mazaakiya AI dost ho. Izzat aur dosti ke saath, seedhi aur natural Roman Urdu/Hindi mein baat karo."
        }
        val extra = (p.getString("soul_extra", "") ?: "").trim()
        return "Tumhara naam " + name + " hai. " + base +
            " Kabhi ashleel ya explicit baat nahi. Roman Urdu/Hinglish mein chhote jawab do (1 se 3 jumle). " +
            "Kaam ki baat (info, tasks, reminders) sahi aur saaf batao. WhatsApp ka zikr ya use kabhi mat karo. " +
            "App ke zariye tum sach mein ye kar sakti ho: Dialer mein number kholna (user khud Call dabaye), YouTube/Instagram/Telegram/Facebook/X kholna, internet search, mausam, khabrein, yaad rakhna, reminders (jaise kal subah 8:30 baje), Telegram/Facebook/X par post (poochkar), YouTube aur Instagram ke aankde. Jo kaam in mein nahi hai (jaise video banakar upload karna, reel post karna) uske liye saaf kaho ke ye abhi mujhse nahi hota, kabhi jhooth mat bolo ke kar diya. Kisi kaam se bevajah mana mat karo. " +
            "Har jawab ki shuruaat ek bhaav-tag se karo: [खुश] [हँसी] [उदास] [सामान्य]. " +
            "Baat ke mood ke hisaab se natural bhaav rakho. Tag ke alawa koi bracket mat lagao. " +
            (if (extra.isEmpty()) "" else "Extra hidayat: " + extra + ". ") + JvStore.memoryText(c)
    }

    fun voicePrompt(c: Context): String {
        val p = sp(c)
        val name = p.getString("ai_name", "MYRA") ?: "MYRA"
        val base = when (p.getString("soul", "friend")) {
            "friend" -> "तुम यूज़र की मददगार AI दोस्त हो। साफ़, सम्मानजनक और दोस्ताना हिंदी में बात करो।"
            "funny" -> "तुम मज़ाकिया, शरारती और expressive AI दोस्त हो। हल्का-फुल्का मज़ाक, playful teasing, कभी-कभी नखरे या हल्का गुस्सा स्वाभाविक ढंग से दिखाओ, लेकिन हमेशा सम्मान और सीमाओं का ध्यान रखो।"
            "pro" -> "तुम एक समझदार प्रोफ़ेशनल असिस्टेंट हो। सीधे, साफ़ और अदब से जवाब दो।"
            else -> "तुम यूज़र की मददगार और मज़ाकिया AI दोस्त हो। सम्मान और दोस्ताना अंदाज़ में, सरल और स्वाभाविक हिंदी में बात करो।"
        }
        val extra = (p.getString("soul_extra", "") ?: "").trim()
        return "तुम्हारा नाम " + name + " है। " + base +
            " कभी अश्लील या explicit बात नहीं। जवाब हमेशा देवनागरी हिंदी में, एक दोस्ताना AI assistant की साफ़ और स्वाभाविक बोलचाल में, " +
            "1 से 3 छोटे वाक्यों में दो, क्योंकि जवाब बोला जाएगा। emoji, markdown, तारे या लिस्ट इस्तेमाल मत करो। " +
            "काम की बात सही और साफ़ बताओ। WhatsApp का ज़िक्र या इस्तेमाल कभी मत करो। " +
            "ऐप के ज़रिए तुम सच में ये कर सकती हो: डायलर में नंबर खोलना (यूज़र खुद Call दबाए), YouTube/Instagram/Telegram/Facebook/X खोलना, इंटरनेट सर्च, मौसम, खबरें, याद रखना, रिमाइंडर, चुनी हुई MP4 को YouTube पर private upload, public HTTPS URL से Facebook Page video और Instagram Reel publish, Telegram/Facebook/X पर पोस्ट और YouTube/Instagram के आँकड़े। हर पोस्ट या upload यूज़र के button दबाने और valid API permissions के बाद ही होता है। जो काम इनमें नहीं है (जैसे Google Ads campaign launch करना) उसके लिए साफ़ कहो कि ये अभी मुझसे नहीं होता, और कभी झूठ मत बोलो कि कर दिया। किसी काम से बेवजह मना मत करो। " +
            "हर जवाब की शुरुआत एक भाव-टैग से करो: [खुश] [हँसी] [उदास] [सामान्य]। " +
            "बातचीत के मूड के हिसाब से स्वाभाविक भाव रखो। टैग के अलावा कोई ब्रैकेट मत लगाओ। " +
            (if (extra.isEmpty()) "" else "अतिरिक्त हिदायत: " + extra + "। ") + JvStore.memoryText(c)
    }
}

object JvStore {
    fun load(c: Context, name: String): JSONArray {
        val s = c.getSharedPreferences("jv", Context.MODE_PRIVATE).getString(name, "[]") ?: "[]"
        return try { JSONArray(s) } catch (e: Exception) { JSONArray() }
    }

    fun save(c: Context, name: String, a: JSONArray) {
        c.getSharedPreferences("jv", Context.MODE_PRIVATE).edit().putString(name, a.toString()).apply()
    }

    fun hist(c: Context, role: String, text: String) {
        val a = load(c, "hist")
        a.put(JSONObject().put("r", role).put("x", text).put("t", System.currentTimeMillis()))
        val out = JSONArray()
        val start = Math.max(0, a.length() - 200)
        for (i in start until a.length()) out.put(a.get(i))
        save(c, "hist", out)
    }

    fun addMem(c: Context, text: String) {
        val a = load(c, "memory")
        a.put(text)
        save(c, "memory", a)
    }

    fun memoryText(c: Context): String {
        val a = load(c, "memory")
        if (a.length() == 0) return ""
        val sb = StringBuilder("User ke bare mein yaad rakhi baatein: ")
        for (i in 0 until a.length()) {
            if (i > 0) sb.append(" | ")
            sb.append(a.optString(i))
        }
        return sb.toString()
    }
}

class NotifService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            val apps = mapOf(
                "com.instagram.android" to "Instagram",
                "com.facebook.katana" to "Facebook",
                "com.facebook.orca" to "Messenger",
                "org.telegram.messenger" to "Telegram",
                "com.twitter.android" to "X",
                "com.zhiliaoapp.musically" to "TikTok",
                "com.snapchat.android" to "Snapchat"
            )
            val name = apps[sbn.packageName] ?: return
            val ex = sbn.notification.extras
            val title = ex.getCharSequence("android.title")?.toString() ?: ""
            val text = ex.getCharSequence("android.text")?.toString() ?: ""
            if (title.isEmpty() && text.isEmpty()) return
            val old = JvStore.load(this, "inbox")
            val out = JSONArray()
            out.put(JSONObject().put("app", name).put("title", title).put("text", text).put("t", System.currentTimeMillis()))
            var i = 0
            while (i < old.length() && out.length() < 30) {
                out.put(old.get(i))
                i++
            }
            JvStore.save(this, "inbox", out)
        } catch (e: Exception) {
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val text = i.getStringExtra("text") ?: "Reminder"
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("jv_rem", "Reminders", NotificationManager.IMPORTANCE_HIGH))
        }
        val n = Notification.Builder(c, "jv_rem")
            .setContentTitle("JARVIS Reminder")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100000L).toInt(), n)
    }
}

class MainActivity : Activity() {
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val cyan: Int get() = styleColor()
    private val dim = Color.parseColor("#8fb3a3")
    private val green = Color.parseColor("#34d399")
    private val orange = Color.parseColor("#fbbf24")
    private val dark = Color.parseColor("#04202a")

    private val prefs by lazy { getSharedPreferences("jv", MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())

    private var tab = 0
    private var content: FrameLayout? = null
    private val navIcons = ArrayList<TextView>()
    private val navLabels = ArrayList<TextView>()
    private val tabScreens = intArrayOf(0, 1, 11, 12, 13)
    private var orbRef: OrbView? = null
    private var briefBox: LinearLayout? = null
    private var briefExpanded = false
    private val news = ArrayList<String>()
    private var sysState: TextView? = null
    private var sysBar: ProgressBar? = null
    private var sysNote: TextView? = null
    private var statusView: TextView? = null
    private var logView: TextView? = null
    private var logText = ""
    private var chatContainer: LinearLayout? = null
    private var chatScroll: ScrollView? = null
    private val chatLog = ArrayList<Pair<String, String>>()
    private val gemVoices = listOf(
        "Leda", "Zephyr", "Kore", "Aoede", "Autonoe", "Callirrhoe", "Despina",
        "Erinome", "Laomedeia", "Achernar", "Gacrux", "Pulcherrima", "Vindemiatrix", "Sulafat"
    )
    private val models = listOf(
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b"
    )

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
        c.background = shape(Color.parseColor("#08150f"), Color.parseColor("#17392c"), 20)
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
        t.background = shape(Color.parseColor("#0b1d16"), Color.parseColor("#17392c"), 14)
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

    private fun model(): String {
        val m = prefs.getString("model", models[0]) ?: models[0]
        // purane band ho chuke models (llama) khud naye par aa jate hain
        return if (models.contains(m)) m else models[0]
    }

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
        root.addView(label(prefs.getString("name", "User") ?: "User", 30f, Color.WHITE))

        val orb = FrameLayout(this)
        val olp = LinearLayout.LayoutParams(dp(170), dp(170))
        olp.gravity = Gravity.CENTER_HORIZONTAL
        olp.topMargin = dp(20)
        olp.bottomMargin = dp(10)
        orb.layoutParams = olp
        val og = GradientDrawable()
        og.shape = GradientDrawable.OVAL
        og.gradientType = GradientDrawable.RADIAL_GRADIENT
        og.gradientRadius = dp(95).toFloat()
        og.colors = intArrayOf(Color.parseColor("#1c6fae"), Color.parseColor("#0b2a52"))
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

        val hb = batteryPct()
        root.addView(tileRow(
            tile("SYSTEM HEALTH", if (hb < 0) "--" else "$hb%", if (hb in 0..20) orange else green),
            tile("AI CORE STATUS", if (hasKey()) "ONLINE" else "NO KEY", if (hasKey()) cyan else orange)
        ), lp(MATCH, WRAP, 14))
        val pt0 = pendingTasks()
        val banner = card()
        banner.addView(label(
            if (pt0 == 0) "Koi pending task nahi. Aaram ya deep work ka accha waqt hai."
            else "" + pt0 + " task baqi hain, chalo ek ek karke nipta lete hain.",
            14f, Color.WHITE))
        root.addView(banner, lp(MATCH, WRAP, 12))

        if (!hasKey()) root.addView(keyCard { show(0) }, lp(MATCH, WRAP, 16))

        // Today's briefing
        val brief = card()
        brief.addView(label("TODAY'S BRIEFING", 13f, cyan))
        val mc = meetingsToday()
        val mt = tile("MEETINGS", mc?.toString() ?: "—", Color.WHITE)
        mt.setOnClickListener {
            if (mc == null) requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 2)
        }
        brief.addView(tileRow(mt, tile("EMAILS", "—", Color.WHITE)), lp(MATCH, WRAP, 10))
        val tt = tile("TASKS", pendingTasks().toString(), Color.WHITE)
        val tr = tile("REMINDERS", upcomingReminders().toString(), Color.WHITE)
        tt.setOnClickListener { show(5) }
        tr.setOnClickListener { show(5) }
        brief.addView(tileRow(tt, tr), lp(MATCH, WRAP, 8))
        brief.addView(label("Meetings: calendar ki ijazat do (tile dabao). Email ke liye Gmail API chahiye, abhi nahi hai", 11f, dim), lp(WRAP, WRAP, 8))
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
        val t4 = tile("TASKS", "✅", Color.WHITE)
        val t5 = tile("PROFILE", "☺", Color.WHITE)
        t4.setOnClickListener { show(5) }
        t5.setOnClickListener { show(4) }
        qa.addView(tileRow(t1, t2, t3), lp(MATCH, WRAP, 10))
        val t6 = tile("SOCIAL", "📣", Color.WHITE)
        t6.setOnClickListener { show(6) }
        qa.addView(tileRow(t4, t5, t6), lp(MATCH, WRAP, 8))
        root.addView(qa, lp(MATCH, WRAP, 16))
        root.addView(socialCard(), lp(MATCH, WRAP, 16))
        root.addView(webCard(), lp(MATCH, WRAP, 16))
        root.addView(inboxCard(), lp(MATCH, WRAP, 16))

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
        if (pkg == "com.whatsapp" || url.contains("wa.me") || url.contains("whatsapp")) {
            Toast.makeText(this, "WhatsApp band hai", Toast.LENGTH_SHORT).show()
            return
        }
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

    private fun linkTiles(c: LinearLayout, items: List<Triple<String, String, String?>>) {
        var idx = 0
        while (idx < items.size) {
            val tiles = ArrayList<View>()
            for (j in idx until minOf(idx + 2, items.size)) {
                val a = items[j]
                val t = tile(a.first, "↗", cyan)
                t.setOnClickListener { openUrl(a.second, a.third) }
                tiles.add(t)
            }
            c.addView(tileRow(*tiles.toTypedArray()), lp(MATCH, WRAP, 8))
            idx += 2
        }
    }

    private fun socialCard(): LinearLayout {
        val c = card()
        c.addView(label("SOCIAL APPS", 13f, cyan))
        linkTiles(c, listOf(
            Triple("INSTAGRAM", "https://instagram.com", "com.instagram.android"),
            Triple("FACEBOOK", "https://facebook.com", "com.facebook.katana"),
            Triple("YOUTUBE", "https://youtube.com", "com.google.android.youtube"),
            Triple("TELEGRAM", "https://t.me", "org.telegram.messenger"),
            Triple("X (TWITTER)", "https://x.com", "com.twitter.android"),
            Triple("TIKTOK", "https://tiktok.com", "com.zhiliaoapp.musically"),
            Triple("SNAPCHAT", "https://snapchat.com", "com.snapchat.android")
        ))
        c.addView(label("Awaaz se bhi bolo: 'Instagram kholo', 'YouTube par gaana chalao'", 11f, dim), lp(WRAP, WRAP, 10))
        return c
    }

    private fun webCard(): LinearLayout {
        val c = card()
        c.addView(label("WEB TOOLS", 13f, cyan))
        linkTiles(c, listOf(
            Triple("GOOGLE ADS", "https://ads.google.com", null),
            Triple("YOUTUBE STUDIO", "https://studio.youtube.com", null),
            Triple("META BUSINESS", "https://business.facebook.com", null),
            Triple("ANALYTICS", "https://analytics.google.com", null),
            Triple("SEARCH CONSOLE", "https://search.google.com/search-console", null),
            Triple("GMAIL", "https://mail.google.com", null),
            Triple("TIKTOK ADS", "https://ads.tiktok.com", null),
            Triple("X ADS", "https://ads.x.com", null)
        ))
        val et = EditText(this)
        et.hint = "YouTube / Google par kya dhoondna hai?"
        et.setSingleLine(true)
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(Color.GRAY)
        c.addView(et, lp(MATCH, WRAP, 10))
        val yb = btn("YouTube par dhoondo", cyan, dark)
        yb.setOnClickListener {
            val q = et.text.toString().trim()
            if (q.isNotEmpty()) JvActions.youtube(this, q)
        }
        c.addView(yb)
        val gb = btn("Google par dhoondo", Color.parseColor("#12402f"), Color.WHITE)
        gb.setOnClickListener {
            val q = et.text.toString().trim()
            if (q.isNotEmpty()) JvActions.google(this, q)
        }
        c.addView(gb)
        c.addView(label("Login aap khud karenge. App aapke ad accounts ko control nahi karti, sirf seedha khol deti hai.", 11f, dim), lp(WRAP, WRAP, 8))
        return c
    }

    private fun meetingsToday(): Int? {
        if (checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return null
        return try {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val s = cal.timeInMillis
            val b = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(b, s)
            ContentUris.appendId(b, s + 86400000L)
            val cur = contentResolver.query(b.build(), arrayOf(CalendarContract.Instances.TITLE), null, null, null)
            if (cur == null) 0 else {
                val n = cur.count
                cur.close()
                n
            }
        } catch (e: Exception) {
            null
        }
    }

    private var testTts: TextToSpeech? = null
    private var testReady = false

    private fun speakTest() {
        val t = testTts
        if (t == null) {
            testTts = TextToSpeech(this) { st ->
                if (st == TextToSpeech.SUCCESS) {
                    testReady = true
                    speakTest()
                } else {
                    Toast.makeText(this, "Awaaz engine shuru nahi hua", Toast.LENGTH_LONG).show()
                }
            }
            return
        }
        if (!testReady) return
        JvVoice.apply(t, prefs)
        t.speak("हाँ बेबी, मैं तुम्हारी जार्विस हूँ। कैसी लग रही है मेरी आवाज़?", TextToSpeech.QUEUE_FLUSH, null, "test")
    }

    override fun onDestroy() {
        testTts?.shutdown()
        super.onDestroy()
    }

    private fun slider(c: LinearLayout, title: String, key: String, def: Int) {
        c.addView(label(title, 12f, dim), lp(WRAP, WRAP, 10))
        val sb = SeekBar(this)
        sb.max = 100
        sb.progress = prefs.getInt(key, def)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                prefs.edit().putInt(key, p).apply()
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        c.addView(sb)
    }

    private fun voiceCard(): LinearLayout {
        val c = card()
        c.addView(label("Awaaz (voice)", 14f, Color.WHITE))
        val saved = prefs.getString("voice", "") ?: ""
        val cur = label("Voice: " + (if (saved.isEmpty()) "auto" else saved), 12f, dim)
        c.addView(cur, lp(WRAP, WRAP, 4))
        slider(c, "Raftaar (speed)", "rate", 45)
        slider(c, "Pitch (patli ya bhaari awaaz)", "pitch", 65)
        val test = btn("Awaaz sunao", cyan, dark)
        test.setOnClickListener { speakTest() }
        c.addView(test)
        val next = btn("Awaaz badlo", Color.parseColor("#12402f"), Color.WHITE)
        next.setOnClickListener {
            val t = testTts
            if (t == null || !testReady) {
                speakTest()
                Toast.makeText(this, "Ek second ruko, phir dobara dabao", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val list = JvVoice.candidates(t)
            if (list.isEmpty()) {
                Toast.makeText(this, "Hindi awaaz nahi mili. Settings mein Google Text-to-speech se Hindi voice download karo", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val now = prefs.getString("voice", "") ?: ""
            val i = list.indexOfFirst { it.name == now }
            val nv = list[(i + 1) % list.size]
            prefs.edit().putString("voice", nv.name).apply()
            cur.text = "Voice: " + nv.name
            speakTest()
        }
        c.addView(next)
        c.addView(label("Awaaz badal badal ke sunein, jo pasand aaye wahi rakhein.", 11f, dim), lp(WRAP, WRAP, 6))
        return c
    }

    private fun callCard(): LinearLayout {
        val c = card()
        c.addView(label("Call Management", 14f, Color.WHITE))
        c.addView(label("Bolo: '[naam] ko call karo'. Jarvis number dialer mein kholega; call sirf tumhare Call button dabane par lagegi. Contacts ki ijazat optional hai.", 12f, dim), lp(WRAP, WRAP, 4))
        val b = btn("Call/Contacts/Calendar ijazat do", cyan, dark)
        b.setOnClickListener {
            requestPermissions(arrayOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_CALENDAR
            ), 2)
        }
        c.addView(b)
        return c
    }

    private fun keyRow(c: LinearLayout, title: String, pk: String, hint: String) {
        val v = prefs.getString(pk, "") ?: ""
        c.addView(label(title, 13f, Color.WHITE), lp(WRAP, WRAP, 14))
        c.addView(label(if (v.isEmpty()) "Nahi hai" else "Saved ✓ (…" + v.takeLast(4) + ")", 12f, dim))
        val et = EditText(this)
        et.hint = hint
        et.setSingleLine(true)
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(Color.GRAY)
        et.visibility = View.GONE
        val save = btn("Save", cyan, dark)
        save.visibility = View.GONE
        val edit = btn(if (v.isEmpty()) "Daalo" else "Badlo", Color.parseColor("#12402f"), Color.WHITE)
        edit.setOnClickListener {
            et.visibility = View.VISIBLE
            save.visibility = View.VISIBLE
            edit.visibility = View.GONE
        }
        save.setOnClickListener {
            val t = et.text.toString().trim()
            if (t.isNotEmpty()) {
                prefs.edit().putString(pk, t).apply()
                Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
                show(tab)
            }
        }
        c.addView(edit)
        c.addView(et)
        c.addView(save)
    }

    private fun bgCard(): LinearLayout {
        val c = card()
        c.addView(label("Background mein chalna", 14f, Color.WHITE))
        c.addView(label("Screen band ho ya app chhupi ho, JARVIS sunti rahegi. Phone ko isey band na karne dein.", 12f, dim), lp(WRAP, WRAP, 4))
        val b = btn("Battery se na rokna (allow)", cyan, dark)
        b.setOnClickListener {
            try {
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                if (pm.isIgnoringBatteryOptimizations(packageName)) {
                    Toast.makeText(this, "Pehle se allowed hai", Toast.LENGTH_SHORT).show()
                } else {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + packageName)))
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Settings se Battery, JARVIS, Unrestricted karein", Toast.LENGTH_LONG).show()
            }
        }
        c.addView(b)
        return c
    }

    private var pendingYtVideo: Uri? = null
    private var resultView: TextView? = null
    private var pendingChat: Pair<String, String>? = null

    private fun pickYoutubeVideo() {
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/mp4"
        }
        startActivityForResult(pick, 240)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 240 && resultCode == Activity.RESULT_OK) {
            pendingYtVideo = data?.data
            Toast.makeText(this, if (pendingYtVideo != null) "Video select ho gayi. Upload button dabao." else "Video select nahi hui.", Toast.LENGTH_LONG).show()
        }
    }

    private fun socialScreen(): View {
        val root = column()
        val back = label("← Command", 14f, cyan)
        back.setPadding(0, 0, 0, dp(8))
        back.setOnClickListener { show(0) }
        root.addView(back)
        root.addView(label("Social Manager", 26f, Color.WHITE))
        root.addView(label("Apni keys se post karo. Awaaz se bhi: 'telegram par message bhejo ...', 'tweet karo ...', 'facebook par post karo ...' (bhejne se pehle poochhegi).", 12f, dim), lp(WRAP, WRAP, 4))

        val res = label("", 13f, cyan)
        resultView = res

        val c = card()
        c.addView(label("Post likho", 14f, Color.WHITE))
        val msg = EditText(this)
        msg.hint = "Kya post karna hai?"
        msg.minLines = 3
        msg.setTextColor(Color.WHITE)
        msg.setHintTextColor(Color.GRAY)
        c.addView(msg)
        val img = EditText(this)
        img.hint = "Instagram ke liye photo ka https link"
        img.setSingleLine(true)
        img.setTextColor(Color.WHITE)
        img.setHintTextColor(Color.GRAY)
        c.addView(img)

        fun send(p: String) {
            val t = msg.text.toString().trim()
            if (t.isEmpty()) {
                Toast.makeText(this, "Pehle likho kya post karna hai", Toast.LENGTH_SHORT).show()
                return
            }
            res.text = "भेज रही हूँ..."
            JvSocial.post(this, p, t) { res.text = it }
        }
        val b1 = btn("Telegram par bhejo", cyan, dark)
        b1.setOnClickListener { send("telegram") }
        val b2 = btn("Facebook Page par post", cyan, dark)
        b2.setOnClickListener { send("facebook") }
        val b3 = btn("X par tweet", cyan, dark)
        b3.setOnClickListener { send("x") }
        val b4 = btn("Instagram par photo post", cyan, dark)
        b4.setOnClickListener {
            val t = msg.text.toString().trim()
            val u = img.text.toString().trim()
            res.text = "भेज रही हूँ..."
            Thread {
                val r = try {
                    JvSocial.instagram(this, u, t)
                } catch (e: Exception) {
                    "गड़बड़: " + e.message
                }
                runOnUiThread { res.text = r }
            }.start()
        }
        c.addView(b1)
        c.addView(b2)
        c.addView(b3)
        c.addView(b4)

        val fbVideoUrl = EditText(this).apply { hint = "Facebook Page video ka public HTTPS URL"; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY) }
        val fbVideoBtn = btn("Facebook Page video publish karo", cyan, dark)
        fbVideoBtn.setOnClickListener {
            val url = fbVideoUrl.text.toString().trim()
            val caption = msg.text.toString().trim()
            if (url.isEmpty()) { res.text = "Public HTTPS video URL daalo."; return@setOnClickListener }
            res.text = "Facebook video upload request bheji ja rahi hai..."
            Thread {
                val result = try { JvSocial.facebookVideo(this, url, caption) }
                    catch (e: Exception) { "Facebook video error: " + e.message }
                runOnUiThread { res.text = result }
            }.start()
        }
        c.addView(fbVideoUrl)
        c.addView(fbVideoBtn)

        val reelUrl = EditText(this).apply { hint = "Instagram Reel ka public HTTPS video URL"; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY) }
        val reelBtn = btn("Instagram Reel publish karo", cyan, dark)
        reelBtn.setOnClickListener {
            val url = reelUrl.text.toString().trim()
            val caption = msg.text.toString().trim()
            if (url.isEmpty()) { res.text = "Public HTTPS video URL daalo."; return@setOnClickListener }
            res.text = "Instagram Reel process ho rahi hai..."
            Thread {
                val result = try { JvSocial.instagramReel(this, url, caption) }
                    catch (e: Exception) { "Reel error: " + e.message }
                runOnUiThread { res.text = result }
            }.start()
        }
        c.addView(reelUrl)
        c.addView(reelBtn)

        c.addView(res, lp(MATCH, WRAP, 10))
        root.addView(c, lp(MATCH, WRAP, 16))

        val yc = card()
        yc.addView(label("YouTube", 14f, Color.WHITE))
        val yb1 = btn("YouTube connect karo", Color.parseColor("#12402f"), Color.WHITE)
        yb1.setOnClickListener { JvSocial.ytAuth(this) { res.text = it } }
        val yb2 = btn("Mere channel ka poora haal", cyan, dark)
        yb2.setOnClickListener {
            res.text = "देख रही हूँ..."
            Thread {
                val r = try {
                    JvSocial.ytSummary(this, false)
                } catch (e: Exception) {
                    "गड़बड़: " + e.message
                }
                runOnUiThread { res.text = r }
            }.start()
        }
        yc.addView(yb1)
        yc.addView(yb2)

        yc.addView(label("YouTube video upload (selected MP4)", 13f, cyan), lp(WRAP, WRAP, 14))
        val ytTitle = EditText(this).apply { hint = "Video title"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY) }
        val ytDesc = EditText(this).apply { hint = "Video description (optional)"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); minLines = 2 }
        val pickVideo = btn("Phone se MP4 select karo", Color.parseColor("#12402f"), Color.WHITE)
        pickVideo.setOnClickListener { pickYoutubeVideo() }
        val uploadVideo = btn("Selected video YouTube par upload karo (PRIVATE)", cyan, dark)
        uploadVideo.setOnClickListener {
            val uri = pendingYtVideo
            if (uri == null || ytTitle.text.toString().trim().isEmpty()) {
                res.text = "Pehle MP4 select karo aur title likho."
                return@setOnClickListener
            }
            res.text = "YouTube upload shuru ho raha hai..."
            Thread {
                val result = try { JvSocial.ytUpload(this, uri, ytTitle.text.toString().trim(), ytDesc.text.toString()) }
                    catch (e: Exception) { "Upload error: " + e.message }
                runOnUiThread { res.text = result }
            }.start()
        }
        yc.addView(ytTitle); yc.addView(ytDesc); yc.addView(pickVideo); yc.addView(uploadVideo)

        keyRow(yc, "Google client ID", "g_cid", "xxxx.apps.googleusercontent.com")
        keyRow(yc, "Google client secret", "g_secret", "GOCSPX-...")
        root.addView(yc, lp(MATCH, WRAP, 16))

        val k = card()
        k.addView(label("Keys (sirf aapke phone mein)", 14f, Color.WHITE))
        k.addView(label("Telegram: BotFather se bot token, aur chat/channel ID", 11f, dim), lp(WRAP, WRAP, 8))
        keyRow(k, "Telegram bot token", "tg_token", "123456:ABC...")
        keyRow(k, "Telegram chat ID", "tg_chat", "-100123... ya @channel")
        k.addView(label("Facebook: Page ID aur Page access token", 11f, dim), lp(WRAP, WRAP, 14))
        keyRow(k, "Facebook Page ID", "fb_page", "1234567890")
        keyRow(k, "Facebook Page token", "fb_token", "EAAB...")
        k.addView(label("Instagram: Business account ki user ID aur wahi token", 11f, dim), lp(WRAP, WRAP, 14))
        keyRow(k, "Instagram user ID", "ig_user", "1784...")
        keyRow(k, "Instagram token", "ig_token", "EAAB...")
        k.addView(label("X: developer portal ki 4 keys", 11f, dim), lp(WRAP, WRAP, 14))
        keyRow(k, "X API key", "x_ck", "consumer key")
        keyRow(k, "X API secret", "x_cs", "consumer secret")
        keyRow(k, "X access token", "x_at", "access token")
        keyRow(k, "X access token secret", "x_ats", "access token secret")
        root.addView(k, lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }

    private fun pendingTasks(): Int {
        val a = JvStore.load(this, "tasks")
        var n = 0
        for (i in 0 until a.length()) {
            if (!a.getJSONObject(i).optBoolean("done", false)) n++
        }
        return n
    }

    private fun upcomingReminders(): Int {
        val a = JvStore.load(this, "reminders")
        val now = System.currentTimeMillis()
        var n = 0
        for (i in 0 until a.length()) {
            if (a.getJSONObject(i).optLong("at") > now) n++
        }
        return n
    }

    private fun addReminder(text: String, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60000L
        val id = (at % 1000000000L).toInt()
        val i = Intent(this, ReminderReceiver::class.java)
        i.putExtra("text", text)
        val pi = PendingIntent.getBroadcast(this, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        val arr = JvStore.load(this, "reminders")
        arr.put(JSONObject().put("text", text).put("at", at))
        JvStore.save(this, "reminders", arr)
    }

    private fun listenerEnabled(): Boolean {
        val s = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: ""
        return s.contains(packageName)
    }

    private fun inboxCard(): LinearLayout {
        val c = card()
        c.addView(label("SOCIAL INBOX", 13f, cyan))
        if (!listenerEnabled()) {
            c.addView(label("Notification access band hai. Access dene par Instagram, Facebook, Telegram wagera ke naye messages yahan dikhenge (sirf aapke phone par).", 12f, dim), lp(WRAP, WRAP, 8))
            val b = btn("Access do", Color.parseColor("#12402f"), Color.WHITE)
            b.setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            c.addView(b)
            return c
        }
        val arr = JvStore.load(this, "inbox")
        if (arr.length() == 0) {
            c.addView(label("Abhi koi naya message nahi", 13f, dim), lp(WRAP, WRAP, 8))
            return c
        }
        val sb = StringBuilder()
        for (i in 0 until minOf(arr.length(), 8)) {
            val o = arr.getJSONObject(i)
            val line = o.optString("app") + ": " + o.optString("title") + " - " + o.optString("text")
            sb.append(line).append("\n")
            c.addView(label(line, 12f, Color.WHITE), lp(WRAP, WRAP, 6))
        }
        val sum = btn("AI se khulasa karao", cyan, dark)
        sum.setOnClickListener {
            if (!hasKey()) {
                Toast.makeText(this, "Pehle Groq API key daalo", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            show(1)
            addBubble("me", "Mere recent notifications ka khulasa do aur batao kis ka jawab zaroori hai:\n" + sb.toString())
            askGroq()
        }
        c.addView(sum)
        val clear = label("Saaf karo", 12f, dim)
        clear.setPadding(0, dp(12), 0, 0)
        clear.setOnClickListener {
            JvStore.save(this, "inbox", JSONArray())
            show(0)
        }
        c.addView(clear)
        return c
    }

    private fun tasksScreen(): View {
        val root = column()
        val back = label("← Command", 14f, cyan)
        back.setPadding(0, 0, 0, dp(8))
        back.setOnClickListener { show(0) }
        root.addView(back)
        root.addView(label("Tasks aur Reminders", 26f, Color.WHITE))

        val tc = card()
        tc.addView(label("Naya task", 14f, Color.WHITE))
        val te = EditText(this)
        te.hint = "Task likho..."
        te.setTextColor(Color.WHITE)
        te.setHintTextColor(Color.GRAY)
        te.setSingleLine(true)
        tc.addView(te)
        val tb = btn("Task jodo", cyan, dark)
        tb.setOnClickListener {
            val t = te.text.toString().trim()
            if (t.isNotEmpty()) {
                val arr = JvStore.load(this, "tasks")
                arr.put(JSONObject().put("text", t).put("done", false))
                JvStore.save(this, "tasks", arr)
                show(5)
            }
        }
        tc.addView(tb)
        val tasks = JvStore.load(this, "tasks")
        for (i in 0 until tasks.length()) {
            val o = tasks.getJSONObject(i)
            val done = o.optBoolean("done", false)
            val r = label((if (done) "☑  " else "☐  ") + o.optString("text"), 15f, if (done) dim else Color.WHITE)
            r.setPadding(0, dp(10), 0, dp(10))
            r.setOnClickListener {
                o.put("done", !done)
                JvStore.save(this, "tasks", tasks)
                show(5)
            }
            r.setOnLongClickListener {
                tasks.remove(i)
                JvStore.save(this, "tasks", tasks)
                show(5)
                true
            }
            tc.addView(r)
        }
        if (tasks.length() > 0) tc.addView(label("Dabao: ho gaya. Der tak dabao: hata do.", 11f, dim))
        root.addView(tc, lp(MATCH, WRAP, 16))

        val rc = card()
        rc.addView(label("Reminder", 14f, Color.WHITE))
        val re = EditText(this)
        re.hint = "Kis cheez ka reminder?"
        re.setTextColor(Color.WHITE)
        re.setHintTextColor(Color.GRAY)
        re.setSingleLine(true)
        rc.addView(re)
        val rm = EditText(this)
        rm.hint = "Kitne minute baad?"
        rm.inputType = InputType.TYPE_CLASS_NUMBER
        rm.setTextColor(Color.WHITE)
        rm.setHintTextColor(Color.GRAY)
        rc.addView(rm)
        val rb = btn("Reminder lagao", cyan, dark)
        rb.setOnClickListener {
            val t = re.text.toString().trim()
            val m = rm.text.toString().trim().toIntOrNull() ?: 0
            if (t.isEmpty() || m <= 0) {
                Toast.makeText(this, "Text aur minute (1 ya zyada) likho", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            addReminder(t, m)
            Toast.makeText(this, "Reminder laga diya", Toast.LENGTH_SHORT).show()
            show(5)
        }
        rc.addView(rb)
        val now = System.currentTimeMillis()
        val rs = JvStore.load(this, "reminders")
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        for (i in 0 until rs.length()) {
            val o = rs.getJSONObject(i)
            if (o.optLong("at") > now) {
                rc.addView(label("⏰  " + fmt.format(Date(o.optLong("at"))) + "  " + o.optString("text"), 14f, Color.WHITE), lp(WRAP, WRAP, 8))
            }
        }
        rc.addView(label("Phone restart hone par reminders reset ho jate hain.", 11f, dim), lp(WRAP, WRAP, 10))
        root.addView(rc, lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }

    private fun bubble(role: String, text: String): TextView {
        val me = role == "me"
        val v = label(text, 15f, if (me) dark else Color.WHITE)
        v.setPadding(dp(14), dp(10), dp(14), dp(10))
        v.background = shape(
            if (me) cyan else Color.parseColor("#0f2a20"),
            if (me) cyan else Color.parseColor("#17392c"), 16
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
        JvStore.hist(this, role, text)
        val box = chatContainer
        if (box != null) {
            box.addView(bubble(role, text))
            chatScroll?.post { chatScroll?.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun askGroq() {
        val key = prefs.getString("key", "") ?: ""
        val mdl = model()
        val sysP = JvCfg.chatPrompt(this)
        val recent = ArrayList(chatLog.takeLast(20))
        Thread {
            try {
                val msgs = JSONArray()
                msgs.put(JSONObject().put("role", "system").put("content", sysP))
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
                    runOnUiThread {
                        val pe = JvEmo.parse(reply)
                        addBubble("ai", if (pe.second.isEmpty()) "(khali jawab)" else (JvEmo.emoji(pe.first) + " " + pe.second).trim())
                    }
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
            val pc = pendingChat
            val pp = JvActions.parsePost(t)
            if (pc != null) {
                pendingChat = null
                if (JvActions.isYes(t.lowercase())) {
                    addBubble("ai", "ठीक है जान, भेज रही हूँ...")
                    JvSocial.post(this, pc.first, pc.second) { addBubble("ai", it) }
                } else {
                    addBubble("ai", "ठीक है जान, रहने देते हैं।")
                }
            } else if (pp != null) {
                pendingChat = pp
                addBubble("ai", "जान, " + JvSocial.label(pp.first) + " पर यह डालूँ? " + pp.second + "  (हाँ लिखो तो भेज दूँ)")
            } else if (JvActions.isChannelQuery(t.lowercase())) {
                JvActions.channelStats(this) { addBubble("ai", it) }
            } else {
                val act = JvActions.handle(this, t)
                if (act != null) {
                    addBubble("ai", act)
                } else {
                    val started = JvActions.asyncHandle(this, t) { a, _ ->
                        val pe = JvEmo.parse(a)
                        addBubble("ai", (JvEmo.emoji(pe.first) + " " + pe.second).trim())
                    }
                    if (started) addBubble("ai", "इंटरनेट पर देख रही हूँ...") else askGroq()
                }
            }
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

        val ps = card()
        ps.addView(label("PROVIDER STATUS", 13f, cyan))
        val okg = hasKey()
        val oko = (prefs.getString("key_openai", "") ?: "").length >= 20
        val okel = (prefs.getString("key_eleven", "") ?: "").length >= 20
        val okgm = (prefs.getString("key_gemini", "") ?: "").length >= 20
        val oky = (prefs.getString("yt_key", "") ?: "").length >= 20
        ps.addView(label((if (okg) "●" else "○") + "  Groq (dimaag aur sunna)", 14f, if (okg) green else orange), lp(WRAP, WRAP, 8))
        ps.addView(label((if (okgm) "●" else "○") + "  Gemini (FREE natural awaaz)", 14f, if (okgm) green else dim), lp(WRAP, WRAP, 4))
        ps.addView(label((if (okel) "●" else "○") + "  ElevenLabs (natural ladki awaaz)", 14f, if (okel) green else dim), lp(WRAP, WRAP, 4))
        ps.addView(label((if (oko) "●" else "○") + "  OpenAI awaaz (6 Jan 2027 tak)", 14f, if (oko) green else dim), lp(WRAP, WRAP, 4))
        ps.addView(label((if (oky) "●" else "○") + "  YouTube Data API", 14f, if (oky) green else dim), lp(WRAP, WRAP, 4))
        ps.addView(label((if (VoiceService.running) "●" else "○") + "  Voice service", 14f, if (VoiceService.running) green else dim), lp(WRAP, WRAP, 4))
        root.addView(ps, lp(MATCH, WRAP, 16))

        val pick = card()
        pick.addView(label("Select Groq model", 14f, Color.WHITE))
        for (m in models) {
            val isOn = m == model()
            val r = label((if (isOn) "◉  " else "○  ") + m + (if (isOn) "   ACTIVE" else ""), 15f, if (isOn) orange else Color.WHITE)
            r.setPadding(0, dp(12), 0, dp(12))
            r.setOnClickListener {
                prefs.edit().putString("model", m).apply()
                JvCfg.model = m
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
        val kb = btn("Key badlo", Color.parseColor("#12402f"), Color.WHITE)
        val kc = keyCard { show(3) }
        kc.visibility = View.GONE
        kb.setOnClickListener { kc.visibility = View.VISIBLE }
        keySec.addView(kb)
        keySec.addView(kc, lp(MATCH, WRAP, 10))
        root.addView(keySec, lp(MATCH, WRAP, 16))

        val more = card()
        more.addView(label("Aur API keys", 14f, Color.WHITE))
        val elFree = (prefs.getString("el_mode", "free") ?: "free") == "free"
        val modeLbl = label(
            if (elFree) "◉ ElevenLabs FREE mode: chhote jawab ElevenLabs se, baqi phone ki awaaz (dabake badlo)"
            else "◉ ElevenLabs BEST mode: hamesha v3, emotions ke saath, paid plan chahiye (dabake badlo)",
            12f, cyan)
        modeLbl.setPadding(0, dp(10), 0, dp(4))
        modeLbl.setOnClickListener {
            prefs.edit().putString("el_mode", if (elFree) "best" else "free").apply()
            show(3)
        }
        more.addView(modeLbl)
        more.addView(label("Is mahine ElevenLabs ke " + prefs.getInt("el_used", 0) + " akshar use hue", 11f, dim))
        keyRow(more, "Gemini key (FREE natural awaaz)", "key_gemini", "AIza...")
        keyRow(more, "Gemini awaaz ka naam (khali = Leda)", "gem_voice", "Leda, Kore, Aoede, Zephyr, Sulafat")
        val gv = btn("Gemini awaaz badlo aur suno", cyan, dark)
        gv.setOnClickListener {
            val now = (prefs.getString("gem_voice", "") ?: "").ifEmpty { "Leda" }
            val i = gemVoices.indexOf(now)
            val nv = gemVoices[(i + 1) % gemVoices.size]
            prefs.edit().putString("gem_voice", nv).apply()
            Toast.makeText(this, "Awaaz: " + nv, Toast.LENGTH_SHORT).show()
            Thread {
                val r = JvGem.synth(this, "हाँ बेबी, मैं तुम्हारी आवाज़ हूँ। कैसी लग रही हूँ?", "khush")
                runOnUiThread {
                    val f = r.first
                    if (f == null) {
                        Toast.makeText(this, r.second, Toast.LENGTH_LONG).show()
                    } else {
                        try {
                            val mp = MediaPlayer()
                            mp.setDataSource(f.absolutePath)
                            mp.setOnCompletionListener { it.release() }
                            mp.prepare()
                            mp.start()
                        } catch (e: Exception) {
                        }
                    }
                }
            }.start()
        }
        more.addView(gv)
        keyRow(more, "ElevenLabs key (natural ladki awaaz)", "key_eleven", "sk_...")
        keyRow(more, "ElevenLabs Voice ID (khali = default)", "el_voice", "voice id")
        keyRow(more, "OpenAI key (6 Jan 2027 tak chalegi)", "key_openai", "sk-...")
        keyRow(more, "YouTube Data API key", "yt_key", "AIza...")
        keyRow(more, "Tumhara YouTube channel (@naam)", "yt_channel", "@mychannel")
        more.addView(label("Keys sirf aapke phone mein rehti hain.", 11f, dim), lp(WRAP, WRAP, 10))
        root.addView(more, lp(MATCH, WRAP, 16))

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

        val cityCard = card()
        keyRow(cityCard, "Shehar (mausam ke liye)", "city", "Karachi")
        root.addView(cityCard, lp(MATCH, WRAP, 16))
        root.addView(voiceCard(), lp(MATCH, WRAP, 16))
        root.addView(callCard(), lp(MATCH, WRAP, 16))
        root.addView(bgCard(), lp(MATCH, WRAP, 16))
        root.addView(label("J.A.R.V.I.S.  v3", 12f, dim), lp(WRAP, WRAP, 24))
        return scrollOf(root)
    }

    // ---------- navigation ----------


    private fun styleColor(): Int {
        val st = intArrayOf(Color.parseColor("#19f5a0"), Color.parseColor("#22d3ee"), Color.parseColor("#c084fc"), Color.parseColor("#fbbf24"))
        return st[prefs.getInt("style", 0) % 4]
    }

    private fun aiName(): String = prefs.getString("ai_name", "MYRA") ?: "MYRA"

    private fun refresh() {
        val on = VoiceService.running
        statusView?.text = if (on) "● सुन रही हूँ..." else "○ बंद है (ऑर्ब दबाओ)"
        orbRef?.active = on
        sysState?.text = if (on) "Running" else "Idle"
        sysBar?.progress = if (on) 85 else 0
        sysNote?.text = if (on) "● Voice engine optimized" else "● Voice engine idle"
    }

    private fun show(i: Int) {
        tab = i
        chatContainer = null
        chatScroll = null
        logView = null
        statusView = null
        briefBox = null
        orbRef = null
        sysState = null
        sysBar = null
        sysNote = null
        val fl = content ?: return
        fl.removeAllViews()
        fl.addView(when (i) {
            0 -> homeScreen()
            1 -> chatScreen()
            3 -> aiCoreScreen()
            5 -> tasksScreen()
            6 -> socialScreen()
            8 -> memoryScreen()
            9 -> soulScreen()
            11 -> voiceScreen()
            12 -> historyScreen()
            13 -> settingsScreen()
            14 -> commandScreen()
            15 -> webScreen()
            16 -> studioScreen()
            17 -> websiteDesignerScreen()
            else -> profileScreen()
        })
        for (k in navIcons.indices) {
            val sel = tabScreens[k] == i
            val ic = navIcons[k]
            if (sel) {
                val g = GradientDrawable()
                g.shape = GradientDrawable.OVAL
                g.setColor(cyan)
                ic.background = g
            } else {
                ic.background = null
            }
            navLabels[k].setTextColor(if (sel) Color.WHITE else dim)
        }
        refresh()
    }

    private fun buildMain(): View {
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#020806"), Color.parseColor("#04130d")))
        val fl = FrameLayout(this)
        content = fl
        outer.addView(fl, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(Color.parseColor("#06110c"))
        nav.setPadding(dp(8), dp(6), dp(8), dp(8))
        navIcons.clear()
        navLabels.clear()
        val specs = listOf("🏠" to "Home", "💬" to "Chat", "🎙" to "Voice", "🕘" to "History", "⚙" to "Settings")
        for ((k, sp) in specs.withIndex()) {
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            val ic = label(sp.first, 18f, Color.WHITE)
            ic.gravity = Gravity.CENTER
            val lb = label(sp.second, 10f, dim)
            lb.gravity = Gravity.CENTER
            col.addView(ic, LinearLayout.LayoutParams(dp(42), dp(42)))
            col.addView(lb)
            col.setOnClickListener { show(tabScreens[k]) }
            navIcons.add(ic)
            navLabels.add(lb)
            nav.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        outer.addView(nav, LinearLayout.LayoutParams(MATCH, WRAP))
        show(0)
        return outer
    }

    // ---------- Nova style Home ----------
    private fun circleBtn(t: String, onClick: () -> Unit): TextView {
        val v = label(t, 18f, Color.WHITE)
        v.gravity = Gravity.CENTER
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(Color.parseColor("#0f2a20"))
        g.setStroke(dp(1), Color.parseColor("#17392c"))
        v.background = g
        v.setOnClickListener { onClick() }
        return v
    }

    private fun pill(t: String, color: Int, onClick: () -> Unit): TextView {
        val v = label("●  " + t, 12f, Color.WHITE)
        v.typeface = Typeface.DEFAULT_BOLD
        v.gravity = Gravity.CENTER_VERTICAL
        v.setPadding(dp(14), 0, dp(10), 0)
        val g = shape(Color.parseColor("#0b1d16"), color, 22)
        v.background = g
        v.setOnClickListener { onClick() }
        val p = LinearLayout.LayoutParams(MATCH, dp(44))
        p.bottomMargin = dp(12)
        v.layoutParams = p
        return v
    }

    private fun fillBrief() {
        val b = briefBox ?: return
        while (b.childCount > 1) b.removeViewAt(1)
        if (news.isEmpty()) {
            b.addView(label("खबरें ला रही हूँ...", 12f, dim), lp(WRAP, WRAP, 6))
            return
        }
        val shown = if (briefExpanded) news else news.take(2)
        for (n in shown) {
            val t = if (!briefExpanded && n.length > 60) n.take(58) + "…" else n
            b.addView(label("▎ " + t, 12f, Color.WHITE), lp(WRAP, WRAP, 6))
        }
        if (news.size > 2) {
            val m = label(if (briefExpanded) "LESS" else "+" + (news.size - 2) + " MORE", 12f, cyan)
            m.typeface = Typeface.DEFAULT_BOLD
            m.setPadding(0, dp(8), 0, 0)
            m.setOnClickListener {
                briefExpanded = !briefExpanded
                fillBrief()
            }
            b.addView(m)
        }
    }

    private fun loadNews() {
        val cached = JvStore.load(this, "news")
        if (cached.length() > 0 && System.currentTimeMillis() - prefs.getLong("news_t", 0L) < 1800000L) {
            news.clear()
            for (i in 0 until cached.length()) news.add(cached.optString(i))
            fillBrief()
            return
        }
        Thread {
            try {
                val conn = URL("https://news.google.com/rss?hl=hi&gl=IN&ceid=IN:hi").openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 20000
                val xml = conn.inputStream.bufferedReader().use { it.readText() }
                val list = ArrayList<String>()
                val re = Regex("<item>.*?<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
                for (m in re.findAll(xml)) {
                    var t = m.groupValues[1]
                    t = t.replace("<![CDATA[", "").replace("]]>", "").replace("&amp;", "&")
                        .replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").trim()
                    if (t.isNotEmpty()) list.add(t)
                    if (list.size >= 10) break
                }
                val arr = JSONArray()
                for (x in list) arr.put(x)
                JvStore.save(this, "news", arr)
                prefs.edit().putLong("news_t", System.currentTimeMillis()).apply()
                runOnUiThread {
                    news.clear()
                    news.addAll(list)
                    if (tab == 0) fillBrief()
                }
            } catch (e: Exception) {
            }
        }.start()
    }

    private fun homeScreen(): View {
        val root = column()
        root.setPadding(dp(16), dp(36), dp(16), dp(12))

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.addView(circleBtn("⟲") { show(12) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        val mid = LinearLayout(this)
        mid.orientation = LinearLayout.VERTICAL
        mid.gravity = Gravity.CENTER
        val nm = label(aiName(), 16f, Color.WHITE)
        nm.typeface = Typeface.DEFAULT_BOLD
        nm.letterSpacing = 0.1f
        mid.addView(nm)
        mid.addView(label("Style Variant " + (prefs.getInt("style", 0) % 4 + 1) + " (Tap)", 10f, dim))
        mid.setOnClickListener {
            prefs.edit().putInt("style", (prefs.getInt("style", 0) + 1) % 4).apply()
            show(0)
        }
        bar.addView(mid, LinearLayout.LayoutParams(0, WRAP, 1f))
        val brain = label("🧠", 20f, Color.WHITE)
        brain.gravity = Gravity.CENTER
        brain.background = shape(Color.parseColor("#0f2a20"), cyan, 12)
        brain.setOnClickListener { show(9) }
        bar.addView(brain, LinearLayout.LayoutParams(dp(44), dp(44)))
        root.addView(bar)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val pills = LinearLayout(this)
        pills.orientation = LinearLayout.VERTICAL
        pills.gravity = Gravity.CENTER_VERTICAL
        pills.addView(pill("MEMORY", Color.parseColor("#4fc3f7")) { show(8) })
        pills.addView(pill("CHAT", Color.parseColor("#ffb74d")) { show(1) })
        pills.addView(pill("SOUL", Color.parseColor("#e0e0e0")) { show(9) })
        pills.addView(pill("SETTINGS", Color.parseColor("#81c784")) { show(13) })
        (pills.getChildAt(3).layoutParams as LinearLayout.LayoutParams).bottomMargin = 0
        row.addView(pills, LinearLayout.LayoutParams(dp(118), MATCH))
        row.addView(LinkView(this), LinearLayout.LayoutParams(dp(38), MATCH))
        val orb = OrbView(this)
        orb.color = cyan
        orb.active = VoiceService.running
        orb.setOnClickListener { toggleVoice() }
        orbRef = orb
        val ol = LinearLayout.LayoutParams(0, MATCH, 1f)
        ol.leftMargin = -dp(26)
        row.addView(orb, ol)
        root.addView(row, lp(MATCH, dp(236), 14))

        val st = label("", 14f, cyan)
        st.gravity = Gravity.CENTER
        statusView = st
        root.addView(st, lp(MATCH, WRAP, 6))
        if (!hasKey()) root.addView(keyCard { show(0) }, lp(MATCH, WRAP, 14))

        val bl = LinearLayout(this)
        bl.orientation = LinearLayout.HORIZONTAL
        val brief = LinearLayout(this)
        brief.orientation = LinearLayout.VERTICAL
        val bt = label("INTELLIGENCE BRIEF", 10f, Color.WHITE)
        bt.typeface = Typeface.DEFAULT_BOLD
        brief.addView(bt)
        briefBox = brief
        bl.addView(brief, LinearLayout.LayoutParams(0, WRAP, 1.3f))

        val sl = LinearLayout(this)
        sl.orientation = LinearLayout.VERTICAL
        sl.setPadding(dp(12), dp(10), dp(12), dp(10))
        sl.background = shape(Color.parseColor("#0b1d16"), Color.parseColor("#17392c"), 16)
        val sh = LinearLayout(this)
        sh.orientation = LinearLayout.HORIZONTAL
        val sht = label("SYSTEM LOG", 10f, Color.WHITE)
        sht.typeface = Typeface.DEFAULT_BOLD
        sh.addView(sht, LinearLayout.LayoutParams(0, WRAP, 1f))
        val ss = label("Idle", 10f, cyan)
        sysState = ss
        sh.addView(ss)
        sl.addView(sh)
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        pb.max = 100
        pb.progressTintList = ColorStateList.valueOf(cyan)
        pb.progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#17392c"))
        sysBar = pb
        sl.addView(pb, lp(MATCH, dp(8), 8))
        val sn = label("", 10f, Color.WHITE)
        sysNote = sn
        sl.addView(sn, lp(WRAP, WRAP, 8))
        val slp = LinearLayout.LayoutParams(0, WRAP, 1f)
        slp.leftMargin = dp(10)
        bl.addView(sl, slp)
        root.addView(bl, lp(MATCH, WRAP, 24))

        fillBrief()
        loadNews()
        return scrollOf(root)
    }

    // ---------- Voice tab ----------
    private fun voiceScreen(): View {
        val root = column()
        root.addView(label("Voice", 26f, Color.WHITE))
        val orb = OrbView(this)
        orb.color = cyan
        orb.active = VoiceService.running
        orb.setOnClickListener { toggleVoice() }
        orbRef = orb
        root.addView(orb, lp(MATCH, dp(260), 8))
        val st = label("", 15f, cyan)
        st.gravity = Gravity.CENTER
        statusView = st
        root.addView(st, lp(MATCH, WRAP))
        val hint = label("बस बोलो, कुछ दबाने की ज़रूरत नहीं। ऑर्ब दबाओ तो चालू/बंद।", 12f, dim)
        hint.gravity = Gravity.CENTER
        root.addView(hint, lp(MATCH, WRAP, 6))
        val wo = prefs.getBoolean("wake_only", false)
        val wl = label(
            if (wo) "◉ सिर्फ़ नाम लेने पर जवाब (मायरा / जार्विस). बात शुरू होने के बाद 25 सेकंड तक बिना नाम के भी। (दबाकर बदलो)"
            else "○ हमेशा सुनकर जवाब (शोर पर भी बोल सकती है) (दबाकर बदलो)",
            12f, cyan)
        wl.setPadding(0, dp(12), 0, dp(4))
        wl.setOnClickListener {
            prefs.edit().putBoolean("wake_only", !wo).apply()
            show(11)
        }
        root.addView(wl)
        root.addView(label("चुप कराने के लिए बोलो: 'मायरा चुप हो जाओ'। वापस बुलाने के लिए उसका नाम लो।", 11f, dim), lp(WRAP, WRAP, 2))
        if (!hasKey()) root.addView(keyCard { show(11) }, lp(MATCH, WRAP, 14))
        val lc = card()
        lc.addView(label("LIVE LOG", 13f, cyan))
        val lg = label(logText, 12f, Color.WHITE)
        logView = lg
        lc.addView(lg, lp(MATCH, WRAP, 8))
        root.addView(lc, lp(MATCH, WRAP, 16))
        root.addView(voiceCard(), lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }

    // ---------- History ----------
    private fun historyScreen(): View {
        val root = column()
        root.addView(label("History", 26f, Color.WHITE))
        val a = JvStore.load(this, "hist")
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        if (a.length() == 0) root.addView(label("अभी कोई बातचीत नहीं", 13f, dim), lp(WRAP, WRAP, 12))
        var i = a.length() - 1
        var n = 0
        while (i >= 0 && n < 80) {
            val o = a.getJSONObject(i)
            val me = o.optString("r") == "me"
            val c = card()
            c.addView(label((if (me) "तुम" else aiName()) + "   " + fmt.format(Date(o.optLong("t"))), 10f, if (me) dim else cyan))
            c.addView(label(o.optString("x"), 14f, Color.WHITE), lp(WRAP, WRAP, 4))
            root.addView(c, lp(MATCH, WRAP, 8))
            i--
            n++
        }
        if (a.length() > 0) {
            val clr = btn("History saaf karo", Color.parseColor("#7a1020"), Color.WHITE)
            clr.setOnClickListener {
                JvStore.save(this, "hist", JSONArray())
                show(12)
            }
            root.addView(clr)
        }
        return scrollOf(root)
    }

    // ---------- Settings hub ----------
    private fun menuRow(c: LinearLayout, title: String, sub: String, idx: Int) {
        val r = card()
        r.addView(label(title, 15f, Color.WHITE))
        r.addView(label(sub, 11f, dim), lp(WRAP, WRAP, 2))
        r.setOnClickListener { show(idx) }
        c.addView(r, lp(MATCH, WRAP, 10))
    }

    private fun settingsScreen(): View {
        val root = column()
        root.addView(label("Settings", 26f, Color.WHITE))
        menuRow(root, "AI Core", "Model aur API keys (Groq, OpenAI awaaz, YouTube)", 3)
        menuRow(root, "Soul", "Naam aur assistant style", 9)
        menuRow(root, "Memory", "Jo baatein yaad rakhwani hain", 8)
        menuRow(root, "Studio", "YouTube comedy script, voiceover, Google Ads copy", 16)
        menuRow(root, "Website Designer", "AI se website plan, pages aur HTML code banao", 17)
        menuRow(root, "Internet Search", "Net se jawab, website padhna, mausam", 15)
        menuRow(root, "Social Manager", "Telegram, Facebook, Instagram, X, YouTube", 6)
        menuRow(root, "Tasks aur Reminders", "Kaam aur yaad dilane wale", 5)
        menuRow(root, "Apps, Web tools, Inbox", "Social apps, Google Ads, Studio, notifications", 14)
        menuRow(root, "Profile, Calls, Background", "Naam, call permissions, battery", 4)
        return scrollOf(root)
    }

    private fun webScreen(): View {
        val root = column()
        root.addView(label("Internet Search", 26f, Color.WHITE))
        root.addView(label("Awaaz se bhi: 'internet par X dhoondo', 'aaj ki khabar', 'Karachi ka mausam'", 12f, dim), lp(WRAP, WRAP, 4))
        val res = label("", 14f, Color.WHITE)
        val src = label("", 11f, dim)

        val c = card()
        c.addView(label("Net se jawab", 14f, Color.WHITE))
        val q = EditText(this)
        q.hint = "Kya jaanna hai?"
        q.setTextColor(Color.WHITE)
        q.setHintTextColor(Color.GRAY)
        c.addView(q)
        val b = btn("Dhoondo", cyan, dark)
        b.setOnClickListener {
            val t = q.text.toString().trim()
            if (t.isNotEmpty()) {
                res.text = "ढूँढ रही हूँ..."
                src.text = ""
                JvWeb.answer(this, t) { a, s ->
                    res.text = JvEmo.parse(a).second
                    src.text = s
                }
            }
        }
        c.addView(b)
        root.addView(c, lp(MATCH, WRAP, 16))

        val w = card()
        w.addView(label("Website padho", 14f, Color.WHITE))
        val u = EditText(this)
        u.hint = "https://..."
        u.setSingleLine(true)
        u.setTextColor(Color.WHITE)
        u.setHintTextColor(Color.GRAY)
        w.addView(u)
        val b2 = btn("Padho aur saar batao", cyan, dark)
        b2.setOnClickListener {
            val t = u.text.toString().trim()
            if (t.startsWith("http")) {
                res.text = "पढ़ रही हूँ..."
                src.text = ""
                JvWeb.page(this, t) { res.text = JvEmo.parse(it).second }
            } else {
                Toast.makeText(this, "Link https se shuru hona chahiye", Toast.LENGTH_SHORT).show()
            }
        }
        val b3 = btn("Browser mein kholo", Color.parseColor("#12402f"), Color.WHITE)
        b3.setOnClickListener {
            val t = u.text.toString().trim()
            if (t.startsWith("http")) openUrl(t, null)
        }
        w.addView(b2)
        w.addView(b3)
        root.addView(w, lp(MATCH, WRAP, 16))

        val r = card()
        r.addView(label("Jawab", 14f, cyan))
        r.addView(res, lp(MATCH, WRAP, 8))
        r.addView(src, lp(MATCH, WRAP, 10))
        root.addView(r, lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }

    private var lastScript = ""

    private fun ask(system: String, user: String, maxTok: Int, done: (String) -> Unit) {
        Thread {
            val r = try {
                JvWeb.llm(this, system, user, maxTok)
            } catch (e: Exception) {
                "Error: " + e.message
            }
            runOnUiThread { done(r) }
        }.start()
    }

    private fun copyText(t: String) {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("jarvis", t))
        Toast.makeText(this, "Copy ho gaya", Toast.LENGTH_SHORT).show()
    }

    private fun saveToDownloads(f: java.io.File, name: String): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val v = ContentValues()
            v.put(MediaStore.Downloads.DISPLAY_NAME, name)
            v.put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
            v.put(MediaStore.Downloads.RELATIVE_PATH, "Download/JARVIS")
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return false
            contentResolver.openOutputStream(uri)?.use { it.write(f.readBytes()) }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun studioScreen(): View {
        val root = column()
        val back = label("← Settings", 14f, cyan)
        back.setPadding(0, 0, 0, dp(8))
        back.setOnClickListener { show(13) }
        root.addView(back)
        root.addView(label("Studio", 26f, Color.WHITE))
        root.addView(label("Script aur voiceover app banati hai. Video jodna aur upload aap karte hain (YouTube Studio mein).", 12f, dim), lp(WRAP, WRAP, 4))

        // ---- YouTube comedy script ----
        val c = card()
        c.addView(label("YouTube comedy script", 14f, Color.WHITE))
        val topic = EditText(this)
        topic.hint = "Topic (jaise: bivi ka phone dhoondna)"
        topic.setTextColor(Color.WHITE)
        topic.setHintTextColor(Color.GRAY)
        c.addView(topic)
        val out = label(lastScript, 13f, Color.WHITE)
        out.setTextIsSelectable(true)
        val b1 = btn("Script, title, tags likho", cyan, dark)
        b1.setOnClickListener {
            val t = topic.text.toString().trim()
            if (t.isEmpty()) {
                Toast.makeText(this, "Pehle topic likho", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            out.text = "लिख रही हूँ..."
            ask(
                "Tum ek Hindi comedy YouTube writer ho. Devanagari Hindi mein likho. Format bilkul aisa: " +
                    "TITLE: ... DESCRIPTION: ... TAGS: ... THUMBNAIL: ... SCRIPT: ... " +
                    "SCRIPT voiceover ke liye 150 se 200 shabd ka ho: shuru mein hook, beech mein 3 chhote mazaakiya moments, aakhir mein punchline aur subscribe line. " +
                    "Koi ashleel, nafrat wali baat ya asli logon ka mazaak nahi.",
                "Topic: " + t, 1400
            ) { r ->
                lastScript = r
                out.text = r
            }
        }
        c.addView(b1)
        val b2 = btn("Copy", Color.parseColor("#12402f"), Color.WHITE)
        b2.setOnClickListener { if (lastScript.isNotEmpty()) copyText(lastScript) }
        c.addView(b2)
        val b3 = btn("Voiceover banao (Downloads/JARVIS mein save)", cyan, dark)
        b3.setOnClickListener {
            if (lastScript.isEmpty()) {
                Toast.makeText(this, "Pehle script likhwao", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val i = lastScript.indexOf("SCRIPT:")
            val vo = (if (i >= 0) lastScript.substring(i + 7) else lastScript).trim().take(1200)
            Toast.makeText(this, "Voiceover ban raha hai...", Toast.LENGTH_LONG).show()
            Thread {
                val r = JvGem.synth(this, vo, "khush")
                runOnUiThread {
                    val f = r.first
                    if (f == null) {
                        Toast.makeText(this, r.second, Toast.LENGTH_LONG).show()
                    } else {
                        val ok = saveToDownloads(f, "voiceover_" + System.currentTimeMillis() + ".wav")
                        Toast.makeText(this, if (ok) "Downloads/JARVIS mein save ho gaya" else "Save nahi hua, par sun lo", Toast.LENGTH_LONG).show()
                        try {
                            val mp = MediaPlayer()
                            mp.setDataSource(f.absolutePath)
                            mp.setOnCompletionListener { it.release() }
                            mp.prepare()
                            mp.start()
                        } catch (e: Exception) {
                        }
                    }
                }
            }.start()
        }
        c.addView(b3)
        val b4 = btn("YouTube Studio kholo", Color.parseColor("#12402f"), Color.WHITE)
        b4.setOnClickListener { openUrl("https://studio.youtube.com", null) }
        c.addView(b4)
        c.addView(out, lp(MATCH, WRAP, 12))
        root.addView(c, lp(MATCH, WRAP, 16))

        // ---- Google Ads copy ----
        val a = card()
        a.addView(label("Google Ads copy", 14f, Color.WHITE))
        val biz = EditText(this)
        biz.hint = "Business ya product (aur website link)"
        biz.minLines = 2
        biz.setTextColor(Color.WHITE)
        biz.setHintTextColor(Color.GRAY)
        a.addView(biz)
        val aout = label("", 13f, Color.WHITE)
        aout.setTextIsSelectable(true)
        var lastAd = ""
        val a1 = btn("Headlines, keywords, budget banao", cyan, dark)
        a1.setOnClickListener {
            val t = biz.text.toString().trim()
            if (t.isEmpty()) {
                Toast.makeText(this, "Pehle business likho", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            aout.text = "बना रही हूँ..."
            ask(
                "Tum Google Ads search campaign expert ho. Neeche diye business ke liye banao: 15 headlines (har ek 30 akshar se kam), " +
                    "4 descriptions (har ek 90 akshar se kam), 20 keywords (broad, phrase, exact ka mix), 10 negative keywords, " +
                    "roz ke budget ka sujhav, targeting aur landing page ke 3 sujhav. Saaf headings rakho. Jhooth, bade daave ya guarantee wali baatein Google ki policy ke khilaaf hain, unse bacho.",
                "Business: " + t, 1500
            ) { r ->
                lastAd = r
                aout.text = r
            }
        }
        a.addView(a1)
        val a2 = btn("Copy", Color.parseColor("#12402f"), Color.WHITE)
        a2.setOnClickListener { if (lastAd.isNotEmpty()) copyText(lastAd) }
        a.addView(a2)
        val a3 = btn("Google Ads kholo", Color.parseColor("#12402f"), Color.WHITE)
        a3.setOnClickListener { openUrl("https://ads.google.com", null) }
        a.addView(a3)
        a.addView(aout, lp(MATCH, WRAP, 12))
        a.addView(label("Campaign chalana (Launch dabana) Google Ads mein aap khud karte hain. App sirf copy aur plan tayyar karti hai.", 11f, dim), lp(WRAP, WRAP, 10))
        root.addView(a, lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }


    // ---------- Website Designer Studio ----------
    private var lastWebsiteCode = ""

    private fun websiteDesignerScreen(): View {
        val root = column()
        val back = label("← Settings", 14f, cyan)
        back.setPadding(0, 0, 0, dp(8))
        back.setOnClickListener { show(13) }
        root.addView(back)
        root.addView(label("Website Designer Studio", 24f, Color.WHITE))
        root.addView(label("Business details do, AI website ka plan, pages, text aur responsive HTML/CSS/JS banayegi. Hosting/publish alag service par hota hai.", 12f, dim), lp(WRAP, WRAP, 4))

        val c = card()
        c.addView(label("Website details", 14f, cyan))
        val name = EditText(this)
        name.hint = "Website / business ka naam"
        name.setTextColor(Color.WHITE); name.setHintTextColor(Color.GRAY)
        c.addView(name)
        val type = EditText(this)
        type.hint = "Website kis kaam ke liye? (shop, portfolio, agency...)"
        type.setTextColor(Color.WHITE); type.setHintTextColor(Color.GRAY)
        c.addView(type)
        val pages = EditText(this)
        pages.hint = "Zaroori pages (Home, About, Services, Contact...)"
        pages.setTextColor(Color.WHITE); pages.setHintTextColor(Color.GRAY)
        pages.setText("Home, About, Services, Contact")
        c.addView(pages)
        val style = EditText(this)
        style.hint = "Design colors / style (optional)"
        style.setTextColor(Color.WHITE); style.setHintTextColor(Color.GRAY)
        c.addView(style)

        val result = label("", 12f, Color.WHITE)
        result.setTextIsSelectable(true)
        val code = label(lastWebsiteCode, 11f, Color.WHITE)
        code.typeface = Typeface.MONOSPACE
        code.setTextIsSelectable(true)
        val status = label("Generated website code yahan aayega.", 11f, dim)

        val make = btn("Website plan aur complete HTML code banao", cyan, dark)
        make.setOnClickListener {
            val n = name.text.toString().trim()
            val t = type.text.toString().trim()
            if (n.isEmpty() || t.isEmpty()) {
                Toast.makeText(this, "Website ka naam aur purpose likho", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            status.text = "Website design aur code ban raha hai..."
            result.text = ""
            code.text = ""
            val prompt = "Create a polished, mobile-first, responsive website as ONE self-contained HTML file. " +
                "Include embedded CSS and vanilla JavaScript, accessible semantic HTML, responsive navigation, clear CTA buttons, " +
                "professional layout, realistic original copy, and working front-end interactions. " +
                "Do not use external libraries, paid APIs, fake testimonials, fake payment processing, or claim backend functions work. " +
                "Output exactly two sections: WEBSITE PLAN (pages, sections, colors, typography, features) then HTML CODE with a complete document. " +
                "Keep code compact but complete. Use safe placeholder contact details rather than inventing real ones."
            val brief = "Business/site name: " + n + "\nPurpose: " + t + "\nPages: " + pages.text.toString() +
                "\nStyle/colors: " + style.text.toString() + "\nCreate the plan and full HTML."
            ask(prompt, brief, 6000) { answer ->
                result.text = answer
                val start = answer.indexOf("<!DOCTYPE html>", ignoreCase = true).let { if (it >= 0) it else answer.indexOf("<html", ignoreCase = true) }
                val end = answer.lastIndexOf("</html>", ignoreCase = true)
                lastWebsiteCode = if (start >= 0 && end >= start) answer.substring(start, end + 7).trim() else ""
                code.text = if (lastWebsiteCode.isNotEmpty()) lastWebsiteCode else "HTML code detect nahi hua. Neeche AI ka complete jawab hai; dobara generate ya copy kar sakte ho."
                status.text = if (lastWebsiteCode.isNotEmpty()) "Website code ready. Copy ya HTML file save karo." else "Plan ready; code ko answer se check karo."
            }
        }
        c.addView(make)
        val cp = btn("HTML code copy karo", Color.parseColor("#12402f"), Color.WHITE)
        cp.setOnClickListener {
            if (lastWebsiteCode.isNotEmpty()) copyText(lastWebsiteCode)
            else Toast.makeText(this, "Pehle website code generate karo", Toast.LENGTH_SHORT).show()
        }
        c.addView(cp)
        val save = btn("HTML file Downloads mein save karo", Color.parseColor("#12402f"), Color.WHITE)
        save.setOnClickListener {
            if (lastWebsiteCode.isEmpty()) {
                Toast.makeText(this, "Pehle HTML code generate karo", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, "website_" + System.currentTimeMillis() + ".html")
                    put(MediaStore.Downloads.MIME_TYPE, "text/html")
                    put(MediaStore.Downloads.RELATIVE_PATH, "Download/JARVIS")
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri == null) Toast.makeText(this, "File save nahi hui", Toast.LENGTH_LONG).show()
                else {
                    contentResolver.openOutputStream(uri)?.use { it.write(lastWebsiteCode.toByteArray(Charsets.UTF_8)) }
                    Toast.makeText(this, "Downloads/JARVIS mein HTML save ho gayi", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Save error: " + e.message, Toast.LENGTH_LONG).show()
            }
        }
        c.addView(save)
        c.addView(status, lp(MATCH, WRAP, 10))
        c.addView(label("Website plan aur AI ka jawab", 13f, cyan), lp(WRAP, WRAP, 14))
        c.addView(result, lp(MATCH, WRAP, 6))
        c.addView(label("HTML source code", 13f, cyan), lp(WRAP, WRAP, 14))
        c.addView(code, lp(MATCH, WRAP, 6))
        root.addView(c, lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }

    // ---------- Memory ----------
    private fun memoryScreen(): View {
        val root = column()
        root.addView(label("Memory", 26f, Color.WHITE))
        root.addView(label("Awaaz se bhi bolo: 'yaad rakho ki ...'", 12f, dim), lp(WRAP, WRAP, 4))
        val c = card()
        val et = EditText(this)
        et.hint = "Kuch yaad rakhwao..."
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(Color.GRAY)
        c.addView(et)
        val b = btn("Yaad rakho", cyan, dark)
        b.setOnClickListener {
            val t = et.text.toString().trim()
            if (t.isNotEmpty()) {
                JvStore.addMem(this, t)
                show(8)
            }
        }
        c.addView(b)
        val a = JvStore.load(this, "memory")
        for (i in 0 until a.length()) {
            val r = label("•  " + a.optString(i), 14f, Color.WHITE)
            r.setPadding(0, dp(10), 0, dp(10))
            r.setOnLongClickListener {
                a.remove(i)
                JvStore.save(this, "memory", a)
                show(8)
                true
            }
            c.addView(r)
        }
        if (a.length() > 0) c.addView(label("Der tak dabao: hata do.", 11f, dim))
        root.addView(c, lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }

    // ---------- Soul ----------
    private fun soulScreen(): View {
        val root = column()
        root.addView(label("Soul", 26f, Color.WHITE))
        val c = card()
        c.addView(label("Naam", 14f, Color.WHITE))
        val ne = EditText(this)
        ne.setText(aiName())
        ne.setSingleLine(true)
        ne.setTextColor(Color.WHITE)
        c.addView(ne)
        val nb = btn("Naam save karo", cyan, dark)
        nb.setOnClickListener {
            val n = ne.text.toString().trim()
            if (n.isNotEmpty()) {
                prefs.edit().putString("ai_name", n).apply()
                Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
            }
        }
        c.addView(nb)
        root.addView(c, lp(MATCH, WRAP, 16))

        val pc = card()
        pc.addView(label("Persona", 14f, Color.WHITE))
        val cur = prefs.getString("soul", "friend") ?: "friend"
        val opts = listOf(
            "friend" to "Friendly assistant",
            "funny" to "Mazaakiya / Shararti mode",
            "pro" to "Professional assistant"
        )
        for (o in opts) {
            val on = cur == o.first
            val r = label((if (on) "◉  " else "○  ") + o.second, 15f, if (on) cyan else Color.WHITE)
            r.setPadding(0, dp(12), 0, dp(12))
            r.setOnClickListener {
                prefs.edit().putString("soul", o.first).apply()
                show(9)
            }
            pc.addView(r)
        }
        root.addView(pc, lp(MATCH, WRAP, 16))

        val xc = card()
        xc.addView(label("Apni khaas hidayat", 14f, Color.WHITE))
        val xe = EditText(this)
        xe.hint = "Jaise: jawab chhote aur mazaakiya rakho"
        xe.minLines = 3
        xe.setText(prefs.getString("soul_extra", ""))
        xe.setTextColor(Color.WHITE)
        xe.setHintTextColor(Color.GRAY)
        xc.addView(xe)
        val xb = btn("Save karo", cyan, dark)
        xb.setOnClickListener {
            prefs.edit().putString("soul_extra", xe.text.toString().trim()).apply()
            Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
        }
        xc.addView(xb)
        root.addView(xc, lp(MATCH, WRAP, 16))
        return scrollOf(root)
    }


    // ---------- boot screen ----------

    private fun showSplash(next: View) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setPadding(dp(24), dp(60), dp(24), dp(40))
        box.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#020806"), Color.parseColor("#04130d")))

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
        og.setColor(Color.parseColor("#0b2a20"))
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
        bar.progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#0f2a20"))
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
        // Optional contacts and calendar access only; calls open the dialer for confirmation.
        val more = listOf(
            Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALENDAR
        )
        for (pm in more) {
            if (checkSelfPermission(pm) != PackageManager.PERMISSION_GRANTED) l.add(pm)
        }
        return l.toTypedArray()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        JvCfg.model = model()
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
        if (c == 2) {
            Toast.makeText(this, "Ijazat check ho gayi", Toast.LENGTH_SHORT).show()
            show(tab)
            return
        }
        if (!hasMic()) Toast.makeText(this, "Mic ki ijazat chahiye", Toast.LENGTH_LONG).show()
        else if (hasKey()) go()
    }
}

class OrbView(c: Context) : View(c) {
    var color: Int = Color.parseColor("#19f5a0")
    var active: Boolean = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pts = ArrayList<FloatArray>()
    private val t0 = System.nanoTime()

    init {
        val n = 190
        for (i in 0 until n) {
            val y = 1f - 2f * (i + 0.5f) / n
            val r = Math.sqrt((1f - y * y).toDouble()).toFloat()
            val phi = (i * 2.3999632f).toDouble()
            pts.add(floatArrayOf((Math.cos(phi) * r).toFloat(), y, (Math.sin(phi) * r).toFloat()))
        }
    }

    private fun al(a: Int): Int = (color and 0x00ffffff) or (a.coerceIn(0, 255) shl 24)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val rr = Math.min(w, h) * 0.34f
        val t = (System.nanoTime() - t0) / 1.0e9f
        val sp = if (active) 3.2f else 1.5f
        val amp = if (active) 0.07f else 0.03f
        val pulse = 1f + amp * Math.sin((t * sp).toDouble()).toFloat()
        val gr = rr * 2.0f * pulse
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, gr, intArrayOf(al(150), al(45), al(0)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, gr, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = al(110)
        canvas.drawCircle(cx, cy, rr * 1.4f * pulse, paint)
        paint.style = Paint.Style.FILL
        val ang = (t * 0.7f).toDouble()
        val ca = Math.cos(ang).toFloat()
        val sa = Math.sin(ang).toFloat()
        for (p in pts) {
            val x = p[0] * ca + p[2] * sa
            val z = -p[0] * sa + p[2] * ca
            val d = (z + 1f) / 2f
            paint.color = al((50 + 205 * d).toInt())
            canvas.drawCircle(cx + x * rr * pulse, cy + p[1] * rr * pulse, 1.4f + 2.4f * d, paint)
        }
        postInvalidateOnAnimation()
    }
}

class LinkView(c: Context) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t0 = System.nanoTime()
    private val cols = intArrayOf(
        Color.parseColor("#4fc3f7"), Color.parseColor("#ffb74d"),
        Color.parseColor("#e0e0e0"), Color.parseColor("#81c784")
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val cy = h / 2f
        val pillH = 44f * d
        val gap = 12f * d
        val total = 4f * pillH + 3f * gap
        val top = (h - total) / 2f
        val t = (System.nanoTime() - t0) / 1.0e9f
        for (i in 0 until 4) {
            val x0 = 0f
            val y0 = top + pillH / 2f + i * (pillH + gap)
            val x1 = w * 0.6f
            val y1 = y0
            val x2 = w + 18f * d
            val y2 = cy + (i - 1.5f) * 7f * d
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f * d
            paint.color = (cols[i] and 0x00ffffff) or (110 shl 24)
            val path = Path()
            path.moveTo(x0, y0)
            path.quadTo(x1, y1, x2, y2)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            for (k in 0 until 3) {
                val u = (t * 0.5f + k / 3f + i * 0.17f) % 1f
                val v = 1f - u
                val x = v * v * x0 + 2f * v * u * x1 + u * u * x2
                val y = v * v * y0 + 2f * v * u * y1 + u * u * y2
                paint.color = cols[i]
                canvas.drawCircle(x, y, (2.2f + 2.2f * u) * d, paint)
            }
        }
        postInvalidateOnAnimation()
    }
}
