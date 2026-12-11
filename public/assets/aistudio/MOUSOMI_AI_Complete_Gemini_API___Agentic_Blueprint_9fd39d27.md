# MOUSOMI AI — COMPLETE MASTER SPECIFICATION (NATURAL VOICE, AGENTIC PHONE CONTROL, SMART CHATBOT, REAL-TIME NEWS & DECEMBER 2026 GEMINI API ARCHITECTURE)

**Document Version:** December 2026 Ultimate Edition  
**Target Platform:** Android 12+ (Kotlin + Jetpack Compose + Material 3 + Room + EncryptedSharedPreferences + VoiceInteractionService + AccessibilityService + NotificationListenerService)  
**Primary AI Engine:** Google Gemini API (`v1beta` Live Models — December 2026 Verified) + Groq High-Speed Backup  

---

## ১. ন্যাচারাল ক্লাউড ভয়েস ইঞ্জিন (Google Natural Female & Male Voice — TTS, STT & Real-Time S2S)

আপনার **MOUSOMI AI** অ্যাপে একদম মানুষের মতো আবেগপূর্ণ, পরিষ্কার বাংলা (`bn-IN` / `bn-BD`), ইংরেজি (`en-IN` / `en-US`), এবং বাংলিশ কণ্ঠ পেতে ৩ স্তরের ভয়েস আর্কিটেকচার ব্যবহার করতে হবে:

### ১.১ রিয়েল-টাইম লাইভ ভয়েস ও ভিডিও কল (Speech-to-Speech — S2S)
- **Model:** `gemini-4-live` (Bidirectional Multimodal Live WebSocket API)
- **Voice Personas (Female & Male):**
  - **Natural Female Voices:** `Aoede`, `Kore`, `Leda`, `Zephyr` (মিষ্টি, স্বাভাবিক ও প্রাণবন্ত নারী কণ্ঠ)
  - **Natural Male Voices:** `Puck`, `Charon`, `Fenrir`, `Orus` (গম্ভীর, স্পষ্ট ও স্বাভাবিক পুরুষ কণ্ঠ)
- **Live Audio Features:**
  - **Instant Barge-In Interruption:** AI কথা বলার মাঝখানে ইউজার কথা বললেই `<150ms`-এর মধ্যে AI থেমে গিয়ে ইউজারের কথা শুনবে।
  - **Emotional & Expressive Tone:** কথোপকথনের বিষয় অনুযায়ী হাসিখুশি, শান্ত, সহানুভূতিশীল বা সিরিয়াস টোনে কথা বলা।
  - **Low-Latency PCM Pipeline:** Android `AudioRecord` (16kHz Mono PCM) ও `AudioTrack` (24kHz PCM) দিয়ে সরাসরি স্ট্রিমিং।

### ১.২ স্টুডিও-গ্রেড টেক্সট-টু-স্পিচ (TTS — Read Aloud)
- **Primary Gemini TTS Models:** `gemini-3.8-flash-tts` এবং `gemini-3.8-flash-lite-tts`
- **Google Cloud WaveNet / Neural2 Fallback:**
  - বাংলা মেয়ে কণ্ঠ: `bn-IN-Wavenet-A` / `bn-BD-Standard-A`
  - বাংলা ছেলে কণ্ঠ: `bn-IN-Wavenet-B` / `bn-BD-Standard-B`
  - অফলাইন ব্যাকআপ: Android Native `com.google.android.tts`
