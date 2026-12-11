# Part 4: ম্যাপস নেভিগেশন, উন্নত সাউন্ড ফিক্স, ফ্ল্যাশলাইট এবং ফোন কন্ট্রোল টাস্ক এজেন্ট

এই ফাইলে আপনার ব্যক্তিগত অ্যাসিস্ট্যান্টের সবচেয়ে গুরুত্বপূর্ণ বাস্তব কাজের ফিচারগুলো—অর্থাৎ **ম্যাপস নেভিগেশন চালু করা** ("আমার নিকটবর্তী এই দোকানটার কাছে নেভিগেশন অন করে দিন"), **উন্নত সাউন্ড ও অডিও ফিক্স উইজার্ড**, **ফ্ল্যাশলাইট (টর্চ) অন-অফ**, এবং **১ থেকে ১৫০টি ফোন কন্ট্রোল ও প্রোডাক্টিভিটি টাস্ক হাব**-এর পূর্ণাঙ্গ বিবরণ এবং মেগা-প্রম্পট দেওয়া হলো।

---

## ১. মূল ফোন কন্ট্রোল ও টাস্ক এজেন্ট সিস্টেমসমূহ

### ক. ম্যাপস ও টার্ন-বাই-টার্ন নেভিগেশন এজেন্ট
- **প্রাকৃতিক বাংলা ও ইংরেজি কমান্ড বোঝা:** যেমন *"আমার নিকটবর্তী মুদি দোকানের কাছে নেভিগেশন অন করে দিন"*, *"কাছের ফার্মেসিতে বাইকে যাওয়ার রুট দেখাও"*, অথবা *"Navigate to nearest petrol pump"*।
- **প্যারামিটার এক্সট্র্যাকশন:** কমান্ড থেকে **গন্তব্য (Destination)**, **যাতায়াতের মাধ্যম (Bike, Car, Walk, Transit)**, এবং **রুট প্রিফারেন্স (Avoid tolls/highways)** আলাদা করা।
- **সরাসরি নেভিগেশন ট্রিগার:** ওয়েবে Google Maps Directions URL (`https://www.google.com/maps/dir/?api=1&destination=...&travelmode=...`) এবং অ্যান্ড্রয়েড র‍্যাপারে সরাসরি `google.navigation:q=...` ইন্টেন্ট কল করার সুবিধা।

### খ. উন্নত সাউন্ড ও অডিও ফিক্স উইজার্ড (Sound Fix Troubleshooter)
- **৪টি আলাদা ভলিউম কন্ট্রোল:** **Media**, **Ringtone**, **Alarm**, এবং **In-Call Volume** স্লাইডার ও কুইক মিউট/আনমিউট টগল।
- **সাউন্ড মোড সুইচার:** এক ট্যাপে **Ring**, **Vibrate**, এবং **Silent / DND** মোড পরিবর্তন।
- **এক-ক্লিক "Sound Fix Diagnostic" উইজার্ড:** ফোনে সাউন্ড না এলে বা ভয়েস শোনা না গেলে ধাপে ধাপে পরীক্ষা ও সমাধান করবে:
  1. ডিভাইস মিউট বা ভলিউম শূন্য আছে কি না তা চেক ও রিসেট।
  2. Do Not Disturb (DND) চালু আছে কি না তা যাচাই।
  3. Bluetooth হেডফোন বা স্পিকারে অডিও আটকে আছে কি না তা শনাক্ত করে ফোন স্পিকারে ফেরানোর গাইড/সেটিংস।
  4. মাইক্রোফোন পারমিশন ও TTS (Text-to-Speech) ভয়েস আউটপুট টেস্ট।

### গ. ফ্ল্যাশলাইট (টর্চ) এবং সম্পূর্ণ ফোন কন্ট্রোল টাস্ক হাব
- **ফ্ল্যাশলাইট অন-অফ:** *"লাইট অন করো"*, *"টর্চ জ্বালাও"*, বা *"ফ্ল্যাশলাইট বন্ধ করো"* বললেই টর্চ টগল হবে (ভিজ্যুয়াল বিম অ্যানিমেশন + অ্যান্ড্রয়েড `CameraManager.setTorchMode()` ব্রিজ)।
- **কনফার্মেশন-ভিত্তিক টাস্ক কার্ড:** প্রতিটি অ্যাকশনের আগে একটি পরিষ্কার কার্ডে **Detected Intent**, **Parsed Arguments**, **Confirm / Cancel** বাটন এবং **Execution Log** দেখাবে—যাতে ভুল কমান্ডে অনাকাঙ্ক্ষিত কাজ না ঘটে।
- **অতিরিক্ত টাস্কসমূহ:** অ্যালার্ম সেট (`ACTION_SET_ALARM`), টাইমার, ডায়ালার খোলা (`ACTION_DIAL`), ব্রাইটনেস ও ডার্ক মোড, Wi-Fi/Bluetooth সেটিংস, নোট ও রিমাইন্ডার ম্যানেজার, এবং কুইক অ্যাপ লঞ্চার।

