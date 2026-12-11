# Part 5: সার্ভিস, পারমিশন ম্যানেজার এবং নেটিভ Android APK র‍্যাপার ব্রিজ

এই ফাইলে **Part 1 থেকে Part 4** পর্যন্ত তৈরি করা পুরো অ্যাপটিকে আপনার ব্যক্তিগত অ্যান্ড্রয়েড ফোনে একটি পূর্ণাঙ্গ নেটিভ অ্যাসিস্ট্যান্ট APK হিসেবে চালানোর জন্য **Services & Permissions Manager**, **AndroidManifest.xml**, **VoiceInteractionService**, **AGSL বর্ডার লাইট ওভারলে**, এবং **JavaScript-to-Kotlin AndroidBridge** কোড ও মেগা-প্রম্পট দেওয়া হলো।

---

## ১. প্রয়োজনীয় সিস্টেম সার্ভিস ও পারমিশনসমূহ

1. **API ও সেশন সার্ভিস (`Gemini API Service`):**
   - আপনার ব্যক্তিগত Gemini API Key নিরাপদে সংরক্ষণ, মডেল কানেকশন টেস্ট, এবং লাইভ সেশনের জন্য এফেমেরাল টোকেন বা স্ট্যান্ডার্ড API কল হ্যান্ডলিং।
2. **মাইক্রোফোন ও স্পিচ সার্ভিস (`RECORD_AUDIO`):**
   - ভয়েস কমান্ড, লাইভ কথোপকথন এবং স্পিচ-টু-টেক্সট ইনপুটের জন্য।
3. **স্ক্রিন ক্যাপচার ও শেয়ারিং সার্ভিস (`MediaProjection` + `FOREGROUND_SERVICE_MEDIA_PROJECTION`):**
   - অ্যান্ড্রয়েড ১৪+ নিয়ম মেনে ফোরগ্রাউন্ড সার্ভিস টাইপ `mediaProjection` সহ প্রতি সেশনে ইউজার সম্মতি নিয়ে স্ক্রিন ক্যাপচার ও ৩ সেকেন্ডের Screen Share বর্ডার লাইট ট্রিগার করা।
4. **ফ্লোটিং ওভারলে ও এজ বর্ডার লাইট সার্ভিস (`SYSTEM_ALERT_WINDOW`):**
   - `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE` ব্যবহার করে অন্য সব অ্যাপের ওপর বর্ডার লাইট এবং ফ্লোটিং পিল চালানো।
5. **ডিফল্ট ডিজিটাল অ্যাসিস্ট্যান্ট সার্ভিস (`VoiceInteractionService` + `ACTION_ASSIST`):**
   - ফোনের পাওয়ার বাটন বা হোম জেসচার চেপে ধরলে আপনার **Personal Gemini** অ্যাপটি যেন সরাসরি ওপেন হয়।
6. **লোকেশন ও হার্ডওয়্যার ইন্টেন্ট ব্রিজ (`ACCESS_FINE_LOCATION`, `CameraManager`, `AudioManager`):**
   - নিকটবর্তী দোকান খুঁজে ম্যাপস নেভিগেশন চালু করা, ফ্ল্যাশলাইট টগল করা এবং সাউন্ড ফিক্স করার নেটিভ ব্রিজ।

---

## ২. Google AI Studio-তে বসানোর জন্য Part 5 মেগা-প্রম্পট (কপি-পেস্ট রেডি)

```text
Now build Part 5 on top of the existing "Personal Gemini 3D" app: Complete the "Services" tab with a live Permissions & Services Health Dashboard and a built-in "Export Android Native APK Bridge" generator so I can wrap this entire web app into a personal Android APK.

1. LIVE SERVICES & PERMISSIONS HEALTH DASHBOARD ("Services" Tab):
   - Display interactive, real-time status cards with **Check / Grant**, **Test Service**, and **Setup Guide** actions for all 6 core services:
     1) **Gemini API & Model Router Service**: Shows API Key validity, active model IDs for Auto/Live/Function/Coding/Multitask, and latency test button.
     2) **Microphone & Voice Input (`RECORD_AUDIO`)**: Checks browser `navigator.mediaDevices` / Android mic permission status with live audio level meter.
     3) **Screen Share & Capture (`MediaProjection` / `getDisplayMedia`)**: Checks screen capture availability and tests the 3-second Screen Share Border Light pulse.
     4) **Floating Window & Edge Border Light (`SYSTEM_ALERT_WINDOW`)**: Displays overlay readiness and explains `TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_TOUCHABLE` touch pass-through status.
     5) **Default Digital Assistant (`VoiceInteractionService`)**: Shows Android `ACTION_ASSIST` binding readiness for launching via power/home gesture.
     6) **Maps, Audio & Torch Hardware Bridge (`AndroidBridge`)**: Detects whether the app is running inside a browser or a native Android WebView APK wrapper (`window.AndroidBridge`).

2. BUILT-IN "EXPORT ANDROID NATIVE APK BRIDGE" CODE & CONFIG DRAWER:
   - Add a clean tabbed code-export modal with one-click **Copy** and **Download** buttons containing ready-to-use files for wrapping this UI into an Android Kotlin WebView APK:
     * **Tab 1 — `AndroidManifest.xml`**: Complete manifest permissions (`INTERNET`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `CAMERA`), `<queries>` for Google Maps, Clock, and Dialer, `AssistActivity` (`android.intent.action.ASSIST`), `VoiceInteractionService`, and `BorderLightOverlayService`.
     * **Tab 2 — `res/xml/voice_interaction_service.xml`**: Ready-to-use assistant metadata XML so the app appears in Android's Default Digital Assistant picker.
     * **Tab 3 — `AndroidBridge.kt` (Kotlin WebView Interface)**: Complete `@JavascriptInterface` class implementing `toggleTorch(enabled: Boolean)` via `CameraManager.setTorchMode()`, `startNavigation(query: String, mode: String)` via `google.navigation:q=...` Intent, `fixAudio()` via `AudioManager`, `setAlarm(hour: Int, minute: Int, label: String)` via `AlarmClock.ACTION_SET_ALARM`, `openDialer(number: String)` via `Intent.ACTION_DIAL`, and `setBorderLightState(mode: String)` to control the native edge-glow overlay window.
     * **Tab 4 — `BorderLightOverlayService.kt`**: Native Android `WindowManager` overlay service using `TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_TOUCHABLE`, `FLAG_NOT_FOCUSABLE`, `PixelFormat.TRANSLUCENT`, and `WindowInsets.getRoundedCorner()` for smooth corner-hugging edge glow in both continuous Live mode and 3-second Screen Share pulse mode.
```