- **Clean Speech Filter (Mandatory):** ভয়েস আউটপুট দেওয়ার আগে টেক্সট থেকে সব Markdown চিহ্ন (`**`, `##`, `` ` ``, `#`) এবং ইমোজি বাদ দিয়ে শুধুমাত্র পরিষ্কার বাক্য উচ্চারণ করবে, যাতে কোনো রোবটিক শব্দ না হয়।

### ১.৩ নিখুঁত ভয়েস টাইপিং (Speech-to-Text — STT)
- **Models:** Groq `whisper-large-v3-turbo` + Google `SpeechRecognizer` (Streaming Partial Results)
- বাংলা, ইংরেজি ও মিশ্র বাংলিশ কথা নির্ভুলভাবে এবং স্বয়ংক্রিয় বিরামচিহ্নসহ টেক্সটে রূপান্তর।

---

## ২. এজেন্টিক কাজ ও ফুল ফোন কন্ট্রোল (Agentic Mode & Device Control)

**Gemini Function Calling (Tool Use)** + **Android Intents / Deep Links** + **`AccessibilityService`** + **`NotificationListenerService`** একসাথে যুক্ত করলে MOUSOMI AI নিচের সব এজেন্টিক কাজ করতে পারবে:

### ২.১ নেভিগেশন ও লোকেশন এজেন্ট (Google Maps Control)
- **Turn-by-Turn নেভিগেশন চালু:** *"কলকাতা এয়ারপোর্ট যাওয়ার রাস্তা দেখাও"* বললেই `Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=..."))` দিয়ে সরাসরি Google Maps নেভিগেশন চালু।
- **আশেপাশের জায়গা খোঁজা:** ফোনের লাইভ GPS (`FusedLocationProviderClient`) ব্যবহার করে কাছের রেস্তোরাঁ, এটিএম, হাসপাতাল বা পেট্রোল পাম্প খুঁজে ম্যাপে দেখানো।

### ২.২ ইউটিউব ও মিডিয়া কন্ট্রোল (YouTube & Music Agent)
- **সরাসরি গান/ভিডিও প্লে:** *"ইউটিউবে নতুন বাংলা গান চালাও"* বললেই YouTube অ্যাপ খুলে সার্চ ও প্লে করা।
- **হ্যান্ডস-ফ্রি কন্ট্রোল:** ভিডিও স্কিপ করা, ভলিউম বাড়ানো-কমানো, লাইক বা সাবস্ক্রাইব করা।

### ২.৩ কল, SMS ও সোশ্যাল মিডিয়া এজেন্ট (WhatsApp, Facebook, Instagram, Telegram)
- **ফোন কল ও SMS:** কন্টাক্ট নাম খুঁজে সরাসরি কল লাগানো (`ACTION_DIAL`) অথবা প্রাপকের নম্বর ও মেসেজ ড্রাফট করে SMS অ্যাপ ওপেন করা (`sms:<number>?body=<text>`)।
- **WhatsApp / Telegram / Instagram / Facebook:**
  - `NotificationListenerService`-এর মাধ্যমে ইনকামিং মেসেজ পড়ে শোনানো এবং ভয়েস কমান্ডে রিপ্লাই ড্রাফট করে দেওয়া।
  - গ্যালারি বা AI দিয়ে তৈরি ছবি নিয়ে **WhatsApp Status / Instagram Story**-তে ক্যাপশন ও হ্যাশট্যাগসহ শেয়ার স্ক্রিন ওপেন করা।

### ২.৪ অন-স্ক্রিন অটোমেশন ও সিস্টেম কন্ট্রোল
- **যেকোনো অ্যাপ ওপেন ও সেটিংস কন্ট্রোল:** ক্যামেরা, ক্যালকুলেটর, অ্যালার্ম, টাইমার, ফ্ল্যাশলাইট (টর্চ), Wi-Fi বা Bluetooth সেটিংস খোলা।
- **Smart Screen Selection (Circle / Lasso / Rectangle):** স্ক্রিনের যেকোনো লেখায় বা ছবিতে গোল দাগ দিয়ে সাথে সাথে অনুবাদ, সমাধান বা বিশ্লেষণ করা।
- **Accessibility Auto-Tap & Scroll:** ইউজারের অনুমতি সাপেক্ষে স্ক্রিন স্ক্রল করা, বাটনে ক্লিক করা বা সার্চ বক্সে টাইপ করা।
- **Mandatory Safety Rules:** কোনো মেসেজ পাঠানো, পোস্ট পাবলিশ করা বা সংবেদনশীল পরিবর্তনের আগে অবশ্যই একটি **Confirmation Card** দেখাবে এবং স্ক্রিনে সবসময় একটি জরুরি **`Stop`** বাটন থাকবে।

---

## ৩. স্মার্ট চ্যাটবট, দৈনন্দিন রিসার্চ ও রিয়েল-টাইম খবর (Gemini API Grounding)

Gemini API-এর বিল্ট-ইন টুলস ও মাল্টিমোডাল ক্ষমতা ব্যবহার করে চ্যাটবট যা যা করতে পারবে:

### ৩.১ রিয়েল-টাইম খবর ও লাইভ ওয়েব সার্চ (`google_search` Tool)
- **লাইভ ওয়েব গ্রাউন্ডিং:** API পেলোডে `tools: [{ "google_search": {} }]` যুক্ত করলে মডেল সরাসরি ইন্টারনেট থেকে আজকের তাজা খবর, খেলার স্কোর, শেয়ার বাজার, আবহাওয়া, নতুন টেকনোলজি আপডেট এবং যেকোনো সাম্প্রতিক তথ্য খুঁজে আনবে।
- **Clickable Source & Favicon Cards:** প্রতিটি উত্তরের নিচে আসল ওয়েবসাইটের লোগো (`https://www.google.com/s2/favicons?domain=<domain>&sz=128`) এবং ক্লিকযোগ্য সোর্স কার্ড দেখাবে।

### ৩.২ দৈনন্দিন গভীর রিসার্চ ও পড়াশোনা (Deep Research & Analysis)
- **মাল্টি-টার্ন মেমোরি:** পুরনো কথোপকথন ও ইউজারের পছন্দ (`Room` DB + Encrypted Memory) মনে রেখে ব্যক্তিগত সহকারীর মতো উত্তর দেওয়া।
- **ডকুমেন্ট, PDF ও কোড বিশ্লেষণ:** বড় PDF ফাইল, বইয়ের পাতা, বা প্রোগ্রামিং কোড আপলোড করলে তার সারসংক্ষেপ, অনুবাদ, প্রশ্নোত্তর এবং বাগ ফিক্স করে দেওয়া।
- **জটিল গাণিতিক ও বৈজ্ঞানিক সমাধান:** `thinking_level: HIGH` ব্যবহার করে ধাপে ধাপে অঙ্ক, ফিজিক্স, কেমিস্ট্রি বা ইঞ্জিনিয়ারিং সমস্যার সমাধান।

### ৩.৩ ক্রিয়েটর স্টুডিও ও অন-ডিভাইস ইউটিলিটি
- **AI ইমেজ তৈরি ও এডিট:** `gemini-nano-banana-2.1` ও `gemini-3.1-flash-lite-image` দিয়ে নতুন ছবি আঁকা বা পুরনো ছবি এডিট করা।
- **ভিডিও বিশ্লেষণ, গান থেকে লিরিক্স ও MP3 বের করা:** গ্যালারির ভিডিও বিশ্লেষণ, টাইমস্ট্যাম্পসহ গানের লিরিক্স (`.lrc`) তৈরি, এবং অন-ডিভাইস `MediaExtractor`/`MediaMuxer` দিয়ে ভিডিও থেকে অডিও (`.m4a`/`.mp3`) আলাদা করা।
- **OCR, JPG-to-PDF ও Mini App Builder:** ছবি থেকে লেখা কপি (OCR), একাধিক ছবি থেকে PDF তৈরি, এবং তাৎক্ষণিক HTML/JS মিনি ওয়েবসাইট বা গেম তৈরি।

---

## ৪. Gemini API-এর বর্তমান লাইভ মডেল তালিকা (ডিসেম্বর ২০২৬ ভেরিফাইড)

**সতর্কতা:** পুরনো `gemini-2.5-flash` এবং `gemini-2.5-pro` রিটায়ার হয়ে গেছে। অ্যাপে শুধুমাত্র নিচের সক্রিয় মডেলগুলো ব্যবহার করতে হবে:

| কাজের ধরন (Use Case) | প্রাইমারি Gemini মডেল (Live Dec 2026) | ব্যাকআপ / বিকল্প মডেল |
| :--- | :--- | :--- |
| **প্রধান চ্যাট, এজেন্ট ও ভিশন** | `gemini-4-hydrogen` | `llama-3.3-70b-versatile` (Groq) |
| **দ্রুত সার্চ ও মাল্টি-স্টেপ বিশ্লেষণ** | `gemini-4-neon` | `gemini-3.8-flash` |
| **গভীর কোডিং ও রিজনিং** | `gemini-3.8-flash` | `llama-3.3-70b-versatile` (Groq) |
| **অতি-দ্রুত সাধারণ উত্তর** | `gemini-3.5-flash-lite` | `llama-3.1-8b-instant` (Groq) |
| **রিয়েল-টাইম লাইভ ভয়েস ও ভিডিও (S2S)** | `gemini-4-live` | WebSocket Audio Fallback |
| **ন্যাচারাল ভয়েস আউটপুট (TTS)** | `gemini-3.8-flash-tts` | `gemini-3.8-flash-lite-tts` / Google TTS |
| **ইমেজ জেনারেশন ও এডিটিং** | `gemini-nano-banana-2.1` | `gemini-3.1-flash-lite-image` / Pollinations |
| **অডিও ট্রান্সক্রিপশন (STT / Lyrics)** | `whisper-large-v3-turbo` (Groq) | `gemini-3.5-flash-lite` |

---

## ৫. সিকিউরিটি, ওয়েলকাম গ্রিটিং ও API সেটআপ নিয়মাবলী

1. **Greeting & Identity:**
   - Google Sign-In (`CredentialManager` — কোনো Firebase বা `google-services.json` ছাড়াই) করলে আসল পদবি নিয়ে `"Hello, [Surname]"` বলবে; Guest Mode-এ শুধু `"Hello"` বলবে।
   - অ্যাপ খোলার সাথে সাথে একটি ক্রিস্টালাইন অ্যাক্টিভেশন সাউন্ড চিম (`SoundPool`) বাজবে।
2. **Encrypted Key & Password Vault + Biometric Lock:**
   - সমস্ত API Key (`Gemini API Key` ও `Groq API Key`) এবং ব্যক্তিগত পাসওয়ার্ড `EncryptedSharedPreferences`-এ সেভ থাকবে এবং `BiometricPrompt` (ফিঙ্গারপ্রিন্ট/ফেস লক) দিয়ে সুরক্ষিত থাকবে।
   - কখনোই সোর্স কোডে কোনো API Key হার্ডকোড করা যাবে না।

---

## ৬. কোডিং এজেন্টের জন্য সরাসরি নির্দেশ (Master Execution Instruction)

> **Instruction for AI Coding Agent:**  
> উপরের সম্পূর্ণ আর্কিটেকচার অনুযায়ী **MOUSOMI AI** অ্যাপের সমস্ত ফিচার (Natural Female/Male Voice TTS/STT/Live S2S, Agentic Phone & Social Media Control, Smart Chatbot with Real-Time `google_search` Grounding, Image/Video/Audio Studio, এবং ডিসেম্বর ২০২৬-এর লাইভ Gemini 4 & 3.8 + Groq মডেল রাউটার) কোডবেসে ইমপ্লিমেন্ট করুন। কোনো API Key সোর্স কোডে হার্ডকোড করবেন না এবং বিল্ড/টেস্ট (`./gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:assembleDebug`) সম্পন্ন করার পর অ্যাপের **Settings** স্ক্রিনে ইউজারকে তার ব্যক্তিগত **Gemini API Key (`AIza...`)** ও **Groq API Key (`gsk_...`)** পেস্ট করার অপশন দেখান।