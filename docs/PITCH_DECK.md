# TourMate AI — Hackathon Pitch Deck (Text Reference)

## Slide 1: Problem & Solution

**The Problem**
- Travelers across India—especially regional-language speakers, solo business travelers with layovers, students, and families—struggle to turn short windows (1–6 hours) or tight budgets into safe, stress-free trips.
- Existing travel apps require login walls, are text-heavy and English-only, miss regional bus-board scripts, ignore strict return deadlines (risking missed night buses/trains), and skip local safety and budget-stay guidance.

**Our Solution: TourMate AI**
- **Instant Access, No Login or Secret Key Required**: Opens directly into the voice-first travel companion; optional Google Sign-In is only used for cloud backup and shared group trips.
- **Two-Stage Multilingual Travel Intake & Planner**: Cleans noisy voice transcripts and regional code-switching (Tamil, Tanglish, Hindi, Hinglish, English), asks only 1–2 short spoken questions at a time, confirms once, outputs clean 15-field JSON, and builds a zero-backtracking, budget-first itinerary.
- **Return-Time Safety Guard ("Free Time Mode")**: Guarantees stops finish before bus, train, or meeting deadlines with configurable return buffers and live leave-by nudges.
- **Bilingual Dual-Script Cards & Budget Optimizer**: Shows every stop and bus board in the user's language plus local script ("Show to Driver"), calculates outskirts stay savings, and matches transport by group size.

---

## Slide 2: Who It Is For & Market Size

**Primary User Segments**
1. **Short-Layover & Business Travelers**: Professionals with 2–6 hour gaps between meetings and night buses/trains in Tier-1/Tier-2 transit hubs (e.g., Coimbatore, Madurai, Chennai).
2. **Budget Students, Youth & Families**: Groups planning 1–3 day trips seeking zero-backtracking routes, public transit/annadhanam recommendations, outskirts stays, and UPI bill splitting.
3. **Regional-Language & Senior Travelers**: Users who speak Tamil, Hindi, Telugu, Malayalam, or Kannada and need voice-first intake, dual-script bus boards, large-text accessibility, and 1-tap SOS tools.

**Addressable Market (India)**
- **2.5+ billion** domestic tourist visits annually across India (Ministry of Tourism).
- **650M+ smartphone users** in India, with the majority of next-wave internet travelers preferring regional Indian languages and voice-first interfaces over English forms.
- **Initial Beachhead**: Tamil Nadu & South India intercity bus/rail corridor (Coimbatore, Madurai, Kodaikanal, Chennai, Bengaluru) serving **15M+ monthly** intercity transit passengers.

---

## Slide 3: Dependencies & Cost / Outage Resilience

**Core Dependencies**
- **Voice Input & Output**: On-device Android `SpeechRecognizer` and `TextToSpeech` (zero per-call API cost; supports Tamil, Hindi, Telugu, Malayalam, Kannada, English).
- **AI Intake & Route Intelligence**: Firebase AI Logic (`gemini-3.8-flash` primary + `gemini-3.5-flash-lite` automatic fallback) secured via App Check—works with zero manual API keys.
- **On-Device Vision & Translation**: Google ML Kit Text Recognition OCR, Language ID, and Offline Translation models (zero cloud cost once downloaded).
- **Weather, Maps & Storage**: Keyless Open-Meteo hourly weather API, Room SQLite offline cache, Cloud Firestore (for optional signed-in sync/groups), plus optional Google Maps/Places/Routes and YouTube Data API v3.

**What Happens If Services Get Costly or Stop Working**
1. **AI Model Spike or Cost Pressure**: Automatic retry and failover from `gemini-3.8-flash` to lower-cost `gemini-3.5-flash-lite`. Stage 1 intake enforces `< 25`-word spoken prompts and compact 15-field JSON to minimize token spend.
2. **Full Cloud AI or Network Outage**: Deterministic on-device Kotlin engines (`ReturnTimeSafetyEngine`, `BudgetOptimizerEngine`, `BilingualScriptEngine`) generate safe time-bounded itineraries, bus boards, and outskirts savings offline from Room + seeded city data.
3. **Optional Maps/YouTube Quota Exhausted or Key Unset**: App starts cleanly without secret keys using keyless Open-Meteo weather, GPS coordinates, curated food guides, and offline bilingual phrasebooks.

---

## Slide 4: Launch & Growth Plan

**Phase 1 — Intercity Corridor & Campus Pilot (Weeks 1–4)**
- Seed adoption with college travel clubs and daily commuters along the **Coimbatore – Pollachi – Kodaikanal – Madurai** bus and rail corridor.
- Partner with verified budget lodges and outskirts homestays (Vadavalli, Poombarai, Thiruparankundram) to surface transparent savings and crowd-capacity alerts.

**Phase 2 — Transit Hub QR & WhatsApp Viral Loops (Months 2–4)**
- Place "Got 2–6 Hours Before Your Bus?" QR standees at major bus stands (Gandhipuram, Periyar, CMBT) for instant voice-guided Free Time Gap itineraries.
- Enable shareable WhatsApp **"Trip Intake + Itinerary & UPI Split"** summaries so group members join and adopt the app organically.

**Phase 3 — Sustainable Monetization (Months 5+)**
- Keep core multilingual voice intake, offline safety tools, and UPI expense splitting 100% free for daily retention.
- Generate revenue via zero-markup affiliate bookings (TNSTC/RedBus/IRCTC, budget outskirts stays, two-wheeler rentals) and curated local cultural experiences.
