# TourMate AI — Hackathon Pitch Deck (Text Reference)

## Slide 1: Problem & Solution

**The Problem**
- Travelers across India—especially regional-language speakers, solo business travelers with layovers, students, and families—struggle to turn short windows (1–6 hours) or tight budgets into safe, stress-free trips.
- Existing travel apps are text-heavy, English-only, miss regional bus-board scripts, ignore strict return deadlines (causing missed night buses/trains), and skip hyper-local safety, dress-code, and budget-stay guidance.

**Our Solution: TourMate AI**
- A **voice-first, multilingual AI travel companion** (Tamil, Hindi, English, Telugu, Malayalam, Kannada) that works hands-free via speech or natural conversation.
- **Return-Time Safety Guard ("Free Time Mode")**: Never schedules a stop that risks missing a bus, train, or meeting—enforcing a configurable return buffer and live leave-by countdowns.
- **Bilingual Dual-Script Bus & Driver Cards**: Displays every stop and route in the user's language alongside the local script plus a full-screen **"Show to Driver / Conductor"** card.
- **Budget & Crowd Optimizer**: Suggests outskirts stays with exact ₹ savings, compares transport mixes by group size, and balances crowd demand via Firestore counters.

---

## Slide 2: Who It Is For & Market Size

**Primary User Segments**
1. **Short-Layover & Business Travelers**: Professionals with 2–6 hour gaps between meetings and night buses/trains in Tier-1/Tier-2 cities (e.g., Coimbatore, Madurai).
2. **Budget Students, Families & Weekend Explorers**: Groups looking for 1–3 day trips with fair expense splitting (UPI/GPay) and outskirts stay savings.
3. **Regional-Language & Senior Travelers**: Users who prefer speaking in Tamil, Hindi, Telugu, Malayalam, or Kannada and need clear local-script bus boards, large-text accessibility, and safety/SOS tools.

**Addressable Market (India)**
- **2.5+ billion** domestic tourist visits annually across India (Ministry of Tourism).
- **650M+ smartphone users** in India, with the majority of next-wave travelers preferring regional Indian languages and voice-first interfaces.
- Initial beachhead: **Tamil Nadu & South India bus/rail corridor** (15M+ monthly intercity bus and rail passengers across Coimbatore, Madurai, Kodaikanal, Chennai, and Bengaluru routes).

---

## Slide 3: Dependencies & What Happens If They Get Costly or Stop Working

**Core Dependencies**
- **AI & Voice**: Firebase AI Logic (`gemini-3.8-flash` primary + `gemini-3.5-flash-lite` fast fallback), Android on-device `SpeechRecognizer` & `TextToSpeech` (zero per-call cost).
- **On-Device Vision & Translation**: Google ML Kit OCR, Language ID, and Offline Translation models (zero cloud cost once cached on device).
- **Live Data & Maps**: Open-Meteo API (free, keyless hourly weather), Google Maps/Places/Routes APIs, YouTube Data API v3.
- **Backend & Storage**: Cloud Firestore + Firebase Auth (Google Sign-In via Credential Manager) + Room SQLite offline cache.

**Resilience When Services Get Costly or Fail**
1. **Model Overload / Cost Control**: Automatic retry + fallback from `gemini-3.8-flash` to lower-cost `gemini-3.5-flash-lite`; short spoken prompts + structured JSON caps keep token usage minimal.
2. **Total AI / Network Outage**: Deterministic Kotlin/Node scheduling engines (`ReturnTimeSafetyEngine`, `BudgetOptimizerEngine`, `BilingualScriptEngine`) generate safe time-bounded itineraries, bus boards, and outskirts savings offline from Room + seeded city intelligence.
3. **Paid Maps/YouTube Quota Limits**: Keyless Open-Meteo handles live weather; missing or rate-limited Maps/YouTube keys gracefully switch to local GPS coordinates, curated food ratings, and offline phrasebooks without crashing.

---

## Slide 4: Launch & Growth Plan

**Phase 1 — Campus & Intercity Corridor Pilot (Weeks 1–4)**
- Launch among college travel clubs and daily intercity commuters on the **Coimbatore – Pollachi – Kodaikanal – Madurai** bus/rail corridor.
- Partner with verified homestays in outskirts (e.g., Vadavalli, Poombarai, Thiruparankundram) to list eco-local badges and crowd-balanced availability.

**Phase 2 — Regional Language & Creator Loop (Months 2–4)**
- Add hyper-local Tamil/Hindi/Malayalam travel creators' food reviews and shareable **"Trip Recap + Group Split"** links on WhatsApp to drive organic peer referrals.
- Enable QR codes at major bus stands (Gandhipuram, Periyar) for instant 2-hour Free Time layover itineraries.

**Phase 3 — Sustainable Monetization (Months 5+)**
- Zero-commission UPI group settlements stay free for retention.
- Affiliate referrals for TNSTC/RedBus/IRCTC, outskirts eco-homestays, and local two-wheeler rentals; curated cultural & offbeat experience bookings.
