# Part 3: ইমেজ জেনারেশন স্টুডিও এবং মাল্টিমোডাল ছবি/স্ক্রিন অ্যানালাইসিস ওয়ার্কস্পেস

এই ফাইলে **Part 1 ও Part 2**-এর সাথে যুক্ত করার জন্য **Image Generation Studio** (প্রম্পট লিখে নতুন ছবি তৈরি ও এডিট করা) এবং **Deep Image & Screenshot Analyzer** (যেকোনো ছবি বা স্ক্রিনশটের লেখা পড়া, অনুবাদ, অ্যাপ এরর সমাধান, ডিজাইন গাইড ও নিরাপত্তা যাচাই)-এর পূর্ণাঙ্গ বিবরণ এবং মেগা-প্রম্পট দেওয়া হলো।

---

## ১. ইমেজ জেনারেশন স্টুডিও ও ভিশন অ্যানালাইসিসের মূল ফিচারসমূহ

### ক. ইমেজ জেনারেশন ও এডিটিং স্টুডিও
- **বাংলা ও ইংরেজি প্রম্পট সাপোর্ট:** বাংলায় লিখলেও তা স্বয়ংক্রিয়ভাবে বিস্তারিত ভিজ্যুয়াল প্রম্পটে রূপান্তর করার **Enhance Prompt** বাটন থাকবে।
- **স্টাইল ও অ্যাসপেক্ট রেশিও প্রিসেট:**
  - স্টাইল: `3D Glass Icon`, `App UI Mockup`, `YouTube Thumbnail / Banner`, `Photorealistic`, `Logo & Vector Art`, `Anime / Illustration`।
  - রেশিও: `1:1` (Square), `16:9` (Landscape/Banner), `9:16` (Mobile Story/Wallpaper), `4:3`।
- **কনফিগারযোগ্য ইমেজ মডেল:** Settings-এ ইমেজ জেনারেশন মডেল ID (যেমন `gemini-2.5-flash-image` / `gemini-nano-banana-2.1` / `gemini-3-pro-image`) বসানোর সুবিধা থাকবে, এবং API Key না থাকলে ডেমো মোডে উচ্চমানের প্রিভিউ কার্ড দেখাবে।
- **ওয়ান-ক্লিক অ্যাকশন:** জেনারেট হওয়া ছবি **Download** করা, **Copy Prompt** করা, অথবা সরাসরি **Send to Circle-to-Ask Crop Editor**-এ পাঠিয়ে নির্দিষ্ট অংশ এডিট করার সুবিধা।

### খ. ডিপ ইমেজ ও স্ক্রিনশট অ্যানালাইজার
- **৪টি বিশেষায়িত অ্যানালাইসিস মোড:**
  1. **OCR ও বাংলা-ইংরেজি অনুবাদ:** ছবির ভেতরের সব লেখা নিখুঁতভাবে বের করে কপিযোগ্য টেক্সট ও বাংলা অনুবাদ দেওয়া।
  2. **অ্যাপ এরর ও সেটিংস ট্রাবলশুটার:** ফোনের কোনো সেটিংস বা অ্যাপ এরর স্ক্রিনশট দিলে কী ভুল হয়েছে এবং ধাপে ধাপে কীভাবে ঠিক করতে হবে তা দেখানো।
  3. **ডিজাইন ও ক্রিয়েটিভ টিউটোরিয়াল গাইড:** কোনো লোগো, ব্যানার বা UI স্ক্রিনশট দিলে PixelLab, Flow বা কোডিংয়ে কীভাবে তা তৈরি করা যাবে তার ধাপ বলে দেওয়া।
  4. **স্ক্যাম, ফিশিং ও সেফটি অডিট:** সন্দেহজনক মেসেজ, পেমেন্ট স্ক্রিন বা ওয়েবসাইটের স্ক্রিনশট দিলে ঝুঁকিপূর্ণ দিকগুলো লাল সতর্কতা ব্যাজসহ চিহ্নিত করা।

---

## ২. Google AI Studio-তে বসানোর জন্য Part 3 মেগা-প্রম্পট (কপি-পেস্ট রেডি)

```text
Now build Part 3 on top of the existing "Personal Gemini 3D" app: Complete the "Vision & Draw" tab with a full Image Generation Studio and Multimodal Image & Screenshot Analyzer.

1. IMAGE GENERATION & EDITING STUDIO:
   - Create a dedicated "Generate Image" panel with:
     * Bilingual prompt textarea (বাংলা & English) + a magic **"Enhance Prompt"** button that expands short ideas into detailed studio lighting, camera, and texture prompts.
     * Visual Style selector pills: **3D Icon**, **Mobile UI Concept**, **Banner / Thumbnail**, **Photorealistic**, **Logo / Emblem**, **Digital Art**.
     * Aspect Ratio selector pills: **1:1**, **16:9**, **9:16**, **4:3**.
     * Configurable Image Model ID in Settings (so any active Gemini image generation model on my API key works seamlessly), plus an instant visual preview fallback when in Demo Mode.
     * Generated Image Card actions: **Download PNG**, **Regenerate**, **Copy Prompt**, and **"Open in Draw & Crop Editor"** (which loads the generated image directly into Part 2's Circle-to-Ask canvas for further annotation or localized questions).

2. DEEP IMAGE & SCREENSHOT ANALYZER:
   - Create a "Analyze Image / Screenshot" panel supporting drag-and-drop, file upload, clipboard paste (`Ctrl+V`), and camera snapshot preview.
   - Provide 4 specialized one-tap analysis modes:
     * **Mode 1 — Smart OCR & Translation**: Extracts all visible text from the image into clean copyable blocks and translates between Bengali and English.
     * **Mode 2 — App & Settings Troubleshooter**: Diagnoses error messages, permission dialogs, or phone settings screenshots and outputs numbered step-by-step fix instructions.
     * **Mode 3 — UI / Design Breakdown**: Analyzes color palette (with copyable HEX codes), typography, layout spacing, and step-by-step recreation instructions for design apps or code.
     * **Mode 4 — Scam & Security Check**: Inspects suspicious links, messages, or screenshots for phishing red flags and displays clear safety badges.
   - Include **Stop** and **Retry** buttons on every analysis response and save recent vision results in a collapsible history strip.
```
