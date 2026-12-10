package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.PowerManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------
// Bhaav (hansna, rona, udaas hona ...)
// ---------------------------------------------------------------
object JvEmo {
    // jawab ki shuruaat ke [tag] ko padhta hai, (bhaav, saaf text) lauta hai
    fun parse(raw: String): Pair<String, String> {
        val m = Regex("^\\s*[\\[(]([^\\])]{1,14})[\\])]\\s*").find(raw) ?: return Pair("normal", raw.trim())
        val t = m.groupValues[1].lowercase(Locale.getDefault())
        val e = when {
            t.contains("प्यार") || t.contains("pyar") || t.contains("pyaar") -> "pyar"
            t.contains("खुश") || t.contains("khush") -> "khush"
            t.contains("हँस") || t.contains("हंस") || t.contains("hans") -> "hansi"
            t.contains("उदास") || t.contains("udas") -> "udas"
            t.contains("रोना") || t.contains("rona") || t.contains("रो") -> "rona"
            t.contains("शरारत") || t.contains("shararat") -> "shararat"
            t.contains("नाराज") || t.contains("naraz") -> "naraz"
            else -> "normal"
        }
        return Pair(e, raw.substring(m.range.last + 1).trim())
    }

    fun emoji(e: String): String = when (e) {
        "pyar" -> "😍"
        "khush" -> "😊"
        "hansi" -> "😂"
        "udas" -> "😔"
        "rona" -> "😭"
        "shararat" -> "😏"
        "naraz" -> "😠"
        else -> ""
    }

    // ElevenLabs v3 ke audio tags
    fun tag(e: String): String = when (e) {
        "pyar" -> "[whispers] "
        "khush" -> "[excited] "
        "hansi" -> "[laughs] "
        "udas" -> "[sad] [sighs] "
        "rona" -> "[crying] "
        "shararat" -> "[mischievously] "
        "naraz" -> "[angry] "
        else -> ""
    }

    // purani awaaz ya phone ki awaaz ke liye likhi hui awaazein
    fun interj(e: String): String = when (e) {
        "hansi" -> "हा हा हा! "
        "rona" -> "सुँ... सुँ... "
        "udas" -> "हाय... "
        "shararat" -> "हीही... "
        "naraz" -> "हुँह! "
        else -> ""
    }

    // Gemini TTS ko style batane wali line
    fun gemLegacy(e: String): String = when (e) {
        "pyar" -> "Say in a soft, sweet, loving voice of a cute young girl talking to her boyfriend on the phone: "
        "khush" -> "Say cheerfully and excitedly: "
        "hansi" -> "Say while laughing happily, with real giggles: "
        "udas" -> "Say sadly, in a low, heavy voice: "
        "rona" -> "Say in a tearful, sobbing, broken voice, as if crying: "
        "shararat" -> "Say playfully and mischievously, teasing: "
        "naraz" -> "Say sounding annoyed and sulking: "
        else -> "Say in a cute, bright, happy, smiling young girl's natural voice, like a real girl chatting on a phone call: "
    }

    // Naye Gemini 3.8: style alag, hansi/rona jaise tags text ke andar
    fun gemStyle(e: String): String = when (e) {
        "pyar" -> "soft, sweet and loving, slightly whispery, like a cute young girl talking to her boyfriend, high pitch"
        "khush" -> "cheerful, excited and giggly, bright high pitch, smiling"
        "hansi" -> "laughing happily and playful, bright high pitch"
        "udas" -> "sad, low and heavy, slow"
        "rona" -> "tearful and sobbing, broken voice, slow"
        "shararat" -> "playful, teasing and mischievous, bright high pitch, smiling"
        "naraz" -> "annoyed and sulking, cute"
        else -> "cute, bright, happy young girl, warm, natural and conversational, smiling while speaking, slightly high pitch"
    }

    fun gemTag(e: String): String = when (e) {
        "khush" -> "<giggle> "
        "hansi" -> "<laugh> "
        "udas" -> "<sigh> "
        "rona" -> "<sob> "
        "shararat" -> "<giggle> "
        "naraz" -> "<sigh> "
        else -> ""
    }

    fun dPitch(e: String): Float = when (e) {
        "khush" -> 0.1f
        "hansi" -> 0.15f
        "udas" -> -0.15f
        "rona" -> -0.1f
        "pyar" -> 0.03f
        "shararat" -> 0.15f
        "naraz" -> -0.05f
        else -> 0f
    }

    fun dRate(e: String): Float = when (e) {
        "khush" -> 0.08f
        "hansi" -> 0.1f
        "udas" -> -0.15f
        "rona" -> -0.25f
        "pyar" -> -0.1f
        "shararat" -> 0.05f
        "naraz" -> 0.1f
        else -> 0f
    }

    fun settings(e: String): JSONObject {
        val st = when (e) {
            "khush" -> 0.35
            "hansi" -> 0.3
            "udas" -> 0.6
            "rona" -> 0.3
            "shararat" -> 0.35
            "naraz" -> 0.35
            "pyar" -> 0.55
            else -> 0.5
        }
        val sy = when (e) {
            "khush" -> 0.55
            "hansi" -> 0.6
            "udas" -> 0.5
            "rona" -> 0.7
            "shararat" -> 0.6
            "naraz" -> 0.65
            "pyar" -> 0.45
            else -> 0.3
        }
        return JSONObject().put("stability", st).put("similarity_boost", 0.8).put("style", sy).put("use_speaker_boost", true)
    }
}

// ---------------------------------------------------------------
// Gemini awaaz ka test (app se sunne ke liye)
// ---------------------------------------------------------------
object JvGem {
    private fun wavOf(pcm: ByteArray, rate: Int): ByteArray {
        val b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray())
        b.putInt(36 + pcm.size)
        b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray())
        b.putInt(16)
        b.putShort(1.toShort())
        b.putShort(1.toShort())
        b.putInt(rate)
        b.putInt(rate * 2)
        b.putShort(2.toShort())
        b.putShort(16.toShort())
        b.put("data".toByteArray())
        b.putInt(pcm.size)
        return b.array() + pcm
    }

    private fun post(url: String, key: String, body: JSONObject): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("x-goog-api-key", key)
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        return Pair(code, stream?.bufferedReader()?.use { it.readText() } ?: "")
    }

    private fun save(c: Context, audio: ByteArray, rate: Int): File {
        val isWav = audio.size > 12 && audio[0] == 'R'.code.toByte() && audio[1] == 'I'.code.toByte() &&
            audio[2] == 'F'.code.toByte() && audio[3] == 'F'.code.toByte()
        val f = File(c.cacheDir, "jv_gem_" + System.nanoTime() + ".wav")
        f.writeBytes(if (isWav) audio else wavOf(audio, rate))
        return f
    }

    fun synth(c: Context, text: String, e: String, withTag: Boolean = true): Pair<File?, String> {
        val p = c.getSharedPreferences("jv", Context.MODE_PRIVATE)
        val key = p.getString("key_gemini", "") ?: ""
        if (key.length < 20) return Pair(null, "Pehle Gemini key daalo")
        val voice = (p.getString("gem_voice", "") ?: "").trim().ifEmpty { "Leda" }
        var lastErr = "Gemini se awaaz nahi mili"
        try {
            // 1) naya Interactions API (Gemini 3.8 TTS): style alag, text sirf bolne wala
            val skip1 = System.currentTimeMillis() < p.getLong("gem_skip1", 0L)
            for (m in (if (skip1) emptyList<String>() else listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts"))) {
                val ann = JSONObject().put("type", "speech_metadata").put("style", JvEmo.gemStyle(e))
                val item = JSONObject().put("type", "text").put("text", (if (withTag) JvEmo.gemTag(e) else "") + text)
                    .put("annotations", JSONArray().put(ann))
                val body = JSONObject()
                    .put("model", m)
                    .put("input", JSONArray().put(JSONObject().put("type", "user_input").put("content", JSONArray().put(item))))
                    .put("response_format", JSONObject().put("type", "audio").put("mime_type", "audio/l16").put("sample_rate", 24000))
                    .put("generation_config", JSONObject().put("speech_config", JSONArray().put(JSONObject().put("voice", voice))))
                val r = post("https://generativelanguage.googleapis.com/v1beta/interactions", key, body)
                if (r.first in 200..299) {
                    var data = ""
                    val steps = JSONObject(r.second).optJSONArray("steps")
                    if (steps != null) {
                        for (i in 0 until steps.length()) {
                            val st = steps.getJSONObject(i)
                            if (st.optString("type") != "model_output") continue
                            val cont = st.optJSONArray("content") ?: continue
                            for (j in 0 until cont.length()) {
                                val ct = cont.getJSONObject(j)
                                if (ct.optString("type") == "audio" && ct.optString("data").isNotEmpty()) data = ct.optString("data")
                            }
                        }
                    }
                    if (data.isNotEmpty()) {
                        return Pair(save(c, android.util.Base64.decode(data, android.util.Base64.DEFAULT), 24000), "")
                    }
                    lastErr = "Gemini " + m + ": jawab mein awaaz nahi thi"
                } else {
                    lastErr = "Gemini " + m + " error " + r.first + ": " + r.second.take(100)
                    if (r.first == 429) return Pair(null, lastErr)
                }
            }
            if (!skip1) p.edit().putLong("gem_skip1", System.currentTimeMillis() + 3600000L).apply()
            // 2) purane models (generateContent)
            for (m in listOf("gemini-3.1-flash-tts-preview", "gemini-2.5-flash-preview-tts")) {
                val part = JSONObject().put("text", JvEmo.gemLegacy(e) + text)
                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(part))))
                    .put("generationConfig", JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig",
                            JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))))
                val r = post("https://generativelanguage.googleapis.com/v1beta/models/" + m + ":generateContent", key, body)
                if (r.first in 200..299) {
                    val id = JSONObject(r.second).getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData")
                    var rate = 24000
                    val rm = Regex("rate=(\\d+)").find(id.optString("mimeType", ""))
                    if (rm != null) rate = rm.groupValues[1].toInt()
                    return Pair(save(c, android.util.Base64.decode(id.getString("data"), android.util.Base64.DEFAULT), rate), "")
                }
                lastErr = "Gemini " + m + " error " + r.first + ": " + r.second.take(100)
                if (r.first == 429) return Pair(null, lastErr)
            }
            return Pair(null, lastErr)
        } catch (ex: Exception) {
            return Pair(null, "Gemini masla: " + ex.message)
        }
    }
}

// ---------------------------------------------------------------
// Video banana: voiceover + captions -> MP4 (H.264 + AAC), bina kisi library ke
// ---------------------------------------------------------------
object JvVideo {
    private const val W = 720
    private const val H = 1280
    private const val FPS = 5

