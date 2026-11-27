const http = require("http");
const fs = require("fs");
const path = require("path");

const PORT = Number(process.env.PORT || 3000);
const INDEX_PATH = path.join(__dirname, "index.html");

const CITIES = {
  coimbatore: {
    id: "coimbatore",
    name: "Coimbatore",
    local: { ta: "கோயம்புத்தூர்", hi: "कोयंबटूर", en: "Coimbatore" },
    lat: 11.0168,
    lng: 76.9558,
    hub: { en: "Gandhipuram Bus Stand", ta: "காந்திபுரம் பேருந்து நிலையம்", hi: "गांधीपुरम बस स्टैंड" },
    safetyDay: 91,
    safetyNight: 80,
    stays: [
      { name: "Vadavalli Garden Homestay", area: "Vadavalli (Outskirts, 22m away)", outskirts: true, price: 950, baseline: 2400 },
      { name: "RS Puram Central Inn", area: "RS Puram City Center", outskirts: false, price: 2400, baseline: 2400 }
    ],
    stops: [
      {
        id: "marudhamalai",
        en: "Marudhamalai Murugan Temple",
        ta: "மருதமலை முருகன் கோவில்",
        hi: "मरुदमलाई मुरुगन मंदिर",
        busEn: "Bus 70 -> Marudhamalai Hills",
        busTa: "70 எண் பேருந்து • மருதமலை",
        busHi: "बस 70 -> मरुदमलाई",
        durationMin: 75, travelMin: 25, returnMin: 30, fee: 0, estCost: 120,
        dress: "Modest temple wear; footwear stand at steps",
        offbeat: 42, isOutdoor: true,
        indoorAlt: "Kasthuri Sreenivasan Art Gallery & Textile Museum",
        gem: "Climb the quiet morning stone steps and try hot millet sundal near the foothills."
      },
      {
        id: "gedee",
        en: "Gedee Car Museum",
        ta: "ஜிடி கார் அருங்காட்சியகம்",
        hi: "जीडी कार संग्रहालय",
        busEn: "Bus 1C -> Avinashi Road Lakshmi Mills",
        busTa: "1C பேருந்து • லட்சுமி மில்ஸ்",
        busHi: "बस 1C -> लक्ष्मी मिल्स",
        durationMin: 60, travelMin: 20, returnMin: 20, fee: 100, estCost: 150,
        dress: "Casual comfortable wear",
        offbeat: 68, isOutdoor: false,
        indoorAlt: "Gedee Car Museum (Already Indoor)",
        gem: "See rare Indian-engineered microcars and vintage Rolls-Royces in AC comfort."
      },
      {
        id: "annapoorna",
        en: "Annapoorna Filter Coffee & Tiffin",
        ta: "அன்னபூர்ணா பில்டர் காபி",
        hi: "अन्नपूर्णा फ़िल्टर कॉफ़ी",
        busEn: "Walk / Auto -> RS Puram East",
        busTa: "ஆட்டோ • ஆர்.எஸ். புரம்",
        busHi: "ऑटो -> आर.एस. पुरम",
        durationMin: 45, travelMin: 15, returnMin: 15, fee: 0, estCost: 180,
        dress: "Any casual attire",
        offbeat: 30, isOutdoor: false,
        indoorAlt: "Annapoorna Tiffin Hall (Indoor)",
        gem: "Order ghee roast + sambar vada + brass-tumbler filter coffee."
      }
    ]
  },
  kodaikanal: {
    id: "kodaikanal",
    name: "Kodaikanal",
    local: { ta: "கொடைக்கானல்", hi: "कोडाइकनाल", en: "Kodaikanal" },
    lat: 10.2381,
    lng: 77.4892,
    hub: { en: "Kodaikanal Bus Stand", ta: "கொடைக்கானல் பேருந்து நிலையம்", hi: "कोडाइकनाल बस स्टैंड" },
    safetyDay: 93,
    safetyNight: 84,
    stays: [
      { name: "Poombarai Terraced Cottage", area: "Poombarai Village (35m away)", outskirts: true, price: 1100, baseline: 3200 },
      { name: "Lakefront Boutique Hotel", area: "Kodai Lake Center", outskirts: false, price: 3200, baseline: 3200 }
    ],
    stops: [
      {
        id: "coakers",
        en: "Coaker's Walk Mist Ridge",
        ta: "கோக்கர்ஸ் வாக்",
        hi: "कोकर्स वॉक",
        busEn: "Share Van -> Coaker's Gate",
        busTa: "ஷேர் வேன் • கோக்கர்ஸ் வாக்",
        busHi: "शेयर वैन -> कोकर्स वॉक",
        durationMin: 60, travelMin: 15, returnMin: 15, fee: 30, estCost: 80,
        dress: "Light fleece jacket & grip shoes",
        offbeat: 35, isOutdoor: true,
        indoorAlt: "Kurinji Andavar Craft & Spices Gallery",
        gem: "Visit before 9:30 AM for clear valley views before clouds roll in."
      },
      {
        id: "poombarai",
        en: "Poombarai Garlic Terrace Village",
        ta: "பூம்பாறை கிராமம்",
        hi: "पूम्बारई गाँव",
        busEn: "TNSTC Hill Bus -> Poombarai",
        busTa: "அரசு பேருந்து • பூம்பாறை",
        busHi: "सरकारी बस -> पूम्बारई",
        durationMin: 90, travelMin: 35, returnMin: 35, fee: 0, estCost: 220,
        dress: "Warm layers; sun cap",
        offbeat: 86, isOutdoor: true,
        indoorAlt: "Kodai Homemade Chocolate Workshop",
        gem: "Offbeat terraced farming valley famous for GI-tagged hill garlic & quiet trails."
      }
    ]
  },
  madurai: {
    id: "madurai",
    name: "Madurai",
    local: { ta: "மதுரை", hi: "मदुरै", en: "Madurai" },
    lat: 9.9252,
    lng: 78.1198,
    hub: { en: "Madurai Junction / Periyar Stand", ta: "பெரியார் பேருந்து நிலையம்", hi: "पेरियार बस स्टैंड" },
    safetyDay: 90,
    safetyNight: 78,
    stays: [
      { name: "Thiruparankundram Heritage Stay", area: "Thiruparankundram (25m away)", outskirts: true, price: 850, baseline: 2200 },
      { name: "West Tower Residency", area: "Near Meenakshi Temple", outskirts: false, price: 2200, baseline: 2200 }
    ],
    stops: [
      {
        id: "meenakshi",
        en: "Meenakshi Amman Temple",
        ta: "மீனாட்சி அம்மன் கோவில்",
        hi: "मीनाक्षी अम्मन मंदिर",
        busEn: "City Bus -> Periyar / West Tower",
        busTa: "நகர பேருந்து • மீனாட்சி கோவில்",
        busHi: "सिटी बस -> मीनाक्षी मंदिर",
        durationMin: 90, travelMin: 15, returnMin: 15, fee: 0, estCost: 100,
        dress: "Strict modest wear (no shorts/sleeveless); phones restricted in sanctum",
        offbeat: 20, isOutdoor: false,
        indoorAlt: "Thousand Pillar Mandapam Art Museum (Indoor)",
        gem: "Explore the musical pillars and ceiling murals inside the Aayiram Kaal Mandapam."
      },
      {
        id: "jigarthanda",
        en: "Famous Jigarthanda & Vilakkuthoon Walk",
        ta: "மதுரை ஜிகர்தண்டா",
        hi: "मदुरै जिगरठंडा",
        busEn: "Auto -> Vilakkuthoon",
        busTa: "ஆட்டோ • விளக்குத்தூண்",
        busHi: "ऑटो -> विलक्कुथून",
        durationMin: 45, travelMin: 15, returnMin: 15, fee: 0, estCost: 120,
        dress: "Casual cotton wear",
        offbeat: 55, isOutdoor: false,
        indoorAlt: "Famous Jigarthanda Parlour (Indoor)",
        gem: "Try authentic almond-gum Jigarthanda and Sungudi cotton shops nearby."
      }
    ]
  }
};