---

## ২. Google AI Studio-তে বসানোর জন্য Part 4 মেগা-প্রম্পট (কপি-পেস্ট রেডি)

```text
Now build Part 4 on top of the existing "Personal Gemini 3D" app: Complete the "Tasks & Control" Phone Control Agent Hub with Bengali & English natural-language command parsing, Maps Navigation, Advanced Sound Fix, Flashlight control, and comprehensive device/productivity task modules.

1. NATURAL-LANGUAGE PHONE CONTROL COMMAND BAR & CONFIRM-FIRST ENGINE:
   - Add a dedicated bilingual command bar (voice + text) at the top of "Tasks & Control" with quick test chips (e.g., "নিকটবর্তী দোকানের কাছে নেভিগেশন অন করো", "সাউন্ড ফিক্স করো", "লাইট অন করো", "সকাল ৭টার অ্যালার্ম দাও").
   - When any command is entered, parse it using Function Calling logic into a structured **Task Confirmation Card** showing:
     * Task Name & Category Icon
     * Extracted Parameters (e.g., Destination, Travel Mode, Volume Level, Torch State, Alarm Time)
     * **Confirm & Execute** button, **Edit Parameters** option, and **Cancel** button
     * Live **Execution History Log** with timestamps and status badges.

2. MAPS & TURN-BY-TURN NAVIGATION MODULE:
   - Build a dedicated Maps Navigation widget supporting queries like "আমার নিকটবর্তী এই দোকানটার কাছে নেভিগেশন অন করে দিন" or "nearest pharmacy route".
   - Allow selecting Travel Mode (**Bike**, **Car**, **Walk**, **Transit**), Saved Places (**Home**, **Work**, **Parked Location**), and Launch Navigation button that triggers `window.AndroidBridge?.startNavigation(destination, mode)` when inside an Android wrapper or opens Google Maps Turn-by-Turn Directions URL (`https://www.google.com/maps/dir/?api=1&destination=...&travelmode=...`) directly in the browser.

3. ADVANCED SOUND & AUDIO FIX WIZARD:
   - Create an interactive Audio Control & Troubleshooter panel featuring:
     * Individual sliders for **Media**, **Ring**, **Alarm**, and **Call** volume + **Ring / Vibrate / Silent / DND** mode pills.
     * One-tap **"Run Sound Fix Diagnostic"** wizard that walks through and resolves common audio issues: (Step 1) Unmute & boost Media/TTS volume, (Step 2) Check Do Not Disturb status, (Step 3) Check Bluetooth audio routing vs. Phone Speaker, (Step 4) Test Microphone input & Bengali/English TTS Voice Output with a "Play Test Sound" button.

4. FLASHLIGHT (TORCH) & ALL-IN-ONE DEVICE TASK TILES:
   - **Flashlight (Torch) Card**: Instant ON/OFF toggle ("লাইট অন করো" / "লাইট বন্ধ করো") with a 3D glowing beam indicator and `window.AndroidBridge?.toggleTorch(state)` hook.
   - **Quick Device & Productivity Tiles**:
     * **Alarms & Focus Timer**: Set alarms (`AlarmClock.ACTION_SET_ALARM`) and Pomodoro countdown timers.
     * **Dialer & Message Drafts**: Open phone dialer safely (`Intent.ACTION_DIAL`) and draft Bengali/English SMS, WhatsApp, or Email messages.
     * **Display & System Shortcuts**: Brightness slider, Dark/Night mode toggle, and quick launchers for Wi-Fi, Bluetooth, Battery, App Permissions, and Default Assistant settings.
     * **Smart Notes & To-Do List**: Interactive checklist and quick note saver synced in local storage.
```