    private fun frameBitmap(text: String, idx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), Color.parseColor("#02120c"), Color.parseColor("#0a3d2c"), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        p.shader = null
        p.color = Color.parseColor("#19f5a0")
        p.alpha = 90
        cv.drawCircle(W / 2f, 300f, 140f + (idx % 3) * 6f, p)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.color = Color.WHITE
        tp.textSize = 52f
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, W - 120)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        cv.save()
        cv.translate(60f, (H - layout.height) / 2f + 120f)
        layout.draw(cv)
        cv.restore()
        return bmp
    }

    private fun toYuv(bmp: Bitmap, semi: Boolean): ByteArray {
        val px = IntArray(W * H)
        bmp.getPixels(px, 0, W, 0, 0, W, H)
        val out = ByteArray(W * H * 3 / 2)
        var yi = 0
        for (j in 0 until H) {
            for (i in 0 until W) {
                val c = px[j * W + i]
                val r = (c shr 16) and 0xff
                val g = (c shr 8) and 0xff
                val b = c and 0xff
                out[yi++] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255).toByte()
            }
        }
        var ui = W * H
        val vBase = W * H + (W / 2) * (H / 2)
        var k = 0
        var j = 0
        while (j < H) {
            var i = 0
            while (i < W) {
                val c = px[j * W + i]
                val r = (c shr 16) and 0xff
                val g = (c shr 8) and 0xff
                val b = c and 0xff
                val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                if (semi) {
                    out[ui++] = u
                    out[ui++] = v
                } else {
                    out[W * H + k] = u
                    out[vBase + k] = v
                    k++
                }
                i += 2
            }
            j += 2
        }
        return out
    }

    private fun videoEncoder(vf: MediaFormat): Pair<MediaCodec, Boolean> {
        var semi = true
        var enc = MediaCodec.createEncoderByType("video/avc")
        try {
            vf.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)
            enc.configure(vf, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (e: Exception) {
            enc.release()
            enc = MediaCodec.createEncoderByType("video/avc")
            semi = false
            vf.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar)
            enc.configure(vf, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        return Pair(enc, semi)
    }

    // sahi hone par null, warna galti ka matlab
    fun make(wav: File, script: String, out: File, progress: (String) -> Unit): String? {
        var venc: MediaCodec? = null
        var aenc: MediaCodec? = null
        var mux: MediaMuxer? = null
        var started = false
        try {
            val bytes = wav.readBytes()
            if (bytes.size < 200) return "Voiceover file khali hai"
            val rate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val pcm = bytes.copyOfRange(44, bytes.size)
            val durSec = pcm.size / 2.0 / rate
            val frames = Math.max(FPS, (durSec * FPS).toInt() + FPS)
            var lines = script.split(Regex("(?<=[।.!?])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) lines = listOf(script.trim())

            val vf = MediaFormat.createVideoFormat("video/avc", W, H)
            vf.setInteger(MediaFormat.KEY_BIT_RATE, 1200000)
            vf.setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            vf.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            val vp = videoEncoder(vf)
            val v = vp.first
            val semi = vp.second
            venc = v
            v.start()

            val af = MediaFormat.createAudioFormat("audio/mp4a-latm", rate, 1)
            af.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            af.setInteger(MediaFormat.KEY_BIT_RATE, 64000)
            af.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            val a = MediaCodec.createEncoderByType("audio/mp4a-latm")
            a.configure(af, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            aenc = a
            a.start()

            if (out.exists()) out.delete()
            val m = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            mux = m

            var vTrack = -1
            var aTrack = -1
            var vFmt = false
            var aFmt = false
            var vDone = false
            var aDone = false
            var vIn = 0
            var vInDone = false
            var aPos = 0
            var aInDone = false
            var curCap = -1
            var curYuv = ByteArray(0)
            val t0 = System.currentTimeMillis()
            var lastPct = -1

            fun drain(c: MediaCodec, video: Boolean) {
                val info = MediaCodec.BufferInfo()
                while (true) {
                    if (((video && vFmt) || (!video && aFmt)) && !started) return
                    val idx = c.dequeueOutputBuffer(info, 0)
                    if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) return
                    if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val tr = m.addTrack(c.outputFormat)
                        if (video) {
                            vTrack = tr
                            vFmt = true
                        } else {
                            aTrack = tr
                            aFmt = true
                        }
                        if (vFmt && aFmt && !started) {
                            m.start()
                            started = true
                        }
                        continue
                    }
                    if (idx < 0) continue
                    val buf = c.getOutputBuffer(idx)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                    if (info.size > 0 && buf != null && started) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        m.writeSampleData(if (video) vTrack else aTrack, buf, info)
                    }
                    c.releaseOutputBuffer(idx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        if (video) vDone = true else aDone = true
                        return
                    }
                }
            }

            while (!(vDone && aDone)) {
                if (System.currentTimeMillis() - t0 > 600000L) return "Video banane mein bahut der lag gayi"
                if (!vInDone) {
                    val idx = v.dequeueInputBuffer(0)
                    if (idx >= 0) {
                        if (vIn >= frames) {
                            v.queueInputBuffer(idx, 0, 0, vIn * 1000000L / FPS, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            vInDone = true
                        } else {
                            val cap = Math.min(lines.size - 1, vIn * lines.size / frames)
                            if (cap != curCap) {
                                curCap = cap
                                val bmp = frameBitmap(lines[cap], vIn)
                                curYuv = toYuv(bmp, semi)
                                bmp.recycle()
                            }
                            val ib = v.getInputBuffer(idx)
                            if (ib == null || ib.capacity() < curYuv.size) return "Is phone ka video encoder nahi chal paya"
                            ib.clear()
                            ib.put(curYuv)
                            v.queueInputBuffer(idx, 0, curYuv.size, vIn * 1000000L / FPS, 0)
                            vIn++
                            val pct = vIn * 100 / frames
                            if (pct / 10 != lastPct / 10) {
                                lastPct = pct
                                progress("Video ban raha hai: " + pct + "%")
                            }
                        }
                    }
                }
                if (!aInDone) {
                    val idx = a.dequeueInputBuffer(0)
                    if (idx >= 0) {
                        val ib = a.getInputBuffer(idx)
                        if (aPos >= pcm.size || ib == null) {
                            a.queueInputBuffer(idx, 0, 0, aPos / 2 * 1000000L / rate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            aInDone = true
                        } else {
                            val nn = Math.min(4096, pcm.size - aPos)
                            ib.clear()
                            ib.put(pcm, aPos, nn)
                            a.queueInputBuffer(idx, 0, nn, aPos / 2 * 1000000L / rate, 0)
                            aPos += nn
                        }
                    }
                }
                drain(v, true)
                drain(a, false)
                Thread.sleep(1)
            }
            return null
        } catch (ex: Exception) {
            return "Video banane mein galti: " + ex.message
        } finally {
            try {
                if (started) mux?.stop()
            } catch (e: Exception) {
            }
            try {
                mux?.release()
            } catch (e: Exception) {
            }
            try {
                venc?.stop()
                venc?.release()
            } catch (e: Exception) {
            }
            try {
                aenc?.stop()
                aenc?.release()
            } catch (e: Exception) {
            }
        }
    }
}

// ---------------------------------------------------------------
// Awaaz (TTS) ka chunav aur setting
// ---------------------------------------------------------------
object JvVoice {
    fun candidates(t: TextToSpeech): List<Voice> {
        return try {
            val all: Set<Voice> = t.voices ?: emptySet()
            all.filter {
                (it.locale.language == "hi" || it.locale.language == "ur") &&
                    it.features?.contains("notInstalled") != true
            }.sortedBy { it.name }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun apply(t: TextToSpeech, p: SharedPreferences, e: String = "normal") {
        try {
            t.setPitch(Math.max(0.5f, 0.6f + p.getInt("pitch", 65) / 100f + JvEmo.dPitch(e)))
            t.setSpeechRate(Math.max(0.4f, 0.5f + p.getInt("rate", 45) / 100f + JvEmo.dRate(e)))
            t.setLanguage(Locale("hi", "IN"))
            val want = p.getString("voice", "") ?: ""
            val list = candidates(t)
            val v = list.firstOrNull { it.name == want }
                ?: list.maxByOrNull { it.quality * 2 + (if (it.isNetworkConnectionRequired) 1 else 0) }
            if (v != null) t.setVoice(v)
        } catch (e: Exception) {
        }
    }
}

object JvRemind {
    fun add(c: Context, text: String, at: Long) {
        val id = (at % 1000000000L).toInt()
        val i = Intent(c, ReminderReceiver::class.java)
        i.putExtra("text", text)
        val pi = PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        val arr = JvStore.load(c, "reminders")
        arr.put(JSONObject().put("text", text).put("at", at))
        JvStore.save(c, "reminders", arr)
    }

    // "10 minute baad", "kal subah 8:30 baje", "shaam 6 baje" -> samay (millis)
    fun parseTime(raw: String): Long? {
        val t = raw.lowercase(Locale.getDefault())
        val now = Calendar.getInstance()
        val mn = Regex("(\\d+)\\s*(मिनट|minute|min)").find(t)
        if (mn != null) return now.timeInMillis + mn.groupValues[1].toLong() * 60000L
        val hr = Regex("(\\d+)\\s*(घंटे|घण्टे|ghante|hour)").find(t)
        if (hr != null) return now.timeInMillis + hr.groupValues[1].toLong() * 3600000L
        var h: Int
        var m = 0
        val clock = Regex("(\\d{1,2})[:.](\\d{2})").find(t)
        if (clock != null) {
            h = clock.groupValues[1].toInt()
            m = clock.groupValues[2].toInt()
        } else {
            val one = Regex("(\\d{1,2})\\s*(बजे|baje|am|pm)").find(t) ?: return null
            h = one.groupValues[1].toInt()
        }
        if (h > 23 || m > 59) return null
        val pm = t.contains("शाम") || t.contains("रात") || t.contains("evening") || t.contains("night") || t.contains("pm")
        if (pm && h < 12) h += 12
        if ((t.contains("दोपहर") || t.contains("afternoon")) && h in 1..6) h += 12
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, h)
        cal.set(Calendar.MINUTE, m)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (t.contains("कल") || t.contains("kal") || t.contains("tomorrow")) cal.add(Calendar.DAY_OF_YEAR, 1)
        else if (cal.timeInMillis <= now.timeInMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }
}

// ---------------------------------------------------------------
// Commands: YouTube, Google, websites, social apps, calls
// WhatsApp ko kabhi nahi chhuna
// ---------------------------------------------------------------
object JvActions {
    private val WA = listOf(
        "whatsapp", "whats app", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप",
        "वॉट्सएप", "व्हॉट्सएप", "व्हाट्स", "वाट्सएप", "वाट्सऐप"
    )
    private val FILLER = setOf(
        "par", "pe", "पर", "पे", "में", "mein", "ko", "को", "chalao", "चलाओ", "खोलो", "kholo",
        "khol", "खोल", "open", "play", "प्ले", "search", "सर्च", "करो", "karo", "kar", "कर", "दो",
        "do", "लगाओ", "lagao", "dikhao", "दिखाओ", "ढूंढो", "ढूँढो", "dhundo", "dhoondo", "ज़रा", "जरा",
        "zara", "please", "प्लीज", "का", "ka", "की", "ki", "जी", "ji"
    )
    private val OPEN = listOf(
        "khol", "open", "chalao", "चलाओ", "खोल", "लगाओ", "lagao", "launch", "चला", "dikhao", "दिखाओ"
    )
    private val CALLW = listOf("call", "कॉल", "कोल", "फोन", "फ़ोन", "phone")

    private fun has(t: String, words: List<String>): Boolean = words.any { t.contains(it) }

    private fun strip(t: String, drop: List<String>): String {
        var x = t
        for (d in drop) x = x.replace(d, " ")
        return x.split(" ", "\n").filter { it.isNotBlank() && !FILLER.contains(it) }.joinToString(" ").trim()
    }

    fun hasPerm(c: Context, p: String): Boolean =
        c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    // ---------- launching ----------
    private fun launch(c: Context, i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            c.startActivity(i)
        } catch (e: Exception) {
        }
        if (c !is Activity) {
            // Android background se app kholne nahi deta, isliye tap wali notification bhi
            try {
                val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= 26) {
                    nm.createNotificationChannel(NotificationChannel("jv_act", "JARVIS actions", NotificationManager.IMPORTANCE_HIGH))
                }
                val pi = PendingIntent.getActivity(
                    c, (System.currentTimeMillis() % 100000L).toInt(), i,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, "jv_act") else Notification.Builder(c)
                b.setContentTitle("JARVIS")
                b.setContentText("खोलने के लिए यहाँ दबाओ")
                b.setSmallIcon(android.R.drawable.ic_menu_view)
                b.setContentIntent(pi)
                b.setAutoCancel(true)
                nm.notify(77, b.build())
            } catch (e: Exception) {
            }
        }
    }

    fun openApp(c: Context, url: String, pkg: String?) {
        if (pkg == "com.whatsapp" || url.contains("wa.me") || url.contains("whatsapp")) return
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        if (pkg != null && c.packageManager.getLaunchIntentForPackage(pkg) != null) i.setPackage(pkg)
        launch(c, i)
    }

    fun youtube(c: Context, q: String) {
        openApp(c, "https://www.youtube.com/results?search_query=" + Uri.encode(q), "com.google.android.youtube")
    }

    fun google(c: Context, q: String) {
        openApp(c, "https://www.google.com/search?q=" + Uri.encode(q), null)
    }

    // ---------- contacts ----------
    fun lookup(c: Context, name: String): Pair<String, String>? {
        if (!hasPerm(c, Manifest.permission.READ_CONTACTS)) return null
        try {
            val cur = c.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                arrayOf("%" + name + "%"),
                null
            ) ?: return null
            cur.use {
                if (it.moveToFirst()) return Pair(it.getString(0), it.getString(1))
            }
            // naam Hindi mein bola, contact Roman mein (ya ulta): awaaz ke dhaanche se milao
            val all = c.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null, null, null
            ) ?: return null
            val q = skel(name)
            if (q.length < 2) {
                all.close()
                return null
            }
            var best: Pair<String, String>? = null
            var bestScore = 0
            all.use {
                var n = 0
                while (it.moveToNext() && n < 3000) {
                    n++
                    val nm = it.getString(0) ?: continue
                    val sk = skel(nm)
                    if (sk.isEmpty()) continue
                    val score = if (sk == q) 100 else if (sk.contains(q) || q.contains(sk)) 50 + Math.min(sk.length, q.length) else 0
                    if (score > bestScore) {
                        bestScore = score
                        best = Pair(nm, it.getString(1))
                    }
                }
            }
            if (bestScore > 0) return best
        } catch (e: Exception) {
        }
        return null
    }

    // Hindi/Roman naam ko ek jaisi "consonant skeleton" mein badalna (Arif / आरिफ़ -> rf)
    private fun skel(s: String): String {
        val m = mapOf(
            'क' to "k", 'ख' to "k", 'ग' to "g", 'घ' to "g", 'च' to "c", 'छ' to "c", 'ज' to "j", 'झ' to "j",
            'ट' to "t", 'ठ' to "t", 'ड' to "d", 'ढ' to "d", 'ण' to "n", 'त' to "t", 'थ' to "t", 'द' to "d",
            'ध' to "d", 'न' to "n", 'प' to "p", 'फ' to "f", 'ब' to "b", 'भ' to "b", 'म' to "m", 'य' to "y",
            'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "s", 'ष' to "s", 'स' to "s", 'ह' to "h"
        )
        val sb = StringBuilder()
        for (ch in s.lowercase(Locale.getDefault())) {
            val x: String = when {
                m.containsKey(ch) -> m[ch] ?: ""
                ch in 'a'..'z' -> {
                    when (ch) {
                        'a', 'e', 'i', 'o', 'u', 'h', 'y' -> ""
                        'z' -> "j"
                        'w' -> "v"
                        'q' -> "k"
                        'x' -> "ks"
                        else -> ch.toString()
                    }
                }
                else -> ""
            }
            for (cc in x) {
                if (sb.isEmpty() || sb[sb.length - 1] != cc) sb.append(cc)
            }
        }
        return sb.toString().replace("c", "k")
    }

    fun contactName(c: Context, number: String): String? {
        if (!hasPerm(c, Manifest.permission.READ_CONTACTS)) return null
        try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            val cur = c.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null) ?: return null
            cur.use {
                if (it.moveToFirst()) return it.getString(0)
            }
        } catch (e: Exception) {
        }
        return null
    }

    // ---------- calls ----------
    // sidhi call lagi to true, warna dialer khola gaya to false
    private fun placeCall(c: Context, num: String): Boolean {
        if (!hasPerm(c, Manifest.permission.CALL_PHONE)) {
            launch(c, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(num))))
            return false
        }
        return try {
            val tm = c.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            tm.placeCall(Uri.fromParts("tel", num, null), Bundle())
            true
        } catch (e: Exception) {
            launch(c, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(num))))
            false
        }
    }

    private fun answerCall(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26 || !hasPerm(c, Manifest.permission.ANSWER_PHONE_CALLS)) return false
        return try {
            val tm = c.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            tm.acceptRingingCall()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun rejectCall(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 28 || !hasPerm(c, Manifest.permission.ANSWER_PHONE_CALLS)) return false
        return try {
            val tm = c.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            tm.endCall()
        } catch (e: Exception) {
            false
        }
    }

    // call uthao / kaat do
    fun callControl(c: Context, t: String): String? {
        val ans = listOf("uth", "उठा", "receive", "रिसीव", "ले लो")
        val rej = listOf("kaat", "काट", "cut", "कट", "reject", "रिजेक्ट", "डिसकनेक्ट")
        val bareAns = listOf("उठा लो", "उठाओ", "utha lo", "uthao")
        val bareRej = listOf("काट दो", "कट कर दो", "kaat do", "काटो")
        val isAns = (has(t, CALLW) && has(t, ans)) || has(t, bareAns)
        val isRej = (has(t, CALLW) && has(t, rej)) || has(t, bareRej)
        if (isAns) {
            return if (answerCall(c)) "ठीक है बेबी, कॉल उठा ली।"
            else "बेबी, कॉल उठाने के लिए Profile में कॉल की इजाज़त दो।"
        }
        if (isRej) {
            return if (rejectCall(c)) "ठीक है बेबी, कॉल काट दी।"
            else "बेबी, कॉल काटने के लिए Profile में कॉल की इजाज़त दो।"
        }
        return null
    }

    // ---------- YouTube channel stats (YouTube Data API key chahiye) ----------
    fun isChannelQuery(t: String): Boolean =
        has(t, listOf("चैनल", "channel", "यूट्यूब", "youtube")) &&
            has(t, listOf("सब्सक्राइबर", "subscriber", "व्यू", "views", "स्टैट", "stat", "कितने", "kitne", "कितनी")) &&
            !has(t, listOf("अपलोड", "upload", "बना", "create", "डाल", "पोस्ट", "post", "शेड्यूल", "schedule"))

    fun channelStats(c: Context, cb: (String) -> Unit) {
        val p = c.getSharedPreferences("jv", Context.MODE_PRIVATE)
        if ((p.getString("g_refresh", "") ?: "").isNotEmpty()) {
            Thread {
                val r = try {
                    JvSocial.ytSummary(c, true)
                } catch (e: Exception) {
                    "बेबी, YouTube से जुड़ने में गड़बड़ है।"
                }
                Handler(Looper.getMainLooper()).post { cb(r) }
            }.start()
            return
        }
        val key = p.getString("yt_key", "") ?: ""
        var ch = (p.getString("yt_channel", "") ?: "").trim()
        if (key.length < 20 || ch.isEmpty()) {
            cb("बेबी, पहले AI Core में YouTube API key और चैनल का नाम डालो।")
            return
        }
        Thread {
            val reply = try {
                if (!ch.startsWith("@") && !ch.startsWith("UC")) ch = "@" + ch
                val q = if (ch.startsWith("UC")) "id=" + Uri.encode(ch) else "forHandle=" + Uri.encode(ch)
                val u = "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&" + q + "&key=" + Uri.encode(key)
                val conn = URL(u).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 20000
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val txt = stream.bufferedReader().use { it.readText() }
                if (code in 200..299) {
                    val items = JSONObject(txt).optJSONArray("items")
                    if (items == null || items.length() == 0) "बेबी, यह चैनल नहीं मिला। नाम चेक करो।"
                    else {
                        val o = items.getJSONObject(0)
                        val title = o.getJSONObject("snippet").optString("title")
                        val st = o.getJSONObject("statistics")
                        "बेबी, " + title + " के " + st.optString("subscriberCount", "?") + " सब्सक्राइबर, " +
                            st.optString("viewCount", "?") + " व्यूज़ और " + st.optString("videoCount", "?") + " वीडियो हैं।"
                    }
                } else "बेबी, YouTube API ने मना कर दिया (" + code + "), key चेक करो।"
            } catch (e: Exception) {
                "बेबी, नेट में कुछ गड़बड़ है।"
            }
            Handler(Looper.getMainLooper()).post { cb(reply) }
        }.start()
    }

    fun isYes(t: String): Boolean =
        has(t, listOf("हाँ", "हां", "haan", "han ", "kar do", "कर दो", "करदो", "भेज दो", "bhej do", "ठीक है", "theek hai", "yes", "ओके", "डाल दो", "dal do"))

    // "telegram par message bhejo <text>", "tweet karo <text>", "facebook par post karo <text>"
    fun parsePost(raw: String): Pair<String, String>? {
        val t = raw.lowercase(Locale.getDefault())
        val verbs = listOf("post", "पोस्ट", "tweet", "ट्वीट", "likho", "लिखो", "bhejo", "भेजो", "share", "शेयर", "message", "मैसेज")
        if (!has(t, verbs)) return null
        val platform = if (has(t, listOf("telegram", "टेलीग्राम"))) "telegram"
        else if (has(t, listOf("facebook", "फेसबुक"))) "facebook"
        else if (has(t, listOf("twitter", "ट्विटर", "tweet", "ट्वीट", "एक्स"))) "x"
        else return null
        val trig = setOf(
            "telegram", "टेलीग्राम", "facebook", "फेसबुक", "twitter", "ट्विटर", "x", "एक्स", "tweet", "ट्वीट",
            "post", "पोस्ट", "likho", "लिखो", "bhejo", "भेजो", "share", "शेयर", "message", "मैसेज", "par", "पर",
            "पे", "pe", "karo", "करो", "kar", "कर", "do", "दो", "ki", "कि", "ke", "के", "liye", "लिए", "mein", "में",
            "mere", "मेरे", "account", "अकाउंट", "page", "पेज", "channel", "चैनल", "ek", "एक", "ko", "को", "se", "से",
            "jaan", "जान", "baby", "बेबी"
        )
        val toks = raw.split(" ").filter { it.isNotBlank() }.toMutableList()
        while (toks.isNotEmpty() && trig.contains(toks.first().lowercase(Locale.getDefault()).trim(',', '.', ':'))) toks.removeAt(0)
        while (toks.isNotEmpty() && trig.contains(toks.last().lowercase(Locale.getDefault()).trim(',', '.', ':'))) toks.removeAt(toks.size - 1)
        val content = toks.joinToString(" ").trim()
        return if (content.length < 2) null else Pair(platform, content)
    }

    // Internet wale kaam (network chahiye, isliye alag)
    fun asyncHandle(c: Context, raw: String, cb: (String, String) -> Unit): Boolean {
        val t = raw.lowercase(Locale.getDefault())
        if (has(t, WA)) return false
        if (has(t, listOf("इंस्टाग्राम", "instagram", "इंस्टा")) &&
            has(t, listOf("फॉलोअर", "फालोअर", "follower", "कितने", "kitne", "स्टैट", "stat")) &&
            !has(t, listOf("पोस्ट", "post", "अपलोड", "upload"))
        ) {
            Thread {
                val r = try {
                    JvSocial.igStats(c)
                } catch (e: Exception) {
                    "बेबी, इंस्टाग्राम से जुड़ने में गड़बड़ है।"
                }
                Handler(Looper.getMainLooper()).post { cb(r, "") }
            }.start()
            return true
        }
        if (has(t, listOf("स्क्रिप्ट", "script")) && has(t, listOf("लिख", "likh", "बना", "bana"))) {
            Thread {
                val r = try {
                    JvWeb.llm(
                        c,
                        "Tum ek Hindi comedy YouTube writer ho. Devanagari Hindi mein likho. Format bilkul aisa: TITLE: ... DESCRIPTION: ... TAGS: ... THUMBNAIL: ... SCRIPT: ... " +
                            "SCRIPT voiceover ke liye 150 se 200 shabd ka ho: shuru mein hook, beech mein 3 chhote mazaakiya moments, aakhir mein punchline aur subscribe line. Koi ashleel ya nafrat wali baat nahi.",
                        "Topic: " + raw, 1400
                    )
                } catch (e: Exception) {
                    ""
                }
                if (r.isNotEmpty()) c.getSharedPreferences("jv", Context.MODE_PRIVATE).edit().putString("last_script", r).apply()
                val title = Regex("TITLE:\\s*(.*)").find(r)?.groupValues?.get(1)?.trim() ?: ""
                Handler(Looper.getMainLooper()).post {
                    cb(if (r.isEmpty()) "जान, स्क्रिप्ट नहीं बन पाई।" else "जान, स्क्रिप्ट तैयार है: " + title + "। Studio में पूरी देख लो।", "")
                }
            }.start()
            return true
        }
        if (has(t, listOf("मौसम", "mausam", "weather", "तापमान", "temperature"))) {
            JvWeb.weather(c, raw) { cb(it, "") }
            return true
        }
        val u = Regex("https?://\\S+").find(raw)
        if (u != null) {
            JvWeb.page(c, u.value) { cb(it, "") }
            return true
        }
        val trig = listOf(
            "इंटरनेट", "internet", "ऑनलाइन", "online", "सर्च", "search", "ढूंढ", "ढूँढ", "dhund", "dhoond",
            "खोजो", "पता करो", "pata karo", "ताज़ा", "taaza", "latest", "खबर", "news", "न्यूज़", "समाचार"
        )
        if (has(t, trig) && !has(t, listOf("youtube", "यूट्यूब"))) {
            val drop = setOf(
                "इंटरनेट", "internet", "ऑनलाइन", "online", "सर्च", "search", "ढूंढो", "ढूँढो", "ढूंढ", "dhundo", "dhoondo",
                "करो", "karo", "kar", "बताओ", "batao", "पर", "par", "pe", "पे", "में", "mein", "के", "ke", "बारे", "baare",
                "क्या", "kya", "है", "hai", "जान", "baby", "बेबी", "जरा", "ज़रा", "से", "se", "मुझे", "mujhe", "कर", "दो", "do"
            )
            val toks = raw.split(" ").filter { it.isNotBlank() && !drop.contains(it.lowercase(Locale.getDefault())) }
            var q = toks.joinToString(" ").trim()
            if (q.length < 2) q = raw
            JvWeb.answer(c, q) { a, s -> cb(a, s) }
            return true
        }
        return false
    }

    // ---------- main router ----------
    fun handle(c: Context, raw: String): String? {
        val t = raw.lowercase(Locale.getDefault())

        if (has(t, WA)) return "बेबी, मैं WhatsApp को हाथ नहीं लगाऊँगी, तुमने मना किया है।"

        val cc = callControl(c, t)
        if (cc != null) return cc

        if (has(t, listOf("याद रख", "yaad rakh"))) {
            var content = raw
            for (g in listOf("याद रखना", "याद रखो", "याद रख", "yaad rakhna", "yaad rakho", "yaad rakh")) {
                content = content.replace(g, " ", ignoreCase = true)
            }
            content = content.replace("कि ", " ").replace(" ki ", " ").trim()
            if (content.length > 2) {
                JvStore.addMem(c, content)
                return "ठीक है जान, मैं याद रखूँगी।"
            }
        }

        if (has(t, listOf("टाइम क्या", "समय क्या", "कितने बजे", "kitne baje", "what time", "आज की तारीख", "तारीख क्या", "आज कौन सा दिन"))) {
            val f = SimpleDateFormat("hh:mm a, EEEE, d MMMM yyyy", Locale("hi", "IN"))
            return "जान, अभी " + f.format(Date()) + " हुआ है।"
        }

        if (has(t, listOf("याद दिला", "yaad dila", "reminder", "रिमाइंडर", "अलार्म", "alarm"))) {
            val at = JvRemind.parseTime(raw)
            if (at == null) return "किस समय याद दिलाऊँ जान? जैसे: कल सुबह 8:30 बजे।"
            JvRemind.add(c, raw.trim(), at)
            val f = SimpleDateFormat("EEEE d MMMM, hh:mm a", Locale("hi", "IN"))
            return "ठीक है जान, " + f.format(Date(at)) + " पर याद दिला दूँगी।"
        }

        val verbOpen = has(t, OPEN)

        // websites (ads, studio, analytics ...)
        val sites = listOf(
            Triple(listOf("google ads", "गूगल ऐड", "गूगल एड", "गूगल ads"), "https://ads.google.com", "गूगल ऐड्स"),
            Triple(listOf("youtube studio", "यूट्यूब स्टूडियो", "यूट्यूब studio"), "https://studio.youtube.com", "यूट्यूब स्टूडियो"),
            Triple(listOf("analytics", "एनालिटिक्स"), "https://analytics.google.com", "गूगल एनालिटिक्स"),
            Triple(listOf("search console", "सर्च कंसोल"), "https://search.google.com/search-console", "सर्च कंसोल"),
            Triple(listOf("gmail", "जीमेल"), "https://mail.google.com", "जीमेल"),
            Triple(listOf("ads manager", "meta business", "business suite", "एड्स मैनेजर"), "https://business.facebook.com", "मेटा बिज़नेस")
        )
        for (s in sites) {
            if (verbOpen && has(t, s.first)) {
                openApp(c, s.second, null)
                return "ठीक है बेबी, " + s.third + " खोल रही हूँ।"
            }
        }

        // YouTube
        val yt = listOf("youtube", "यूट्यूब", "यू ट्यूब", "युट्यूब", "you tube")
        val searchW = listOf("search", "सर्च", "ढूंढ", "ढूँढ", "dhund", "dhoond", "खोज")
        if (has(t, yt) && (verbOpen || has(t, searchW + listOf("गाना", "gana", "song", "video", "वीडियो")))) {
            val q = strip(t, yt + searchW)
            return if (q.isEmpty()) {
                openApp(c, "https://www.youtube.com", "com.google.android.youtube")
                "ठीक है बेबी, यूट्यूब खोल रही हूँ।"
            } else {
                youtube(c, q)
                "यूट्यूब पर " + q + " ढूँढ रही हूँ।"
            }
        }

        // Google search
        val g = listOf("google", "गूगल")
        if (has(t, g) && has(t, searchW) && verbOpen) {
            val q = strip(t, g + searchW)
            if (q.isNotEmpty()) {
                google(c, q)
                return "गूगल पर " + q + " ढूँढ रही हूँ।"
            }
        }

        // social apps (WhatsApp nahi)
        val apps = listOf(
            Triple(listOf("instagram", "इंस्टाग्राम", "इंस्टा"), "https://instagram.com", "com.instagram.android"),
            Triple(listOf("facebook", "फेसबुक"), "https://facebook.com", "com.facebook.katana"),
            Triple(listOf("telegram", "टेलीग्राम"), "https://t.me", "org.telegram.messenger"),
            Triple(listOf("twitter", "ट्विटर"), "https://x.com", "com.twitter.android"),
            Triple(listOf("tiktok", "टिकटॉक"), "https://tiktok.com", "com.zhiliaoapp.musically"),
            Triple(listOf("snapchat", "स्नैपचैट"), "https://snapchat.com", "com.snapchat.android")
        )
        if (verbOpen) {
            for (a in apps) {
                if (has(t, a.first)) {
                    openApp(c, a.second, a.third)
                    return "ठीक है बेबी, खोल रही हूँ।"
                }
            }
        }

        // call karna
        if (has(t, CALLW) && has(t, listOf("को", "ko", "लगा", "lagao", "karo", "करो", "kar", "dial", "मिला", "milao"))) {
            val name = strip(t, CALLW + listOf("dial", "मिलाओ", "milao", "मिला"))
            if (name.isEmpty()) return "किसे कॉल करूँ बेबी?"
            val digits = name.filter { it.isDigit() }
            if (digits.length >= 6 && digits.length >= name.replace(" ", "").length - 2) {
                return if (placeCall(c, digits)) "ठीक है बेबी, नंबर मिला रही हूँ।"
                else "बेबी, कॉल की इजाज़त नहीं है, इसलिए डायलर खोल दिया है। हरा बटन दबा दो।"
            }
            val found = lookup(c, name)
            if (found != null) {
                return if (placeCall(c, found.second)) "ठीक है बेबी, " + found.first + " को कॉल लगा रही हूँ।"
                else "बेबी, कॉल की इजाज़त नहीं है, इसलिए " + found.first + " का नंबर डायलर में खोल दिया है। हरा बटन दबा दो।"
            }
            return if (!hasPerm(c, Manifest.permission.READ_CONTACTS))
                "बेबी, कॉन्टैक्ट्स की इजाज़त दो, Profile में कॉल सेक्शन में।"
            else "मुझे " + name + " नाम का कॉन्टैक्ट नहीं मिला। नंबर बोलकर भी कॉल कर सकती हूँ।"
        }
        return null
    }
}