function formatMin(m) {
  const norm = ((m % 1440) + 1440) % 1440;
  const h24 = Math.floor(norm / 60);
  const min = norm % 60;
  const ampm = h24 >= 12 ? "PM" : "AM";
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  return `${h12}:${String(min).padStart(2, "0")} ${ampm}`;
}

function planSafeItinerary({ cityId, startHour, returnHour, budgetInr, groupSize, trigger }) {
  const city = CITIES[cityId] || CITIES.coimbatore;
  const bufferMin = 45;
  const effectiveReturnMin = returnHour * 60 + (trigger === "BUS_DELAYED" ? 120 : 0);
  const safeDeadline = effectiveReturnMin - bufferMin;
  let cursor = startHour * 60;
  let totalSpend = 0;
  const scheduled = [];

  for (const raw of city.stops) {
    let s = { ...raw };
    if (trigger === "RAINING" && s.isOutdoor) {
      s.en = `${s.indoorAlt} (Rain-Safe)`;
      s.isOutdoor = false;
    }
    if (trigger === "TIRED") {
      s.durationMin = Math.max(30, Math.round(s.durationMin * 0.7));
    }
    if (trigger === "BUDGET_OVER" && s.fee > 0) continue;

    const arrival = cursor + s.travelMin;
    const departure = arrival + s.durationMin;
    const backAtHub = departure + s.returnMin;
    const stopCost = s.fee + s.estCost;

    if (backAtHub <= safeDeadline && totalSpend + stopCost <= budgetInr) {
      scheduled.push({
        ...s,
        startLabel: formatMin(arrival),
        endLabel: formatMin(departure),
        totalStopCost: stopCost
      });
      cursor = departure;
      totalSpend += stopCost;
    }
  }

  const outskirtsStay = city.stays.find((st) => st.outskirts);
  const staySavings = outskirtsStay ? outskirtsStay.baseline - outskirtsStay.price : 0;
  const vehicleTip = groupSize <= 2
    ? "Bike Taxi / TNSTC City Bus (lowest cost for 1-2 people)"
    : groupSize <= 4
      ? "Compact Shared Cab (best split for 3-4 people)"
      : "7-Seater / Tempo Traveller (cheapest per head for 5+ people)";

  return {
    city,
    leaveByLabel: formatMin(safeDeadline),
    mustReturnByLabel: formatMin(effectiveReturnMin),
    scheduled,
    totalSpend,
    staySavings,
    vehicleTip
  };
}

