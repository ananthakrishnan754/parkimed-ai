# ParkiMed — User Manual & Setup Guide

**Version 1.0 · Android 10+ (minSdk 29) · Works fully offline · Your data never leaves the phone**

---

## 1. What is ParkiMed?

ParkiMed is a helper app for people living with Parkinson's disease. You perform
tiny "movement checks" on your phone — a short voice sound, a finger-tapping
exercise, a spiral drawing, or a short walk — and the app tells you **how well
your Parkinson's medicine is working right now**, in plain language.

Everything runs **on your phone** (on-device AI). Your recordings and results
are stored only on your phone.

### The two big ideas behind every result

| Term you'll see | What it actually means |
|---|---|
| **"Medicine is working"** (small green tag: ON) | Your medicine is still active in your body and your movements look good |
| **"Medicine has worn off"** (small red tag: OFF) | The medicine's effect has faded and movement problems are showing |
| **Movement Score (0–5)** | How strong the movement problems are right now. 0 = none, 5 = severe |
| **Reading confidence (%)** | How sure the app is about this particular reading (depends on test quality) |

### Movement Score bands

| Score | Meaning |
|---|---|
| 0 – 1 | Very mild or no movement problems |
| 1 – 2.5 | Mild movement problems |
| 2.5 – 3.5 | Moderate movement problems |
| 3.5 – 5 | Noticeably high movement problems |

The **colored gauge** (semicircle with a needle) uses the same colors as traffic
lights: green = good, amber = pay attention, red = medicine likely worn off.

---

## 2. First-time setup (5 minutes)

1. **Install** the app (`ParkiMed-v1.0-student.apk`) and open it.
   If Android asks about "unknown sources", tap *Allow* — the app is not from
   the Play Store.
2. **Welcome screen**: fill in your **name** and **age** (required), and
   optionally your diagnosis year, medicine name, dose, and dose time.
   This helps the app talk to you personally and remind you about doses.
3. Tap **Continue** — that's it. You can change everything later in **Settings**
   (the ⚙ gear icon on the top-right of the home screen).

### Permissions the app asks for
- **Microphone** — for the Voice test
- **Camera** — for the pill-intake photo (Medication screen)
- **Notifications** — for the daily dose reminder

Nothing is recorded or sent anywhere without you starting a test.

---

## 3. The Home screen

- **"How your medicine is working" card** — your latest result in plain words:
  whether the medicine is working or worn off, the Movement Score with a gauge,
  when you last tested, and which test produced it.
- **Next scheduled dose card** — your medicine name, dose, and dose time from
  your profile.
- **Four test cards** — Voice, Spiral Drawing, Finger Tapping, Gait & Walk.
- **Bottom buttons** — Medication, Latest Result, History.
- **⚙ gear (top-right)** — Settings.

---

## 4. The four tests — how to do each one

### 🎤 Voice Test
1. Tap **Voice Test → Start Assessment**.
2. Hold the phone about 15 cm from your mouth.
3. Take a deep breath and say a steady **"AHHH…"** for 3 seconds.
4. You'll see a **waveform picture of your own recording** and a summary of
   what was measured (pitch, steadiness, voice clarity), then the result.

*Best done in a quiet room. If it says "Silent recording", speak louder.*

### ✏️ Spiral Drawing
1. A faint spiral template appears on a white canvas.
2. **Trace the spiral outline** with one finger. You may lift your finger and
   continue — all strokes are kept.
3. Tap **Analyze**. The app measures drawing size, stroke smoothness, and
   how well the shape stays controlled.

### 👆 Finger Tapping
1. Tap the big white area **with two fingers alternately** (index, then
   middle), as fast and regularly as you can, for 10 seconds (at least 8 taps).
2. Tap **Analyze**. A **rhythm chart** shows each tap as a bar —
   green bars are your pace, a **red bar** means a hesitation, and the blue
   line is your average.

### 🚶 Gait & Walk
1. Hold the phone in your hand (or pocket) and **walk in place or walk
   naturally** for 10 seconds.
2. The app analyzes stride rhythm and balance signals.

### Demo buttons (for practice/classrooms)
Each test has a **"Demo"** button that runs a **real research recording** from
an actual patient (clearly labelled). Use these to explore the app without
performing the test yourself. Results from demos are marked
"built-in demo data, not your own recording" everywhere they appear.

---

## 5. Understanding your result

Open any result (automatically after a test, or via **Latest Result**):

1. **Big card** — "Your medicine is working" (green) or
   "Your medicine has worn off" (red), the Movement Score, and a
   **confidence bar**.
2. **Score gauge + "What the model measured"** — a plain-language list of
   exactly what each test looks at, and a note that un-performed tests were
   automatically ignored.
3. **Modality bars** — green bar = signal leaning "medicine working",
   red bar = leaning "worn off", grey "n/a" = test not used in this run.
4. **"Why this result?"** — a detailed, friendly explanation written from the
   model's actual numbers: what the score means, why the app is confident,
   which test gave the clearest signal.
5. **AI Assistant box (blue)** — an even more detailed, personalised
   explanation (uses your name and dose time; see §7). Requires internet.