// ---------------------------------------------------------------
// Social accounts: Telegram, Facebook Page, Instagram, X, YouTube (apni keys se)
// ---------------------------------------------------------------
object JvSocial {
    private fun pr(c: Context): SharedPreferences = c.getSharedPreferences("jv", Context.MODE_PRIVATE)
    private fun g(c: Context, k: String): String = (pr(c).getString(k, "") ?: "").trim()
    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
    private fun pe(s: String): String = enc(s).replace("+", "%20").replace("*", "%2A").replace("%7E", "~")
    private val FORM = mapOf("Content-Type" to "application/x-www-form-urlencoded")

    fun label(p: String): String {
        return when (p) {
            "telegram" -> "टेलीग्राम"
            "facebook" -> "फेसबुक"
            else -> "X"
        }
    }

    private fun http(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        for ((k, v) in headers) conn.setRequestProperty(k, v)
        if (body != null) {
            conn.doOutput = true
            conn.outputStream.use { it.write(body) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val txt = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return Pair(code, txt)
    }

    private fun form(m: Map<String, String>): ByteArray =
        m.entries.joinToString("&") { enc(it.key) + "=" + enc(it.value) }.toByteArray()

    fun telegram(c: Context, text: String): String {
        val t = g(c, "tg_token")
        val chat = g(c, "tg_chat")
        if (t.isEmpty() || chat.isEmpty()) return "पहले Social Manager में टेलीग्राम का bot token और chat id डालो।"
        val r = http("POST", "https://api.telegram.org/bot" + t + "/sendMessage", FORM, form(mapOf("chat_id" to chat, "text" to text)))
        return if (r.first in 200..299) "टेलीग्राम पर भेज दिया।" else "टेलीग्राम ने मना किया (" + r.first + "): " + r.second.take(100)
    }

    fun facebook(c: Context, text: String): String {
        val page = g(c, "fb_page")
        val tok = g(c, "fb_token")
        if (page.isEmpty() || tok.isEmpty()) return "पहले Social Manager में फेसबुक पेज की ID और token डालो।"
        val r = http("POST", "https://graph.facebook.com/" + page + "/feed", FORM, form(mapOf("message" to text, "access_token" to tok)))
        return if (r.first in 200..299) "फेसबुक पेज पर पोस्ट कर दिया।" else "फेसबुक ने मना किया (" + r.first + "): " + r.second.take(120)
    }

    fun instagram(c: Context, imageUrl: String, caption: String): String {
        val user = g(c, "ig_user")
        val tok = g(c, "ig_token")
        if (user.isEmpty() || tok.isEmpty()) return "पहले Social Manager में इंस्टाग्राम की user ID और token डालो।"
        if (!imageUrl.startsWith("http")) return "इंस्टाग्राम के लिए फोटो का https लिंक चाहिए।"
        val r1 = http("POST", "https://graph.facebook.com/" + user + "/media", FORM,
            form(mapOf("image_url" to imageUrl, "caption" to caption, "access_token" to tok)))
        if (r1.first !in 200..299) return "इंस्टाग्राम ने मना किया (" + r1.first + "): " + r1.second.take(120)
        val id = JSONObject(r1.second).optString("id")
        val r2 = http("POST", "https://graph.facebook.com/" + user + "/media_publish", FORM,
            form(mapOf("creation_id" to id, "access_token" to tok)))
        return if (r2.first in 200..299) "इंस्टाग्राम पर पोस्ट कर दिया।" else "इंस्टाग्राम publish नहीं हुआ (" + r2.first + "): " + r2.second.take(120)
    }

    fun tweet(c: Context, text: String): String {
        val ck = g(c, "x_ck")
        val cs = g(c, "x_cs")
        val at = g(c, "x_at")
        val ats = g(c, "x_ats")
        if (ck.isEmpty() || cs.isEmpty() || at.isEmpty() || ats.isEmpty()) return "पहले Social Manager में X की चारों keys डालो।"
        val url = "https://api.twitter.com/2/tweets"
        val params = sortedMapOf(
            "oauth_consumer_key" to ck,
            "oauth_nonce" to java.util.UUID.randomUUID().toString().replace("-", ""),
            "oauth_signature_method" to "HMAC-SHA1",
            "oauth_timestamp" to (System.currentTimeMillis() / 1000L).toString(),
            "oauth_token" to at,
            "oauth_version" to "1.0"
        )
        val ps = params.entries.joinToString("&") { pe(it.key) + "=" + pe(it.value) }
        val base = "POST&" + pe(url) + "&" + pe(ps)
        val sk = pe(cs) + "&" + pe(ats)
        val mac = javax.crypto.Mac.getInstance("HmacSHA1")
        mac.init(javax.crypto.spec.SecretKeySpec(sk.toByteArray(), "HmacSHA1"))
        val sig = android.util.Base64.encodeToString(mac.doFinal(base.toByteArray()), android.util.Base64.NO_WRAP)
        val all = HashMap<String, String>(params)
        all["oauth_signature"] = sig
        val auth = "OAuth " + all.entries.joinToString(", ") { pe(it.key) + "=\"" + pe(it.value) + "\"" }
        val r = http("POST", url, mapOf("Authorization" to auth, "Content-Type" to "application/json"),
            JSONObject().put("text", text).toString().toByteArray())
        return if (r.first in 200..299) "X पर ट्वीट कर दिया।" else "X ने मना किया (" + r.first + "): " + r.second.take(120)
    }

    fun ytUpload(c: Context, f: File, title: String, desc: String, tags: List<String>): String {
        val tok = ytToken(c) ?: return "पहले YouTube जोड़ो (Social Manager में)।"
        val meta = JSONObject()
            .put("snippet", JSONObject().put("title", title.take(95)).put("description", desc.take(4500))
                .put("tags", JSONArray(tags)).put("categoryId", "23"))
            .put("status", JSONObject().put("privacyStatus", "private").put("selfDeclaredMadeForKids", false))
        val init = URL("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status").openConnection() as HttpURLConnection
        init.requestMethod = "POST"
        init.setRequestProperty("Authorization", "Bearer " + tok)
        init.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        init.setRequestProperty("X-Upload-Content-Length", f.length().toString())
        init.setRequestProperty("X-Upload-Content-Type", "video/mp4")
        init.doOutput = true
        init.connectTimeout = 20000
        init.outputStream.use { it.write(meta.toString().toByteArray()) }
        val code = init.responseCode
        if (code !in 200..299) {
            val er = init.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            return "YouTube ने मना किया (" + code + "): " + er.take(150)
        }
        val loc = init.getHeaderField("Location") ?: return "YouTube से अपलोड लिंक नहीं मिला।"
        val up = URL(loc).openConnection() as HttpURLConnection
        up.requestMethod = "PUT"
        up.setRequestProperty("Content-Type", "video/mp4")
        up.setFixedLengthStreamingMode(f.length())
        up.doOutput = true
        up.connectTimeout = 20000
        up.readTimeout = 300000
        f.inputStream().use { ins -> up.outputStream.use { os -> ins.copyTo(os, 65536) } }
        val uc = up.responseCode
        val body = (if (uc in 200..299) up.inputStream else up.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (uc in 200..299) {
            return "वीडियो अपलोड हो गया (private). लिंक: https://youtu.be/" + JSONObject(body).optString("id")
        }
        return "अपलोड नहीं हुआ (" + uc + "): " + body.take(150)
    }

    fun igStats(c: Context): String {
        val user = g(c, "ig_user")
        val tok = g(c, "ig_token")
        if (user.isEmpty() || tok.isEmpty()) return "पहले Social Manager में इंस्टाग्राम की user ID और token डालो।"
        val r = http("GET", "https://graph.facebook.com/" + user + "?fields=username,followers_count,media_count&access_token=" + enc(tok), HashMap(), null)
        if (r.first !in 200..299) return "इंस्टाग्राम ने मना किया (" + r.first + ")। token चेक करो।"
        val j = JSONObject(r.second)
        return "बेबी, इंस्टाग्राम " + j.optString("username") + " पर " + j.optInt("followers_count") + " फॉलोअर्स और " + j.optInt("media_count") + " पोस्ट हैं।"
    }

    fun post(c: Context, platform: String, text: String, cb: (String) -> Unit) {
        Thread {
            val r = try {
                when (platform) {
                    "telegram" -> telegram(c, text)
                    "facebook" -> facebook(c, text)
                    "x" -> tweet(c, text)
                    else -> "इस प्लेटफ़ॉर्म का सपोर्ट नहीं है।"
                }
            } catch (e: Exception) {
                "गड़बड़ हो गई: " + e.message
            }
            Handler(Looper.getMainLooper()).post { cb(r) }
        }.start()
    }

    // ---------- YouTube (OAuth device flow, apna Google client id chahiye) ----------
    fun ytAuth(c: Context, say: (String) -> Unit) {
        val cid = g(c, "g_cid")
        val sec = g(c, "g_secret")
        if (cid.isEmpty() || sec.isEmpty()) {
            say("पहले Google client id और secret डालो।")
            return
        }
        val ui = Handler(Looper.getMainLooper())
        Thread {
            try {
                val r = http("POST", "https://oauth2.googleapis.com/device/code", FORM,
                    form(mapOf("client_id" to cid, "scope" to "https://www.googleapis.com/auth/youtube")))
                if (r.first !in 200..299) {
                    ui.post { say("Google ने मना किया (" + r.first + "): " + r.second.take(120)) }
                    return@Thread
                }
                val j = JSONObject(r.second)
                val dev = j.optString("device_code")
                var interval = j.optInt("interval", 5)
                val end = System.currentTimeMillis() + j.optInt("expires_in", 600) * 1000L
                ui.post { say("फ़ोन के ब्राउज़र में google.com/device खोलो और यह कोड डालो: " + j.optString("user_code")) }
                while (System.currentTimeMillis() < end) {
                    Thread.sleep(interval * 1000L)
                    val t = http("POST", "https://oauth2.googleapis.com/token", FORM, form(mapOf(
                        "client_id" to cid, "client_secret" to sec, "device_code" to dev,
                        "grant_type" to "urn:ietf:params:oauth:grant-type:device_code")))
                    val tj = JSONObject(t.second)
                    if (tj.has("access_token")) {
                        pr(c).edit()
                            .putString("g_access", tj.optString("access_token"))
                            .putString("g_refresh", tj.optString("refresh_token"))
                            .putLong("g_exp", System.currentTimeMillis() + tj.optInt("expires_in", 3600) * 1000L)
                            .apply()
                        ui.post { say("YouTube जुड़ गया ✓") }
                        return@Thread
                    }
                    val err = tj.optString("error")
                    if (err == "authorization_pending") continue
                    if (err == "slow_down") {
                        interval += 5
                        continue
                    }
                    ui.post { say("YouTube नहीं जुड़ा: " + err) }
                    return@Thread
                }
                ui.post { say("समय खत्म हो गया, फिर से कोशिश करो।") }
            } catch (e: Exception) {
                ui.post { say("गड़बड़: " + e.message) }
            }
        }.start()
    }

    private fun ytToken(c: Context): String? {
        val p = pr(c)
        val access = g(c, "g_access")
        if (access.isNotEmpty() && System.currentTimeMillis() < p.getLong("g_exp", 0L) - 60000L) return access
        val rt = g(c, "g_refresh")
        if (rt.isEmpty()) return null
        val r = http("POST", "https://oauth2.googleapis.com/token", FORM, form(mapOf(
            "client_id" to g(c, "g_cid"), "client_secret" to g(c, "g_secret"),
            "refresh_token" to rt, "grant_type" to "refresh_token")))
        if (r.first !in 200..299) return null
        val j = JSONObject(r.second)
        val na = j.optString("access_token")
        p.edit().putString("g_access", na).putLong("g_exp", System.currentTimeMillis() + j.optInt("expires_in", 3600) * 1000L).apply()
        return na
    }

    fun ytSummary(c: Context, short: Boolean): String {
        val tok = ytToken(c) ?: return "पहले YouTube जोड़ो (Social Manager में)।"
        val h = mapOf("Authorization" to "Bearer " + tok)
        val r1 = http("GET", "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&mine=true", h, null)
        if (r1.first !in 200..299) return "YouTube ने मना किया (" + r1.first + ")।"
        val items = JSONObject(r1.second).optJSONArray("items")
        if (items == null || items.length() == 0) return "इस अकाउंट पर कोई चैनल नहीं मिला।"
        val ch = items.getJSONObject(0)
        val st = ch.getJSONObject("statistics")
        var out = ch.getJSONObject("snippet").optString("title") + ": " + st.optString("subscriberCount", "?") +
            " सब्सक्राइबर, " + st.optString("viewCount", "?") + " व्यूज़, " + st.optString("videoCount", "?") + " वीडियो।"
        if (short) return out
        val up = ch.getJSONObject("contentDetails").getJSONObject("relatedPlaylists").optString("uploads")
        if (up.isNotEmpty()) {
            val r2 = http("GET", "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet&maxResults=5&playlistId=" + up, h, null)
            if (r2.first in 200..299) {
                val vi = JSONObject(r2.second).optJSONArray("items")
                if (vi != null && vi.length() > 0) {
                    val ids = ArrayList<String>()
                    val titles = ArrayList<String>()
                    for (i in 0 until vi.length()) {
                        val sn = vi.getJSONObject(i).getJSONObject("snippet")
                        titles.add(sn.optString("title"))
                        ids.add(sn.getJSONObject("resourceId").optString("videoId"))
                    }
                    val r3 = http("GET", "https://www.googleapis.com/youtube/v3/videos?part=statistics&id=" + ids.joinToString(","), h, null)
                    val views = HashMap<String, String>()
                    if (r3.first in 200..299) {
                        val vv = JSONObject(r3.second).optJSONArray("items")
                        if (vv != null) {
                            for (i in 0 until vv.length()) {
                                val o = vv.getJSONObject(i)
                                views[o.optString("id")] = o.getJSONObject("statistics").optString("viewCount", "?")
                            }
                        }
                    }
                    out += "\nताज़ा वीडियो:"
                    for (i in titles.indices) out += "\n" + (i + 1) + ") " + titles[i] + " (" + (views[ids[i]] ?: "?") + " व्यूज़)"
                }
            }
        }
        return out
    }
}

// ---------------------------------------------------------------
// Internet: search, webpage padhna, mausam (bina kisi key ke)
// ---------------------------------------------------------------
object JvWeb {
    private const val UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

    private fun get(url: String, max: Int): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 10000
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Accept-Language", "hi-IN,hi;q=0.9,en;q=0.8")
        conn.instanceFollowRedirects = true
        val code = conn.responseCode
        if (code !in 200..299) return ""
        val sb = StringBuilder()
        conn.inputStream.bufferedReader().use { r ->
            val buf = CharArray(8192)
            while (sb.length < max) {
                val n = r.read(buf)
                if (n < 0) break
                sb.append(buf, 0, n)
            }
        }
        return sb.toString()
    }

    private fun clean(s: String): String {
        return s.replace(Regex("<[^>]+>"), " ")
            .replace("<![CDATA[", "").replace("]]>", "")
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#x27;", "'").replace("&#39;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ").trim()
    }

    fun search(q: String): List<String> {
        val out = ArrayList<String>()
        try {
            val html = get("https://html.duckduckgo.com/html/?q=" + enc(q), 400000)
            val titles = Regex("class=\"result__a\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
                .findAll(html).map { clean(it.groupValues[1]) }.toList()
            val snips = Regex("class=\"result__snippet\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
                .findAll(html).map { clean(it.groupValues[1]) }.toList()
            for (i in 0 until Math.min(5, titles.size)) {
                out.add(titles[i] + (if (i < snips.size) " - " + snips[i] else ""))
            }
        } catch (e: Exception) {
        }
        for (lang in listOf("hi", "en")) {
            try {
                val j = JSONObject(get("https://" + lang + ".wikipedia.org/w/api.php?action=query&list=search&format=json&srlimit=2&srsearch=" + enc(q), 100000))
                val a = j.getJSONObject("query").getJSONArray("search")
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    out.add("Wikipedia: " + o.optString("title") + " - " + clean(o.optString("snippet")))
                }
            } catch (e: Exception) {
            }
        }
        try {
            val xml = get("https://news.google.com/rss/search?q=" + enc(q) + "&hl=hi&gl=IN&ceid=IN:hi", 200000)
            var n = 0
            for (m in Regex("<item>.*?<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).findAll(xml)) {
                out.add("खबर: " + clean(m.groupValues[1]))
                n++
                if (n >= 5) break
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun llm(c: Context, system: String, user: String, maxTok: Int = 300): String {
        val p = c.getSharedPreferences("jv", Context.MODE_PRIVATE)
        val key = p.getString("key", "") ?: ""
        if (key.length < 20) return "बेबी, पहले API key डालो।"
        val mdl = JvCfg.model
        val msgs = JSONArray()
        msgs.put(JSONObject().put("role", "system").put("content", system))
        msgs.put(JSONObject().put("role", "user").put("content", user))
        val body = JSONObject().put("model", mdl).put("messages", msgs).put("max_tokens", maxTok).put("temperature", 0.5)
        if (mdl.contains("gpt-oss")) body.put("reasoning_effort", "low")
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
        if (code !in 200..299) return "जान, AI से जवाब नहीं मिला (" + code + ")।"
        val r = JSONObject(txt).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "")
        return r.replace("*", "").replace("#", "").replace("`", "").trim()
    }

    fun answer(c: Context, q: String, cb: (String, String) -> Unit) {
        Thread {
            var ans = ""
            var src = ""
            try {
                val res = search(q)
                if (res.isEmpty()) {
                    ans = "जान, नेट पर कुछ नहीं मिला। थोड़ी देर बाद फिर कोशिश करो।"
                } else {
                    src = res.joinToString("\n")
                    ans = llm(c, JvCfg.voicePrompt(c) + " नीचे इंटरनेट से मिले नतीजे हैं। सिर्फ़ इन्हीं के आधार पर 2 से 3 छोटे वाक्यों में जवाब दो। अगर नतीजों से जवाब पक्का न निकले तो साफ़ कह दो।",
                        "सवाल: " + q + "\n\nनतीजे:\n" + src.take(5000))
                }
            } catch (e: Exception) {
                ans = "जान, नेट में कुछ गड़बड़ है।"
            }
            val a = ans
            val s2 = src
            Handler(Looper.getMainLooper()).post { cb(a, s2) }
        }.start()
    }

    fun page(c: Context, url: String, cb: (String) -> Unit) {
        Thread {
            val r = try {
                val html = get(url, 300000)
                val text = clean(html.replace(Regex("(?s)<script.*?</script>"), " ").replace(Regex("(?s)<style.*?</style>"), " "))
                if (text.length < 40) "जान, यह पेज मुझसे खुला नहीं।"
                else llm(c, JvCfg.voicePrompt(c) + " नीचे एक वेबपेज का लिखा हुआ है। उसका 3 से 4 छोटे वाक्यों में सार बताओ।", text.take(6000))
            } catch (e: Exception) {
                "जान, यह वेबसाइट नहीं खुल पाई।"
            }
            Handler(Looper.getMainLooper()).post { cb(r) }
        }.start()
    }

    private fun wdesc(c: Int): String {
        return when {
            c == 0 -> "आसमान साफ़ है"
            c in 1..3 -> "बादल छाए हैं"
            c == 45 || c == 48 -> "कोहरा है"
            c in 51..57 -> "बूँदाबाँदी हो रही है"
            c in 61..67 -> "बारिश हो रही है"
            c in 71..77 -> "बर्फ़ गिर रही है"
            c in 80..82 -> "बौछारें पड़ रही हैं"
            c >= 95 -> "आँधी-तूफ़ान है"
            else -> "मौसम मिला-जुला है"
        }
    }

    fun weather(c: Context, raw: String, cb: (String) -> Unit) {
        Thread {
            var result = ""
            try {
                val stop = setOf(
                    "मौसम", "mausam", "weather", "तापमान", "temperature", "का", "की", "में", "mein", "ka", "ki",
                    "आज", "aaj", "अभी", "abhi", "kya", "क्या", "है", "hai", "कैसा", "kaisa", "kaisi", "बताओ", "batao",
                    "बता", "do", "दो", "जान", "baby", "बेबी", "in", "the", "today", "कितना", "kitna", "रहेगा", "rahega"
                )
                val toks = raw.split(" ").map { it.trim(',', '.', '?', '!') }
                    .filter { it.isNotBlank() && !stop.contains(it.lowercase(Locale.getDefault())) }
                var city = toks.take(2).joinToString(" ")
                if (city.isEmpty()) city = (c.getSharedPreferences("jv", Context.MODE_PRIVATE).getString("city", "") ?: "").trim()
                if (city.isEmpty()) {
                    result = "जान, शहर का नाम बताओ, या Profile में अपना शहर डाल दो।"
                } else {
                    val g = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&name=" + enc(city), 50000))
                    val rs = g.optJSONArray("results")
                    if (rs == null || rs.length() == 0) {
                        result = "जान, मुझे " + city + " शहर नहीं मिला।"
                    } else {
                        val o = rs.getJSONObject(0)
                        val f = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=" + o.getDouble("latitude") +
                            "&longitude=" + o.getDouble("longitude") +
                            "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1", 50000))
                        val cur = f.getJSONObject("current")
                        val d = f.getJSONObject("daily")
                        result = "जान, " + o.optString("name") + " में अभी " + cur.optDouble("temperature_2m") + " डिग्री है, " +
                            wdesc(cur.optInt("weather_code")) + "। आज अधिकतम " + d.getJSONArray("temperature_2m_max").optDouble(0) +
                            " और न्यूनतम " + d.getJSONArray("temperature_2m_min").optDouble(0) + " डिग्री रहेगा, बारिश की संभावना " +
                            d.getJSONArray("precipitation_probability_max").optInt(0) + " प्रतिशत है।"
                    }
                }
            } catch (e: Exception) {
                result = "जान, मौसम नहीं मिल पाया।"
            }
            val r = result
            Handler(Looper.getMainLooper()).post { cb(r) }
        }.start()
    }
}

// ---------------------------------------------------------------
// Voice service: hamesha sunna (bina button, bina beep), sochna, bolna
// ---------------------------------------------------------------
class VoiceService : Service() {
    companion object {
        var log: ((String) -> Unit)? = null
        var running = false
    }

    @Volatile private var alive = true
    @Volatile private var speaking = false
    @Volatile private var busy = false
    @Volatile private var ignoreUntil = 0L
    private var speakToken = 0
    private val main = Handler(Looper.getMainLooper())
    private val prefs: SharedPreferences by lazy { getSharedPreferences("jv", Context.MODE_PRIVATE) }
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var player: MediaPlayer? = null
    private var wake: PowerManager.WakeLock? = null
    private var capThread: Thread? = null
    private var paused = false
    private var pending: Pair<String, String>? = null
    @Volatile private var emo = "normal"
    @Volatile private var lastSpoken = ""
    @Volatile private var lastActive = 0L
    @Volatile private var playing = false
    @Volatile private var turn = 0
    private var v3Bad = false
    private var gemBadUntil = 0L
    private val history = JSONArray()
    private var ringAnnounced = false
    private var ringNum: String? = null

    private fun wakeRx(): Regex {
        val nm = (prefs.getString("ai_name", "MYRA") ?: "MYRA").lowercase(Locale.getDefault()).trim()
        return Regex("jarvis|जार्विस|जारविस|जार्विश|myra|maira|मायरा|मैरा|माइरा|मीरा" + (if (nm.length >= 2) "|" + Regex.escape(nm) else ""))
    }

    private fun echoLike(t: String): Boolean {
        if (lastSpoken.isEmpty() || System.currentTimeMillis() - lastActive > 15000L) return false
        val words = t.split(" ").filter { it.length > 1 }
        if (words.isEmpty()) return false
        var hit = 0
        for (w in words) if (lastSpoken.contains(w)) hit++
        return hit * 100 / words.size >= 60
    }

    private val STOP = Regex("chup|चुप|ruk jao|रुक जाओ|bas karo|बस करो|band karo|बंद करो")

    private fun say(s: String) {
        log?.invoke(s)
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        running = true
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        if (!startAsForeground()) {
            running = false
            stopSelf()
            return
        }
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jarvis:voice")
            wake?.acquire()
        } catch (e: Exception) {
        }
        try {
            registerReceiver(phoneRx, IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED))
        } catch (e: Exception) {
        }
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {
                        playing = true
                    }
                    override fun onDone(id: String?) {
                        main.post { finishSpeak() }
                    }

                    override fun onError(id: String?) {
                        main.post { finishSpeak() }
                    }
                })
                say("Awaaz taiyar")
            } else {
                say("Awaaz (TTS) shuru nahi hui")
            }
        }
        val t = Thread { captureLoop() }
        capThread = t
        t.start()
        main.postDelayed({ speak("हाँ जान, मैं सुन रही हूँ। बस बोल दो, कुछ दबाने की ज़रूरत नहीं।") }, 1500)
    }

    private fun startAsForeground(): Boolean {
        return try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel("jv_voice", "JARVIS", NotificationManager.IMPORTANCE_LOW))
            }
            val pi = PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "jv_voice") else Notification.Builder(this)
            b.setContentTitle("JARVIS")
            b.setContentText("सुन रही हूँ...")
            b.setSmallIcon(android.R.drawable.ic_btn_speak_now)
            b.setContentIntent(pi)
            b.setOngoing(true)
            if (Build.VERSION.SDK_INT >= 30) {
                startForeground(1, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(1, b.build())
            }
            true
        } catch (e: Exception) {
            say("Service shuru nahi hui: " + e.message)
            false
        }
    }

    private fun resume() {
        busy = false
    }

    private fun finishSpeak() {
        speaking = false
        playing = false
        resume()
        ignoreUntil = System.currentTimeMillis() + 1300L
        lastActive = System.currentTimeMillis()
    }

    // ---------- sunna: mic hamesha khula, awaaz aate hi record, chup hote hi bhej do ----------
    private fun writeShorts(o: ByteArrayOutputStream, a: ShortArray, n: Int) {
        for (i in 0 until n) {
            val v = a[i].toInt()
            o.write(v and 0xff)
            o.write((v shr 8) and 0xff)
        }
    }

    private fun captureLoop() {
        if (!JvActions.hasPerm(this, Manifest.permission.RECORD_AUDIO)) {
            say("Mic ki ijazat nahi hai")
            return
        }
        val rate = 16000
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, 4096) * 2
            )
        } catch (e: Exception) {
            say("Mic masla: " + e.message)
            return
        }
        try {
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                say("Mic shuru nahi hua")
                rec.release()
                return
            }
            rec.startRecording()
        } catch (e: Exception) {
            say("Mic masla: " + e.message)
            return
        }
        say("Mic hamesha on hai, bas bolo")
        val frame = ShortArray(320)
        val pre = ArrayList<ShortArray>()
        val out = ByteArrayOutputStream()
        var noise = 250.0
        var inSpeech = false
        var silent = 0
        var voiced = 0
        while (alive) {
            val n = rec.read(frame, 0, frame.size)
            if (n <= 0) {
                Thread.sleep(50)
                continue
            }
            var sum = 0.0
            for (i in 0 until n) {
                val v = frame[i].toDouble()
                sum += v * v
            }
            val rms = Math.sqrt(sum / n)
            if (playing || System.currentTimeMillis() < ignoreUntil) {
                inSpeech = false
                out.reset()
                pre.clear()
                silent = 0
                voiced = 0
                continue
            }
            val thr = Math.max(noise * 3.0, 900.0)
            if (!inSpeech) {
                if (rms > thr) {
                    inSpeech = true
                    out.reset()
                    for (p in pre) writeShorts(out, p, p.size)
                    writeShorts(out, frame, n)
                    voiced = 1
                    silent = 0
                } else {
                    noise = noise * 0.97 + rms * 0.03
                    pre.add(frame.copyOf(n))
                    if (pre.size > 10) pre.removeAt(0)
                }
            } else {
                writeShorts(out, frame, n)
                if (rms > thr * 0.5) {
                    voiced++
                    silent = 0
                } else {
                    silent++
                }
                if (silent >= 28 || out.size() > 16000 * 2 * 15) {
                    inSpeech = false
                    val bytes = out.toByteArray()
                    out.reset()
                    pre.clear()
                    if (voiced >= 20) {
                        val my = ++turn
                        Thread { transcribeAndHandle(bytes, my) }.start()
                    }
                    voiced = 0
                    silent = 0
                }
            }
        }
        try {
            rec.stop()
        } catch (e: Exception) {
        }
        rec.release()
    }

    private fun wav(pcm: ByteArray): ByteArray {
        val b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray())
        b.putInt(36 + pcm.size)
        b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray())
        b.putInt(16)
        b.putShort(1.toShort())
        b.putShort(1.toShort())
        b.putInt(16000)
        b.putInt(32000)
        b.putShort(2.toShort())
        b.putShort(16.toShort())
        b.put("data".toByteArray())
        b.putInt(pcm.size)
        return b.array() + pcm
    }

    private fun sttRequest(key: String, model: String, wavBytes: ByteArray): String? {
        val bd = "----jv" + System.currentTimeMillis()
        val conn = URL("https://api.groq.com/openai/v1/audio/transcriptions").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Authorization", "Bearer " + key)
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + bd)
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val os = conn.outputStream
        fun field(name: String, value: String) {
            os.write(("--" + bd + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n").toByteArray())
        }
        field("model", model)
        field("language", "hi")
        field("response_format", "verbose_json")
        field("temperature", "0")
        field("prompt", "जार्विस, बेबी, जान, कॉल, यूट्यूब, इंस्टाग्राम, रिमाइंडर")
        os.write(("--" + bd + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.wav\"\r\nContent-Type: audio/wav\r\n\r\n").toByteArray())
        os.write(wavBytes)
        os.write(("\r\n--" + bd + "--\r\n").toByteArray())
        os.flush()
        os.close()
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val txt = stream.bufferedReader().use { it.readText() }
        if (code in 200..299) {
            val j = JSONObject(txt)
            val segs = j.optJSONArray("segments")
            if (segs == null || segs.length() == 0) return j.optString("text", "")
            // shor ya samajh na aane wale tukde chhod do
            val sb = StringBuilder()
            for (i in 0 until segs.length()) {
                val sg = segs.getJSONObject(i)
                if (sg.optDouble("no_speech_prob", 0.0) < 0.6 && sg.optDouble("avg_logprob", 0.0) > -1.3) {
                    sb.append(sg.optString("text")).append(' ')
                }
            }
            return sb.toString().trim()
        }
        say("STT error " + code + " (" + model + "): " + txt.take(120))
        return null
    }

    private fun isNoise(t: String): Boolean {
        val l = t.lowercase(Locale.getDefault()).trim().trim('.', '!', ' ', ',')
        if (l.length < 2) return true
        return l == "thank you" || l == "thanks for watching" || l == "you" || l == "bye" || l == "ok" || l == "okay" || l == "hmm"
    }

    private fun transcribeAndHandle(pcm: ByteArray, my: Int) {
        val key = prefs.getString("key", "") ?: ""
        if (key.length < 20) {
            main.post { speak("बेबी, पहले ऐप में API key डालो।") }
            return
        }
        val w = wav(pcm)
        var text = ""
        for (m in listOf(JvCfg.STT, "whisper-large-v3-turbo")) {
            try {
                val r = sttRequest(key, m, w)
                if (r != null) {
                    text = r
                    break
                }
            } catch (e: Exception) {
                say("STT masla: " + e.message)
            }
        }
        text = text.trim()
        if (text.isEmpty() || isNoise(text)) {
            main.post { resume() }
            return
        }
        main.post { if (my == turn) handle(text) else resume() }
    }

    // ---------- samajhna ----------
    private fun handle(t: String) {
        val myTurn = turn
        val low = t.lowercase(Locale.getDefault())
        if (echoLike(t)) {
            resume()
            return
        }
        val cc = JvActions.callControl(this, low)
        val addressed = wakeRx().containsMatchIn(low)
        val chatting = System.currentTimeMillis() - lastActive < 25000L
        val wakeOnly = prefs.getBoolean("wake_only", false)
        if (cc == null && pending == null && wakeOnly && !chatting && !addressed) {
            resume()
            return
        }
        say("Tum: " + t)
        JvStore.hist(this, "me", t)
        if (cc != null) {
            speak(cc)
            return
        }
        val pp = pending
        if (pp != null) {
            pending = null
            if (JvActions.isYes(low)) {
                speak("ठीक है जान, भेज रही हूँ।")
                JvSocial.post(this, pp.first, pp.second) { speak(it) }
            } else {
                speak("ठीक है जान, रहने देते हैं।")
            }
            return
        }
        if (paused) {
            if (addressed) {
                paused = false
                speak("हाँ, बोलो।")
            } else {
                resume()
            }
            return
        }
        if (STOP.containsMatchIn(low)) {
            paused = true
            speak("ठीक है।")
            return
        }
        val post = JvActions.parsePost(t)
        if (post != null) {
            pending = post
            speak("जान, " + JvSocial.label(post.first) + " पर यह डालूँ? " + post.second + "। हाँ बोलो तो भेज दूँ।")
            return
        }
        if (JvActions.isChannelQuery(low)) {
            JvActions.channelStats(this) { speak(it) }
            return
        }
        val act = JvActions.handle(this, t)
        if (act != null) {
            JvStore.hist(this, "ai", act)
            speak(act)
            return
        }
        val started = JvActions.asyncHandle(this, t) { a, _ ->
            if (myTurn == turn) {
                val pe = JvEmo.parse(a)
                JvStore.hist(this, "ai", pe.second)
                say("JARVIS: " + pe.second)
                emo = pe.first
                speak(pe.second)
            } else {
                resume()
            }
        }
        if (started) {
            say("इंटरनेट पर देख रही हूँ...")
            return
        }
        askLLM(t)
    }

    private fun askLLM(t: String) {
        val key = prefs.getString("key", "") ?: ""
        history.put(JSONObject().put("role", "user").put("content", t))
        while (history.length() > 12) history.remove(0)
        val snap = JSONArray(history.toString())
        val mdl = if (prefs.getBoolean("voice_fast", true)) "openai/gpt-oss-20b" else JvCfg.model
        val myTurn = turn
        Thread {
            try {
                val msgs = JSONArray()
                msgs.put(JSONObject().put("role", "system").put("content", JvCfg.voicePrompt(this)))
                for (i in 0 until snap.length()) msgs.put(snap.get(i))
                val body = JSONObject()
                    .put("model", mdl)
                    .put("messages", msgs)
                    .put("max_tokens", 120)
                    .put("temperature", 0.8)
                if (mdl.contains("gpt-oss")) body.put("reasoning_effort", "low")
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
                    var reply = JSONObject(txt).getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").optString("content", "").trim()
                    reply = reply.replace("*", "").replace("#", "").replace("_", " ").replace("`", "").trim()
                    if (reply.isEmpty()) reply = "हम्म, मुझे समझ नहीं आया जान, फिर से बोलो ना।"
                    val r = reply
                    main.post {
                        if (myTurn != turn) {
                            resume()
                            return@post
                        }
                        val pe = JvEmo.parse(r)
                        history.put(JSONObject().put("role", "assistant").put("content", pe.second))
                        JvStore.hist(this, "ai", pe.second)
                        say("JARVIS: " + JvEmo.emoji(pe.first) + " " + pe.second)
                        emo = pe.first
                        speak(pe.second)
                    }
                } else {
                    main.post {
                        say("Groq error " + code + ": " + txt.take(150))
                        speak("जान, नेट या key में कुछ गड़बड़ है।")
                    }
                }
            } catch (e: Exception) {
                main.post {
                    say("Error: " + e.message)
                    speak("जान, नेट में कुछ गड़बड़ है।")
                }
            }
        }.start()
    }

    // ---------- bolna ----------
    private fun speak(text: String) {
        main.post {
            speaking = true
            busy = true
            speakToken++
            lastSpoken = text
            val my = speakToken
            val e = emo
            emo = "normal"
            route(text, e, true)
            main.postDelayed({
                if (speaking && my == speakToken) finishSpeak()
            }, 40000)
        }
    }

    private fun androidSpeak(text: String, e: String = "normal") {
        val t = tts
        if (t == null || !ttsReady) {
            say(text)
            finishSpeak()
            return
        }
        JvVoice.apply(t, prefs, e)
        val r = t.speak(JvEmo.interj(e) + text, TextToSpeech.QUEUE_FLUSH, null, "jv" + System.currentTimeMillis())
        if (r != TextToSpeech.SUCCESS) finishSpeak()
    }

    // awaaz ka raasta: Gemini (free) -> ElevenLabs -> OpenAI -> phone
    private fun route(text: String, e: String, useGem: Boolean) {
        val gk = prefs.getString("key_gemini", "") ?: ""
        val el = prefs.getString("key_eleven", "") ?: ""
        val oa = prefs.getString("key_openai", "") ?: ""
        if (useGem && gk.length >= 20 && System.currentTimeMillis() > gemBadUntil) geminiSpeak(text, gk, e)
        else if (el.length >= 20 && elAllowed(text)) elevenSpeak(text, el, e)
        else if (oa.length >= 20) openAiSpeak(text, oa)
        else androidSpeak(text, e)
    }

    private fun wavOf(pcm: ByteArray, rate: Int): ByteArray {
        val b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray())
        b.putInt(36 + pcm.size)
        b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray())
        b.putInt(16)
        b.putShort(1.toShort())
        b.putShort(1.toShort())
        b.putInt(rate)
        b.putInt(rate * 2)
        b.putShort(2.toShort())
        b.putShort(16.toShort())
        b.put("data".toByteArray())
        b.putInt(pcm.size)
        return b.array() + pcm
    }

    private val playQ = ArrayList<File>()
    private var queueActive = false
    private var lastQueued = false

    private fun enqueue(f: File, last: Boolean) {
        playQ.add(f)
        if (last) lastQueued = true
        if (!queueActive) playNext()
    }

    private fun playNext() {
        if (playQ.isEmpty()) {
            queueActive = false
            if (lastQueued) {
                lastQueued = false
                finishSpeak()
            }
            return
        }
        queueActive = true
        val f = playQ.removeAt(0)
        try {
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener {
                it.release()
                f.delete()
                player = null
                playNext()
            }
            mp.setOnErrorListener { m, _, _ ->
                m.release()
                player = null
                playNext()
                true
            }
            mp.prepare()
            playing = true
            mp.start()
            player = mp
        } catch (ex: Exception) {
            playNext()
        }
    }

    // lambe jawab ko do hisson mein baant do: pehla hissa jaldi bolna shuru
    private fun splitChunks(t: String): List<String> {
        val s = t.trim()
        if (s.length < 110) return listOf(s)
        var cut = -1
        for (i in 15 until Math.min(s.length, 140)) {
            val ch = s[i]
            if (ch == '।' || ch == '?' || ch == '!' || ch == '.') {
                cut = i + 1
                break
            }
        }
        if (cut < 0 || cut >= s.length - 8) return listOf(s)
        return listOf(s.substring(0, cut).trim(), s.substring(cut).trim())
    }

    private fun geminiSpeak(text: String, key: String, e: String) {
        val parts = splitChunks(text)
        val n = parts.size
        val res = arrayOfNulls<File>(n)
        val done = BooleanArray(n)
        val errs = arrayOfNulls<String>(n)
        var next = 0
        lastQueued = false
        fun pump() {
            while (next < n && done[next]) {
                val f = res[next]
                val isLast = next == n - 1
                if (f == null) {
                    if (next == 0) {
                        val er = errs[0] ?: "Gemini se awaaz nahi mili"
                        gemBadUntil = System.currentTimeMillis() + (if (er.contains("429")) 10 else 5) * 60 * 1000L
                        say(er)
                        next = n
                        route(text, e, false)
                        return
                    } else if (isLast) {
                        lastQueued = true
                        if (!queueActive) finishSpeak()
                    }
                } else {
                    enqueue(f, isLast)
                }
                next++
            }
        }
        for (i in 0 until n) {
            Thread {
                val r = JvGem.synth(this, parts[i], e, i == 0)
                main.post {
                    res[i] = r.first
                    errs[i] = r.second
                    done[i] = true
                    pump()
                }
            }.start()
        }
    }

    // Free mode: sirf chhote jawab ElevenLabs se, mahine ki hadd ke andar
    private fun elAllowed(text: String): Boolean {
        val mode = prefs.getString("el_mode", "free") ?: "free"
        if (mode != "free") return true
        if (text.length > 160) return false
        val ym = SimpleDateFormat("yyyyMM", Locale.US).format(Date())
        if ((prefs.getString("el_month", "") ?: "") != ym) {
            prefs.edit().putString("el_month", ym).putInt("el_used", 0).apply()
        }
        val ok = prefs.getInt("el_used", 0) + text.length <= 9000
        if (!ok) say("ElevenLabs free hadd poori, ab phone ki awaaz")
        return ok
    }

    private fun elCount(n: Int) {
        prefs.edit().putInt("el_used", prefs.getInt("el_used", 0) + n).apply()
    }

    private fun eleven(vid: String, key: String, body: JSONObject): Pair<Int, ByteArray> {
        val conn = URL("https://api.elevenlabs.io/v1/text-to-speech/" + vid + "?output_format=mp3_44100_128").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("xi-api-key", key)
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Accept", "audio/mpeg")
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = conn.responseCode
        val bytes = if (code in 200..299) conn.inputStream.use { it.readBytes() }
        else (conn.errorStream?.use { it.readBytes() } ?: ByteArray(0))
        return Pair(code, bytes)
    }

    private fun elevenSpeak(text: String, key: String, e: String) {
        Thread {
            try {
                val vid = (prefs.getString("el_voice", "") ?: "").trim().ifEmpty { "EXAVITQu4vr4xnSDxMaL" }
                var audio: ByteArray? = null
                val free = (prefs.getString("el_mode", "free") ?: "free") == "free"
                if (!v3Bad && !free) {
                    val b3 = JSONObject()
                        .put("text", JvEmo.tag(e) + text)
                        .put("model_id", "eleven_v3")
                        .put("voice_settings", JSONObject().put("stability", 0.0))
                    val r3 = eleven(vid, key, b3)
                    if (r3.first in 200..299) {
                        audio = r3.second
                    } else {
                        if (r3.first == 400 || r3.first == 404 || r3.first == 422) v3Bad = true
                        say("ElevenLabs v3 nahi chali (" + r3.first + "), purani awaaz")
                    }
                }
                if (audio == null) {
                    val b2 = JSONObject()
                        .put("text", JvEmo.interj(e) + text)
                        .put("model_id", if (free) "eleven_flash_v2_5" else "eleven_multilingual_v2")
                        .put("voice_settings", JvEmo.settings(e))
                    val r2 = eleven(vid, key, b2)
                    if (r2.first in 200..299) {
                        audio = r2.second
                    } else {
                        say("ElevenLabs error " + r2.first + ": " + String(r2.second).take(120))
                        main.post { androidSpeak(text, e) }
                        return@Thread
                    }
                }
                val f = File(cacheDir, "jv_tts.mp3")
                f.writeBytes(audio ?: ByteArray(0))
                elCount(text.length)
                main.post { playFile(f, text) }
            } catch (ex: Exception) {
                say("ElevenLabs masla: " + ex.message)
                main.post { androidSpeak(text, e) }
            }
        }.start()
    }

    private fun openAiSpeak(text: String, key: String) {
        Thread {
            try {
                val body = JSONObject()
                    .put("model", "gpt-4o-mini-tts")
                    .put("voice", prefs.getString("oa_voice", "nova") ?: "nova")
                    .put("input", text)
                    .put("instructions", "Speak in natural conversational Hindi like a loving young wife talking to her husband: warm, soft, affectionate, a little playful, with natural pauses. Never robotic.")
                    .put("response_format", "mp3")
                val conn = URL("https://api.openai.com/v1/audio/speech").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Authorization", "Bearer " + key)
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = conn.responseCode
                if (code in 200..299) {
                    val f = File(cacheDir, "jv_tts.mp3")
                    f.writeBytes(conn.inputStream.use { it.readBytes() })
                    main.post { playFile(f, text) }
                } else {
                    val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    say("OpenAI awaaz error " + code + ": " + err.take(100))
                    main.post { androidSpeak(text) }
                }
            } catch (e: Exception) {
                say("OpenAI awaaz masla: " + e.message)
                main.post { androidSpeak(text) }
            }
        }.start()
    }

    private fun playFile(f: File, text: String) {
        try {
            player?.release()
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener {
                it.release()
                player = null
                finishSpeak()
            }
            mp.setOnErrorListener { m, _, _ ->
                m.release()
                player = null
                androidSpeak(text)
                true
            }
            mp.prepare()
            playing = true
            mp.start()
            player = mp
        } catch (e: Exception) {
            androidSpeak(text)
        }
    }

    // ---------- aane wali call ----------
    private val phoneRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i == null) return
            val st = i.getStringExtra(TelephonyManager.EXTRA_STATE)
            if (st == TelephonyManager.EXTRA_STATE_RINGING) {
                val num = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                if (num != null) ringNum = num
                if (!ringAnnounced) {
                    ringAnnounced = true
                    main.postDelayed({ announceCall() }, 1200)
                }
            } else {
                ringAnnounced = false
                ringNum = null
            }
        }
    }

    private fun announceCall() {
        val n = ringNum
        val who = if (n == null) null else (JvActions.contactName(this, n) ?: n)
        if (who == null) speak("जान, कोई कॉल आ रही है। उठाऊँ या काट दूँ?")
        else speak("जान, " + who + " का कॉल आ रहा है। उठाऊँ या काट दूँ?")
    }

    override fun onDestroy() {
        alive = false
        running = false
        main.removeCallbacksAndMessages(null)
        try {
            unregisterReceiver(phoneRx)
        } catch (e: Exception) {
        }
        try {
            player?.release()
        } catch (e: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
        }
        try {
            wake?.release()
        } catch (e: Exception) {
        }
        say("JARVIS band ho gayi")
        super.onDestroy()
    }
}
