# Part 2: ৫ ধরনের ফ্লোটিং উইন্ডো সিস্টেম, লাইভ এজেন্ট ওভারলে এবং Circle-to-Ask (স্ক্রিন ড্রইং ও ক্রপ)

এই ফাইলে **Part 1**-এর ওপর ভিত্তি করে জেমিনির মতো সব ধরনের **ফ্লোটিং উইন্ডো সিস্টেম (৫টি মোড)**, **রিয়েল-টাইম লাইভ ওভারলে**, এবং স্ক্রিনের যেকোনো জায়গায় আঙুল বা মাউস দিয়ে দাগ কেটে/সার্কেল করে ক্রপ করার **Circle-to-Ask** সিস্টেমের পূর্ণাঙ্গ বিবরণ এবং মেগা-প্রম্পট দেওয়া হলো।

---

## ১. ৫ ধরনের ফ্লোটিং উইন্ডো সিস্টেম (Floating Window Architecture)

ব্যক্তিগত অ্যাসিস্ট্যান্ট যাতে অন্য অ্যাপ ব্যবহারের সময়ও হাতের নাগালে থাকে, সেজন্য ৫টি সুইচযোগ্য ফ্লোটিং মোড তৈরি করা হবে:

1. **মোড ১ — Floating Edge Pill (সাইড এজ পিল):**
   - স্ক্রিনের ডান বা বাম কিনারায় ভাসমান একটি ছোট, ড্র্যাগযোগ্য ক্যাপসুল পিল—যেখানে মাইক আইকন ও কুইক-আস্ক বাটন থাকবে। ট্যাপ করলেই বড় ওভারলে খুলে যাবে।
2. **মোড ২ — Floating Live Voice Orb Overlay (লাইভ ভয়েস অর্ব ওভারলে):**
   - নিচের দিকে ভাসমান প্রিমিয়াম ৩ডি গ্লাস কার্ড—যাতে থাকবে অ্যানিমেটেড ভয়েস ওয়েভ, লাইভ বাংলা-ইংরেজি ক্যাপশন, **Mic Mute**, **Screen Share**, **Circle-to-Ask**, **Keyboard Input**, এবং লাল রঙের **End Live** বাটন।
3. **মোড ৩ — Picture-in-Picture (PiP) Mini Assistant Card:**
   - ছোট ভাসমান কার্ড যেখানে চলমান ম্যাপস নেভিগেশন নির্দেশনা, টাইমার, বা লাইভ উত্তরের সারসংক্ষেপ দেখা যাবে এবং স্ক্রিনের যেকোনো কোণায় সরানো যাবে।
4. **মোড ৪ — Floating Quick-Action Dock / Radial Menu:**
   - এক ট্যাপে খুলে যাওয়া ফ্লোটিং শর্টকাট ডক—যাতে সরাসরি **Torch (লাইট)**, **Maps Navigation**, **Sound Fix**, **Screen Crop**, এবং **Quick Note** বাটন থাকবে।
5. **মোড ৫ — Screen-Edge Border Light Overlay:**
   - পুরো স্ক্রিনের চারপাশে টাচ-পাস-থ্রু বর্ডার লাইট যা Live এবং Screen Share অবস্থার সাথে স্বয়ংক্রিয়ভাবে সিঙ্ক থাকবে।

---

## ২. স্ক্রিনে ড্রইং ও ক্রপ করে জায়গা নির্ধারণ (Circle-to-Ask) ওয়ার্কফ্লো