async function fetchWeather(lat, lng) {
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 3500);
    const url = `https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lng}&hourly=temperature_2m,precipitation_probability&forecast_days=1`;
    const res = await fetch(url, { signal: controller.signal });
    clearTimeout(timer);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    const times = data.hourly?.time || [];
    const temps = data.hourly?.temperature_2m || [];
    const rain = data.hourly?.precipitation_probability || [];
    return {
      source: "Open-Meteo Live Feed",
      hours: [9, 12, 15, 18].map((idx) => ({
        time: (times[idx] || "").split("T")[1] || `${idx}:00`,
        temp: Math.round(temps[idx] ?? 27),
        rain: rain[idx] ?? 15
      }))
    };
  } catch {
    return {
      source: "Offline Seeded Weather (Keyless Fallback)",
      hours: [
        { time: "09:00", temp: 25, rain: 10 },
        { time: "12:00", temp: 30, rain: 15 },
        { time: "15:00", temp: 31, rain: 25 },
        { time: "18:00", temp: 26, rain: 20 }
      ]
    };
  }
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://localhost:${PORT}`);

  if (url.pathname === "/api/status") {
    const mapsKeySet = Boolean(process.env.MAPS_API_KEY && !process.env.MAPS_API_KEY.startsWith("YOUR_"));
    const ytKeySet = Boolean(process.env.YOUTUBE_API_KEY && !process.env.YOUTUBE_API_KEY.startsWith("YOUR_"));
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({
      app: "TourMate AI",
      runtime: "Docker Standalone Prototype + Full Android Kotlin/Compose Project",
      keys: {
        MAPS_API_KEY: mapsKeySet ? "configured" : "key not set (using offline seeded routes & coordinates)",
        YOUTUBE_API_KEY: ytKeySet ? "configured" : "key not set (using curated food summaries)"
      }
    }));
    return;
  }

  if (url.pathname === "/api/plan") {
    const cityId = url.searchParams.get("city") || "coimbatore";
    const startHour = Number(url.searchParams.get("startHour") || 14);
    const returnHour = Number(url.searchParams.get("returnHour") || 20);
    const budgetInr = Number(url.searchParams.get("budget") || 1500);
    const groupSize = Number(url.searchParams.get("group") || 2);
    const trigger = url.searchParams.get("trigger") || "";
    const plan = planSafeItinerary({ cityId, startHour, returnHour, budgetInr, groupSize, trigger });
    const weather = await fetchWeather(plan.city.lat, plan.city.lng);
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({ ...plan, weather }));
    return;
  }

  fs.readFile(INDEX_PATH, "utf8", (err, html) => {
    if (err) {
      res.writeHead(500, { "Content-Type": "text/plain" });
      res.end("TourMate AI preview missing index.html");
      return;
    }
    res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
    res.end(html);
  });
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`TourMate AI listening on http://0.0.0.0:${PORT}`);
});
