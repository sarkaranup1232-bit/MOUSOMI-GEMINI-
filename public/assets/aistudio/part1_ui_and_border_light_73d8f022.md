# Part 1: প্রিমিয়াম ৩ডি ইউআই, মডেল সুইচার (Gemini Auto + ৪ মডেল) এবং বর্ডার লাইট সিস্টেম

এই ফাইলে আপনার ব্যক্তিগত **Personal Gemini** অ্যাপের সম্পূর্ণ ভিত্তি—অর্থাৎ প্রিমিয়াম ৩ডি গ্লাসমরফিক ইউজার ইন্টারফেস (UI), স্মার্ট মডেল রাউটার (**Gemini Auto** + ৪টি বিশেষায়িত মডেল), এবং **Live Assistant** ও **Screen Share**-এর জন্য রিয়েল-টাইম **বর্ডার লাইট (Edge Glow Overlay)** সিস্টেমের পূর্ণাঙ্গ আর্কিটেকচার এবং Google AI Studio-তে কপি-পেস্ট করার উপযোগী মেগা-প্রম্পট দেওয়া হলো।

---

## ১. ইউআই (UI) ও ডিজাইন আর্কিটেকচারের বিস্তারিত বিবরণ

### ক. নো-টুডি / নো-স্কেচিং এবং ভলিউমেট্রিক ৩ডি ডিজাইন নীতি
- **প্রকৃত জেড-গভীরতা (Z-Depth Elevation):** সাধারণ ফ্ল্যাট কার্ড বা স্কেচ-ধর্মী এসভিজি বর্জন করে প্রতিটি প্যানেল, ডক এবং অর্বকে প্রকৃত ৩ডি গভীরতায় (`Level 0` থেকে `Level +5`) সাজানো হবে।
- **React Three Fiber (R3F) ও Three.js ভয়েস অর্ব:** স্ক্রিনের কেন্দ্রে একটি ইন্টারঅ্যাক্টিভ ৩ডি ভয়েস অর্ব থাকবে যা চারটি অবস্থায় (Idle, Listening, Thinking, Speaking) রঙ, তরঙ্গ এবং আলো পরিবর্তন করবে।
- **Material 3 Expressive মোশন ও স্পেসিং:**
  - সব বাটন এবং কার্ডের ভেতরে ন্যূনতম `16px` প্যাডিং এবং দুটি এলিমেন্টের মাঝে `10px–16px` ফাঁকা জায়গা বাধ্যতামূলক (যাতে কোনো বাটন ওভারল্যাপ না করে বা লেখা কেটে না যায়)।
  - ডার্ক গ্লাসমরফিক থিম (`#0B0F19` বেস ব্যাকগ্রাউন্ড, `backdrop-filter: blur(24px)`, সূক্ষ্ম `1px` গ্রেডিয়েন্ট বর্ডার)।
  - **বাংলা ও ইংরেজি ফন্ট সাপোর্ট:** বাংলা লেখার যুক্তাক্ষর ও মাত্রা নিখুঁত রাখতে `Noto Sans Bengali` এবং ইংরেজি/কোডের জন্য `Google Sans Flex` / `JetBrains Mono`।

### খ. টপ হেডার ও স্মার্ট মডেল রাউটার (Gemini Auto + ৪টি পাওয়ারফুল মডেল)
1. **Gemini Auto (Smart Intent Router):**
   - ব্যবহারকারীর ইনপুট (ভয়েস, টেক্সট, স্ক্রিন বা টাস্ক) বিশ্লেষণ করে স্বয়ংক্রিয়ভাবে সঠিক মডেলে রাউট করবে।
   - হেডারে লাইভ রাউটিং ব্যাজ দেখাবে: যেমন `Auto → Live Voice`, `Auto → Function Task`, `Auto → Coding`, অথবা `Auto → Multitask`।
2. **মডেল ১ — Live & Multimodal (রিয়েল-টাইম ভয়েস ও ভিশন):**
   - লাইভ কথোপকথন, ক্যামেরা/স্ক্রিন দেখে তাৎক্ষণিক উত্তর এবং বর্ডার লাইট অ্যানিমেশন সিঙ্ক করার জন্য।
3. **মডেল ২ — Function Calling & Tasks (ফোন কন্ট্রোল ও অটোমেশন):**
   - ম্যাপস নেভিগেশন, সাউন্ড ফিক্স, ফ্ল্যাশলাইট, অ্যালার্ম, ডায়ালার ও অ্যাপ লঞ্চের স্ট্রাকচার্ড JSON প্যারামিটার বের করার জন্য।
4. **মডেল ৩ — Coding & UI Builder (কোডিং ও ডিবাগিং):**
   - অ্যাপ কোড, শেডার, স্ক্রিপ্ট, বাগ ফিক্স এবং UI কম্পোনেন্ট তৈরির জন্য।
5. **মডেল ৪ — Multitask & Deep Reasoning (মাল্টিটাস্ক ও গবেষণা):**
   - অনুবাদ, দীর্ঘ লেখার সারসংক্ষেপ, তুলনা, পরিকল্পনা এবং ডিপ রিসার্চ রিপোর্ট তৈরির জন্য।
6. **কনফিগারযোগ্য মডেল ID:** Settings প্যানেলে ৪টি মডেলের ID এডিট করার অপশন থাকবে যাতে আপনার Gemini API Key-তে সক্রিয় থাকা যেকোনো ফ্রি বা প্রো মডেল সহজেই বসানো যায়।