1. **স্ক্রিন ক্যাপচার বা ছবি লোড:** ব্যবহারকারী চলমান স্ক্রিন ক্যাপচার করতে পারবেন, গ্যালারি থেকে স্ক্রিনশট আপলোড করতে পারবেন, অথবা বিল্ট-ইন স্যাম্পল ফোন স্ক্রিন (যেমন PixelLab, Flow, YouTube, Settings অ্যাপ ড্রয়ার) লোড করতে পারবেন।
2. **ইন্টারঅ্যাক্টিভ ড্রইং ক্যানভাস (Lasso / Circle / Box):** ছবির ওপর উজ্জ্বল নিয়নের মতো রেখায় বৃত্ত আঁকা, ফ্রি-হ্যান্ড ল্যাসো বা চারকোনা বক্স আঁকার সুবিধা থাকবে (সাথে **Undo**, **Clear**, এবং ব্রাশের রঙ বদলানোর বাটন)।
3. **অটো-ক্রপ ও বাউন্ডিং বক্স (`x, y, width, height`):** দাগ আঁকা শেষ হলেই সিস্টেম স্বয়ংক্রিয়ভাবে সেই নির্দিষ্ট অংশটুকু ক্রপ করে একটি প্রিভিউ থাম্বনেইল দেখাবে।
4. **কুইক প্রম্পট চিপস:** ক্রপ করা ছবির নিচে বাংলা ও ইংরেজি কুইক চিপস থাকবে—যেমন: *"এটা কী?"*, *"এটা কীভাবে ঠিক করব?"*, *"বাংলায় অনুবাদ করো"*, *"এর ডিজাইন স্টেপ বলো"*—যেগুলোতে ট্যাপ করলেই ক্রপ করা অংশ + মূল স্ক্রিনশট এআই-এর কাছে চলে যাবে।

---

## ৩. Google AI Studio-তে বসানোর জন্য Part 2 মেগা-প্রম্পট (কপি-পেস্ট রেডি)

```text
Now expand the "Personal Gemini 3D" app with Part 2: Complete 5-Mode Floating Window System, Live Assistant Overlay, and Interactive Screen Drawing & Crop (Circle-to-Ask) Engine.

1. 5 SWITCHABLE & DRAGGABLE FLOATING WINDOW MODES (Inside "Live & Overlay" Tab + Global Floating Toggle):
   - Build a Floating Mode Switcher allowing me to activate and preview all 5 floating assistant styles anywhere in the app:
     * Mode A — **Floating Edge Pill**: A sleek, draggable side-docked capsule pill with a glowing Gemini spark icon and one-tap mic trigger.
     * Mode B — **Floating Live Voice Orb Card**: A spacious bottom-floating 3D glass overlay featuring the reactive voice orb, real-time bilingual captions (বাংলা & English), audio waveform visualizer, Mic Mute toggle, Screen Share toggle, Circle-to-Ask button, Keyboard input drawer, and a distinct Red End Session button.
     * Mode C — **Picture-in-Picture (PiP) Mini Card**: A compact, draggable floating window displaying ongoing task status (e.g., active navigation step, timer, or summarized answer) while interacting with other tabs.
     * Mode D — **Floating Quick-Action Dock**: An expandable floating tool dock with instant one-tap icons for Flashlight, Maps Route, Sound Fix, Screen Draw/Crop, and Quick Note.
     * Mode E — **Full-Viewport Border Light Sync**: Automatically activates the continuous breathing Border Light when Live Overlay is active, and triggers the 3-second Border Light pulse whenever Screen Share is toggled ON.

2. INTERACTIVE SCREEN DRAWING & REGION CROPPER (CIRCLE-TO-ASK):
   - Build a full-featured visual annotation canvas inside the "Live & Overlay" and "Vision & Draw" workspaces:
     * **Source Options**: (1) Capture current live app viewport, (2) Upload any phone screenshot/photo, or (3) Load interactive sample phone screens (e.g., Android App Drawer with PixelLab, Flow, Maps, Settings; or a Chat/Error screen).
     * **HTML5 Canvas Drawing Tools**: Let me draw a glowing Gemini-gradient circle, freehand lasso, or rectangle box directly over any UI element or icon. Include **Undo**, **Clear Canvas**, **Brush Mode (Circle/Lasso vs. Box)**, and **Glow Color** controls.
     * **Automatic Bounding-Box Cropping**: Upon pointer release, compute the exact bounding box (`x, y, width, height`), extract the cropped region onto an offscreen canvas, and display a crisp "Cropped Selection Preview" card with pixel dimensions.
     * **Contextual Action Chips**: Attach one-tap bilingual prompt chips below the cropped preview ("এটা কী? (What is this?)", "সমস্যা সমাধান করো (Fix this)", "বাংলায় অনুবাদ (Translate)", "ডিজাইন গাইড (How to make this)") that send both the cropped image and full context to the Gemini assistant and render a rich explanation card.
```
