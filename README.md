# TourMate AI

A voice-first, multilingual Indian travel companion built with **Kotlin**, **Jetpack Compose**, **Material 3 Dynamic Color**, **Firebase AI Logic**, **Cloud Firestore**, **Room**, **ML Kit**, **CameraX**, and **Google Maps Compose** — plus a one-command **Docker** interactive prototype on port `3000` that starts with zero secret keys or `.env` file.

---

## 1. Quick Start with Docker (One Command, No Keys Required)

Evaluators can launch and test the **TourMate AI** interactive web prototype immediately without Android Studio, `.env`, or API keys:

```bash
docker compose up --build
```

Then open **http://localhost:3000** in your browser.
- Starts with **zero secret keys** and **no `.env` file** required.
- Uses keyless live **Open-Meteo** weather (with automatic offline fallback) and displays `"key not set (using offline seeded routes & coordinates)"` when optional Maps/YouTube keys are absent.
- Supports Tamil / English / Hindi switching, Free Time gap-filler scheduling with a 45-minute return-buffer guard, instant re-planning (`I'm tired`, `It started raining`, `Budget is over`, `Bus delayed 2 hours`), bilingual **Show to Driver** cards, budget/outskirts stay savings, and offline SOS helplines.

---

## 2. Full Android App Architecture (`app/src/main/java/com/example/`)

- **Voice-First Companion (`VoiceChatScreen`)**: Continuous speech recognition (`SpeechRecognizer`) + TTS playback (`TextToSpeech`) with barge-in interruption, automatic model fallback (`gemini-3.8-flash` -> `gemini-3.5-flash-lite`), structured JSON schemas, and 10 travel-planning function tools.
- **Multilingual Dual-Script UI (`BilingualScriptEngine`)**: Priority support for Tamil, English, and Hindi (plus Telugu, Malayalam, Kannada). Every stop and bus board renders side-by-side scripts + a full-screen **Show to Driver / Conductor** card.
- **Return-Time Safety Guard & Free Time Mode (`ReturnTimeSafetyEngine`)**: Plans 1-hour layovers up to 3+ day trips while strictly enforcing bus/train/flight departure buffers, live leave-by countdowns, WorkManager reminders, and instant re-planning.
- **Budget & Transport Optimizer (`BudgetOptimizerEngine`)**: Outskirts vs. city-center stay savings, group-size vehicle optimization (bike taxi/bus, cab, or 7-seater/Tempo Traveller), and crowd-capacity balancing counters in Firestore (`placeCapacity`).
- **Live Weather, Alerts & Safety SOS**: Open-Meteo hourly forecast, flood/festival/crowd alerts with `lastUpdated` timestamps, day/night safety scores, women-safety/night tips, FusedLocation SOS live sharing, and offline Room emergency helplines.
- **Local Food & Camera OCR Translator**: Google Places ratings + YouTube review video translation/summarization, CameraX + ML Kit OCR & offline translation, plus an offline bilingual phrasebook.
- **Group Trips, UPI Split, Calendar, Journal & Widget**: Shared group voting, expense splitting with UPI / Google Pay intent handoff, Google Calendar export, Zero-Permission Android Photo Picker journal, smart packing checklist, and a home-screen `TourMateWidgetReceiver`.

---

## 3. Environment Variables & Android Setup

- `.env.example` contains placeholder variables (`MAPS_API_KEY`, `YOUTUBE_API_KEY`).
- The app **starts and compiles cleanly without a `.env` file** using seeded intelligence for Coimbatore, Kodaikanal, and Madurai plus keyless Open-Meteo weather.
- Optional Android build & test commands:
  ```bash
  gradle :app:assembleDebug
  gradle :app:testDebugUnitTest --tests "com.example.TourMateDomainTest" --tests "com.example.ExampleUnitTest"
  ```
- Firestore emulator security rules tests:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```

---

## 4. Hackathon Submission Files

- **Docker Setup**: `docker-compose.yml`, `Dockerfile`, `docker-preview/server.js`, `docker-preview/index.html`
- **Pitch Deck (PDF & Text)**: `docs/TourMate_AI_Pitch_Deck.pdf` and `docs/PITCH_DECK.md`
- **Demo Video Script (<= 3 min)**: `docs/DEMO_SCRIPT.md`