### গ. বর্ডার লাইট (Edge Glow Overlay) সিস্টেম
- **Live Assistant অন থাকলে:** স্ক্রিনের চারপাশে অবিরাম, শ্বাস-প্রশ্বাসের মতো স্পন্দনশীল (breathing) জেমিনি মাল্টি-কালার গ্রেডিয়েন্ট বর্ডার লাইট জ্বলবে, যা মাইক্রোফোন ও এআই ভয়েসের তীব্রতার সাথে ওঠানামা করবে।
- **Screen Share শুরু করলে:** স্ক্রিন শেয়ার চালু হওয়ার সাথে সাথে **৩ সেকেন্ডের** একটি উজ্জ্বল সুইপিং পালস বর্ডার লাইট জ্বলে উঠবে (যা নিশ্চিত করবে স্ক্রিন শেয়ার শুরু হয়েছে), এরপর তা একটি পরিচ্ছন্ন অ্যাক্টিভ স্ক্রিন-শেয়ার ইন্ডিকেটর ও **Stop Sharing** বাটনে রূপান্তরিত হবে।
- **টাচ পাস-থ্রু (Touch Pass-Through):** ওয়েবে `pointer-events: none` এবং নেটিভ অ্যান্ড্রয়েডে `TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE` ব্যবহার করা হবে যাতে বর্ডার লাইট জ্বললেও নিচের অ্যাপে টাচ করতে কোনো বাধা না হয়।
- **ফোনের গোল কোণা ও নচ অ্যালাইনমেন্ট:** অ্যান্ড্রয়েড ১২+ `WindowInsets.getRoundedCorner()` ও `DisplayCutout` অনুযায়ী বর্ডার লাইট ডিভাইসের কোণার বক্রতা অনুসরণ করবে।

---

## ২. Google AI Studio-তে বসানোর জন্য Part 1 মেগা-প্রম্পট (কপি-পেস্ট রেডি)

```text
Build Part 1 of an all-in-one personal AI assistant web/app interface called "Personal Gemini 3D" in Google AI Studio with full Bengali (বাংলা) and English support.

1. VISUAL DESIGN & LAYOUT ARCHITECTURE (NO OVERLAP, NO FLAT WIREFRAMES):
   - Create a studio-grade volumetric 3D glassmorphic dark UI (`#090D16` deep space canvas, translucent frosted glass panels with `backdrop-blur-xl`, subtle glowing 1px gradient borders, and Material 3 Expressive depth elevation).
   - Centerpiece 3D Interactive Voice Orb built with Three.js / React Three Fiber (or smooth WebGL shader canvas) that morphs and reacts dynamically across 4 states: Idle, Listening, Thinking, and Speaking.
   - Enforce strict layout hygiene: every button, pill, and card must have minimum `16px` internal padding and `10px–16px` gaps. Zero overlapping text or clipped icons on mobile (`360px–430px`) and desktop screens.
   - Typography: Load `Noto Sans Bengali` for crisp Bengali script rendering (with generous line-height so Bengali matra and conjuncts never clip) paired with `Google Sans Flex` / `Inter` and `JetBrains Mono`.

2. TOP HEADER & SMART MODEL ROUTER ("Gemini Auto" + 4 SPECIALIZED MODELS):
   - Build a sleek top control bar with:
     * App Identity badge ("Personal Gemini") + Connection Status pill ("Live Ready" / "Demo Mode").
     * Primary **"Gemini Auto"** smart router toggle that analyzes the user's message and automatically routes to the best engine while displaying an animated route badge (e.g., `Auto → Live Voice`, `Auto → Phone Task`, `Auto → Coding`, `Auto → Multitask`).
     * 4 selectable model pills:
       1) **Live & Multimodal** (Real-time voice, camera, screen context)
       2) **Function & Tasks** (Device control, Maps, Sound Fix, Torch, Intents)
       3) **Coding & Builder** (Code generation, UI, debugging, scripts)
       4) **Multitask & Reasoning** (Summaries, translation, step-by-step research)
   - Include a Model ID Configuration modal in Settings so I can customize the exact Gemini API model strings (e.g., `gemini-2.5-flash`, `gemini-2.5-pro`, `gemini-4-hydrogen`, `gemini-4-live`) available on my API key.

3. EDGE BORDER LIGHT SYSTEM (LIVE ASSISTANT & TEMPORARY SCREEN SHARE GLOW):
   - Implement a dedicated, non-blocking, touch-pass-through (`pointer-events: none`) full-viewport Edge Border Light Overlay with rounded screen-corner curvature and multi-color animated conic/mesh gradient bloom:
     * **State A — Live Assistant ON:** Continuous, smooth breathing edge glow around all 4 edges of the screen that pulses dynamically with simulated or real microphone/voice audio levels.
     * **State B — Screen Share Started:** Trigger an immediate, vivid 3-second sweeping Border Light activation flash around the screen edges to visually confirm screen sharing started, then transition into a subtle persistent edge line paired with a floating "Sharing screen with Live" pill and a red "Stop Sharing" button.
     * **Customization & Simulator:** Add an interactive "Border Light Control & Preview" drawer with toggles to test Live Border Light, trigger the 3-second Screen Share Pulse, and adjust glow thickness, speed, and color theme (Gemini Aurora, Cyber Cyan, Solar Gold).

4. BOTTOM NAVIGATION & API KEY / DEMO FALLBACK SYSTEM:
   - 5 spacious bottom navigation tabs: **Chat**, **Live & Overlay**, **Vision & Draw**, **Tasks & Control**, **Services**.
   - In the **Chat** tab, include bilingual quick-prompt chips, copyable markdown/code blocks, a **Stop** button while generating, and a **Retry** button on stopped/failed responses.
   - If no Gemini API Key is configured, display a clean, non-broken **"API Key Required"** glass card with an instant **"Enter API Key"** input and a one-click **"Enable Interactive Demo Mode"** switch so every feature works immediately out of the box.
```
