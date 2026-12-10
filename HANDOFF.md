# JARVIS / MYRA app - handoff (naye chat ke liye)

## Project
- Android voice assistant, programmatic UI (koi XML nahi), Kotlin. Repo: mrijan9090-stack/Jarvis (GitHub), build GitHub Actions se, APK Releases se install.
- Root files: MainActivity.kt, VoiceService.kt, AndroidManifest.xml, app.build.gradle.kts, icon.png, debug.keystore, .github/workflows/main.yml
- main.yml build ke waqt files app/ mein move karta hai, manifest mein permissions/service/receiver patch karta hai, fixed debug.keystore lagata hai (update purani app ke upar install hoti hai).

## User ki sakht hidayat
- Reply Roman Urdu mein. Bar bar install nahi, bataiye kaunsa hissa badalna hai.
- WhatsApp ko kabhi nahi chhuna/kholna. Phone ki gallery ko nahi chhuna.
- Paid voice nahi, free natural ladki ki awaaz (cute, khush). Kisi asli insaan ki awaaz clone nahi karni.

## Kya bana hai
- Home (hara particles orb, pills Memory/Chat/Soul/Settings, news brief, system log), Chat, Voice, History, Settings.
- Hamesha sunna (AudioRecord + Groq Whisper), Groq LLM (openai/gpt-oss-120b; llama models band), echo filter, "chup" command, wake-only toggle.
- Awaaz chain: Gemini 3.8 TTS (Interactions API, style + <laugh>/<sob> tags) -> ElevenLabs -> OpenAI -> phone TTS. Bhaav tags [pyar][khush][hansi][udaas][rona][shararati][naraz].
- Calls: naam bolkar call, uthana, katna, aane wali call ka naam bolna (contacts Hindi/Roman fuzzy match).
- Social Manager: Telegram, Facebook Page, Instagram (photo), X post, YouTube stats (OAuth device flow), Instagram followers.
- Internet search (DuckDuckGo+Wikipedia+News -> Groq jawab), webpage summary, mausam (Open-Meteo), memory, soul/persona, tasks, reminders (awaaz se: "kal subah 8:30 baje ... yaad dilao").

## Abhi NAHI bana (user chahta hai)
- "Subah 8:30 par comedy script + voiceover ke saath YouTube par video upload": script (LLM) aur voiceover (Gemini TTS) ban sakte hain; video file banana (MediaCodec/MediaMuxer, ~250 lines) aur YouTube upload (OAuth scope youtube, videos.insert resumable) baqi hai. NOTE: unverified API project se upload hui videos private lagti hain jab tak Google audit na ho.
- Instagram Reels/video post: Graph API ko public video URL chahiye, abhi nahi.
- Google Ads chalana: developer token approval chahiye, nahi ho sakta.

## Pichle masle jo theek kiye
- Groq 404 (purane llama models band) -> sirf gpt-oss-120b/20b.
- Awaaz mein style line bol deti thi -> naya Gemini API.
- Baar baar bolna -> echo filter, playing flag, name-wake option.
- "channel + video" par sirf subscribers batata tha -> ab sirf stats words par.

## Naya (Studio)
- Settings -> Studio: comedy script/title/tags (Groq), voiceover (Gemini TTS, Downloads/JARVIS mein save), Google Ads copy (headlines/keywords/budget). Upload aur campaign launch user khud karta hai.
- Google Ads API direct: developer token 9 Sep 2026 ko band; ab access Cloud project par (Explorer access). OAuth 'adwords' ke liye browser wala login chahiye (device flow mein confirm nahi). Abhi nahi bana.

## ABHI ADHURA (naye chat mein yahin se shuru karo)
User ne MainActivity.kt, VoiceService.kt, HANDOFF.md GitHub par upload kar di hain. Agla kaam, is tarteeb se:
1. LATENCY (sab se zaroori, user bahut shikayat kar raha hai, jawab 5-10 sec mein aata hai):
   - Gemini TTS ko jumlon mein todna: pehla jumla bante hi bajna shuru, baqi peeche banta rahe (VoiceService.geminiSpeak, JvGem.synth mein fname + useTag param, playQ/enqueue/playNext).
   - Voice ke liye tez model (voice_fast = gpt-oss-20b) Voice tab mein toggle ke saath.
2. LLM TOOL ROUTER: askLLM mein Groq "tools" ke zariye ek function do_task(command). Model command ko saaf Hindi mein likhe, phir JvActions.handle / asyncHandle / parsePost se chalao. Isse "jo bolun wo kare" behtar ho.
3. Awaaz aur natural: voicePrompt mein bolchal wali Hindi + 'arre', 'hmm' jaise chhote shabd; JvEmo.gemStyle(normal) ko "real young Indian woman on a phone call, relaxed pace, small pauses" karo.
4. Google Ads API (user ka Ads account bana hai, billing abhi baqi): Customer ID + Cloud project + OAuth client chahiye. Developer token 9 Sep 2026 se band, access Cloud project se (Explorer access). Browser wala OAuth banana hoga, device flow mein 'adwords' scope confirm nahi.
5. Video khud banana (MediaCodec/MediaMuxer) aur YouTube upload; Instagram Reels. Abhi nahi bane.
Hamesha yaad rakho: Roman Urdu mein jawab, WhatsApp aur gallery ko nahi chhuna, code compile nahi ho sakta (blind), isliye ek hissa ek waqt mein.

## Taaza update
- Studio mein ab website (HTML + preview + .html save), supplier finder (DuckDuckGo links + inquiry message), coding madad bhi hai (MainActivity.kt: siteCard/supplierCard/codeCard; VoiceService.kt: JvWeb.searchLinks, llm(raw)).
- Ye sab abhi tak build karke test NAHI hua. User pehle upload karke build/install karega; jo error aaye (e: file:///...) wahi theek karna.
- Agla kaam: ABHI ADHURA ki list ke number 1 (latency) se shuru.
