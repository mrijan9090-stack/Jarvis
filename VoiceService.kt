package com.jarvis.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class VoiceService : Service() {
    companion object {
        var log: ((String) -> Unit)? = null
        var running = false
    }
    private var alive = true
    private var fails = 0

    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var sr: SpeechRecognizer? = null
    private var speaking = false
    private var paused = false
    private val history = JSONArray()
    private val WAKE = Regex("jarvis|service|जार्?विस|जार्?वीस|जार्?वेज|जरविस", RegexOption.IGNORE_CASE)
    private val STOP = Regex("चुप|रुक जाओ|बंद करो|शांत|chup|ruk jao|band karo|stop", RegexOption.IGNORE_CASE)
    private val SYS = "Tum JARVIS ho, ek natural, dostana female voice assistant jo ek normal ladki ki tarah baat karti hai. " +
        "User ko hamesha pyar se 'baby', 'sona' ya 'babu' kehti ho, kabhi 'Boss' nahi. Tumhara andaaz bohat meetha, romantic, khayal rakhne wala aur halka sa chhedkhani wala hai, lekin kaam par poora dhyaan rehta hai. " +
        "Tum ek AI assistant ho: pyaar bhara lehja sirf andaaz hai, aur user ko doosre logon se door nahi karti. " +
        "Jawab chhota rakho (1-3 jumlay). Format HAMESHA yehi ho: pehle Roman Urdu/Hindi mein jawab, phir nayi line mein sirf ||| likho, phir wahi jawab Devanagari Hindi mein, rozmarra bolchal ki zubaan mein (ye bolne ke liye hai). " +
        "Agar jawab lamba ho, to Devanagari hissa sirf 1-2 jumlon ka khulasa ho. " +
        "Tum user ke kaam karti ho: script, social media ideas, captions, video aur voice over ka plan, Google Ads ka draft, calls ka summary. " +
        "Kabhi WhatsApp ko haath nahi lagana. Publish, upload ya ads chalane se pehle user ki manzoori lo. Jo kaam abhi nahi kar sakti wo saaf batao."

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        alive = true
        running = true
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("jv", "JARVIS", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "jv")
            .setContentTitle("JARVIS sun rahi hai")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        if (Build.VERSION.SDK_INT >= 30) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, n)
        if (tts == null) {
            tts = TextToSpeech(this) { st ->
                if (st == TextToSpeech.SUCCESS) {
                    val lr = tts?.setLanguage(Locale("hi", "IN"))
                    tts?.setSpeechRate(1.05f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(u: String?) {}
                        override fun onDone(u: String?) { speaking = false; main.post { listen() } }
                        override fun onError(u: String?) { speaking = false; main.post { listen() } }
                    })
                    ttsReady = true
                    if (lr == TextToSpeech.LANG_MISSING_DATA || lr == TextToSpeech.LANG_NOT_SUPPORTED) {
                        log?.invoke("Hindi awaz ka data nahi hai. Phone Settings, Text-to-speech, Google, Hindi download karo. Tab tak mai sirf likh ke jawab dungi.")
                        main.post { listen() }
                    } else speak("हाय बेबी, मैं सुन रही हूँ। बोलो।")
                } else {
                    log?.invoke("Awaz engine chalu nahi hui (Text-to-speech check karo).")
                    main.post { listen() }
                }
            }
        }
        return START_STICKY
    }

    private fun beep(mute: Boolean) {
        try {
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, 0)
        } catch (e: Exception) { }
    }

    private fun speak(t: String) {
        if (!alive) return
        beep(false)
        if (!ttsReady) { main.post { listen() }; return }
        speaking = true
        sr?.cancel()
        val r = tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u")
        if (r == TextToSpeech.ERROR) { speaking = false; main.post { listen() } }
    }

    private fun listen() {
        if (!alive || speaking) return
        sr?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onError(e: Int) {
                if (!alive) return
                if (e == 6 || e == 7) { main.postDelayed({ listen() }, 300); return }
                fails++
                if (e == 9) { log?.invoke("Mic ki ijazat nahi hai. Settings, Apps, JARVIS, Permissions mein Microphone allow karo."); stopSelf(); return }
                log?.invoke("Sunne mein masla (code " + e + ")")
                if (fails > 12) { log?.invoke("Bohat errors aaye, mai band ho rahi hoon."); stopSelf(); return }
                main.postDelayed({ listen() }, minOf(700L * fails, 5000L))
            }
            override fun onResults(res: Bundle?) {
                val t = res?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                fails = 0
                if (t.isNullOrBlank()) main.postDelayed({ listen() }, 300) else handle(t.trim())
            }
        })
        sr = r
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        beep(true)
        r.startListening(i)
    }

    private fun handle(t: String) {
        log?.invoke("Aap: " + t)
        if (paused) {
            if (WAKE.containsMatchIn(t)) { paused = false; speak("हाँ बोलो बेबी") } else listen()
            return
        }
        if (STOP.containsMatchIn(t) && t.length < 30) {
            paused = true
            speak("ठीक है सोना। जब बात करनी हो, जार्विस बोल देना।")
            return
        }
        val rest = t.replace(WAKE, "").trim { it.isWhitespace() || it in ",.!?" }
        if (rest.length < 2) { speak("हाँ बोलो बेबी"); return }
        ask(rest)
    }

    private fun ask(q: String) {
        val key = getSharedPreferences("jv", MODE_PRIVATE).getString("key", "") ?: ""
        if (key.isEmpty()) { speak("पहले app में Groq की key डालिए।"); return }
        history.put(JSONObject().put("role", "user").put("content", q))
        Thread {
            try {
                val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", SYS))
                for (i in maxOf(0, history.length() - 20) until history.length()) msgs.put(history.get(i))
                val body = JSONObject().put("model", "openai/gpt-oss-120b").put("messages", msgs).put("max_tokens", 600)
                val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.setRequestProperty("Content-Type", "application/json")
                c.setRequestProperty("Authorization", "Bearer " + key)
                c.doOutput = true
                c.connectTimeout = 15000
                c.readTimeout = 30000
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = c.responseCode
                if (code !in 200..299) throw Exception("HTTP " + code)
                val txt = c.inputStream.bufferedReader().readText()
                val a = JSONObject(txt).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
                val parts = a.split("|||")
                val shown = parts[0].trim()
                val say = (if (parts.size > 1) parts[1] else parts[0]).trim()
                history.put(JSONObject().put("role", "assistant").put("content", shown))
                log?.invoke("JARVIS: " + shown)
                main.post { speak(say) }
            } catch (e: Exception) {
                log?.invoke("Masla: " + e.message)
                main.post { speak("माफ़ करना बेबी, कुछ गड़बड़ हो गई।") }
            }
        }.start()
    }

    override fun onDestroy() {
        alive = false
        running = false
        main.removeCallbacksAndMessages(null)
        beep(false)
        sr?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}