6. **Suggestions** — 3–4 practical next steps, e.g.:
   - "Your movement problems are noticeably high right now… call your doctor
     if it feels unusual."
   - "Do the same test 30–60 minutes after your next dose — it shows exactly
     how well the medicine helps you."
   - "This is your good window — testing regularly now builds your baseline."
7. **"How your scores changed" chart** — every past score on one line, so
   patterns over days are visible at a glance.

---

## 6. History & Trends

**History** lists every assessment as a card:
- a **green/red dot** for medicine working / worn off,
- date, time, and which test produced it,
- a small **score bar**, and the exact score.

Use this to show your **doctor the pattern** — especially scores before and
after your dose time.

---

## 7. The AI Assistant (detailed explanations)

The blue box on the Results screen is written by an AI (Google Gemini), but it
is **strictly locked to your assessment data**:

- It can **only** discuss this result, the 0–5 score, your recorded medicine
  and dose time, and safe everyday advice (rest, hydration, re-testing).
- It **cannot** diagnose, change doses, or wander off-topic — the app enforces
  this, and every reply must end with *"This is not medical advice — consult
  your clinician."*
- It only receives the **numbers** of your result and your profile text —
  never your voice recording or drawings.

**Setup**: the app ships with a working key already built in. To use your own,
open **Settings → AI Assistant**, paste a Gemini API key, and Save — your key
replaces the default. You can also switch the assistant off entirely.

If there's no internet (or the AI is unreachable), the app automatically falls
back to the built-in explanation — **the app never breaks because of this**.

---

## 8. Medication & Reminders

- **Reminder times** — add as many daily dose alarms as you need
  (**+ Add reminder time** → clock picker) and remove any of them (trash icon).
  Each one rings a daily notification, even when the app is closed.
- **Log pill intake (Open)** — the camera opens and waits for you to show your
  hand with the pill. When your **hand is detected** (on-device AI, no photo is
  saved or uploaded), "Confirm Taken" unlocks — tap it and the intake is
  logged with date and time.
- Your **week adherence** then appears in the header
  (e.g. "med 12 · 43% week" = 3 of 7 daily doses logged).
  *Note: the check verifies a hand at the intake moment — it does not identify
  the pill itself; identifying pills would require a custom-trained detector.*

---

## 9. Settings (⚙)

| Setting | What it does |
|---|---|
| Gemini explanations switch | Turn the AI narrative on/off |
| Gemini API key | Use your own AI key (overrides the built-in default) |
| Patient profile | Name, age, diagnosis year |
| Medication | Medicine name, dose, dose time (used in explanations & reminder) |

Everything is stored only on this device.

---

## 10. Privacy — where your data goes

- **All recordings, drawings, and results** stay in a local database on the phone.
- The **AI box sends only numbers** (score, confidence, state) plus your
  profile text — never audio, drawings, or sensor data.
- No account, no cloud, no tracking.

---

## 11. Troubleshooting

| Problem | What to do |
|---|---|
| "Silent recording — please retry" | Speak louder / get closer to the mic; check the quiet room |
| "Microphone permission required" | Settings → Apps → ParkiMed → Permissions → allow Microphone |
| "Too few taps — tap more (min 8)" | Keep tapping for the full 10 seconds |
| "Draw the spiral completely first" | Draw a longer continuous trace (at least one full turn) |
| AI box missing on a result | Toggle AI on in Settings; check internet; the offline explanation is always shown regardless |
| Score looks wrong after a noisy test | Do the test again in a quieter/steadier setting — confidence is usually low for bad inputs |
| Reminder didn't fire | Re-open Medication → Set; some phones "battery-optimize" alarms — disable battery optimization for ParkiMed |

---

## 12. Honest limitations (important for fair use)

- In the current model version, **motion and tapping heads are turned down**
  (they will sit near 50/50 on live tap/motion tests). The **demo** buttons use
  the fully trained paths — that's why demo results look sharp.
- Live voice → "medicine is working" results depend heavily on a clean, quiet
  "AHHH" recording.
- Photo-based pill verification is a stub (planned feature).
- **ParkiMed is a monitoring aid, not a medical device.** Always follow your
  doctor's prescription.

---

## 13. Setup guide for developers (building from source)

Requirements: JDK 17, Android SDK 35, Gradle 8.9 (system Gradle; no wrapper committed).

```bash
export ANDROID_HOME=/path/to/sdk
export JAVA_HOME=/path/to/jdk-17

# one-time: create ParkiMed-Android/local.properties (git-ignored)
echo "sdk.dir=$ANDROID_HOME" >> ParkiMed-Android/local.properties
echo "PARKIMED_AI_KEY=<your-gemini-key>" >> ParkiMed-Android/local.properties

gradle -p ParkiMed-Android :app:assembleDebug
adb install -r ParkiMed-Android/app/build/outputs/apk/debug/app-debug.apk
```

- The key from `local.properties` is injected into the APK as the
  **default** AI key (the repo never contains it).
- A key entered in the app's Settings always **overrides** the built-in one.
- The trained model ships inside the APK
  (`app/src/main/assets/parkimed_model.tflite`, 6 gated inputs:
  voice 39, motion 36, tap 20, spiral 15, visual 20, gait 24).

---

*ParkiMed v1.0 — built as an academic project. Always consult your clinician.*
