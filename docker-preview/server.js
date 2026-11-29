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
      { name: "Vadavalli Garden Homestay", area: "Vadavalli (Outskirts, 22m away)", outskirts: true, price: 950, baseline: 2400, lat: 11.0281, lng: 76.8986 },
      { name: "RS Puram Central Inn", area: "RS Puram City Center", outskirts: false, price: 2400, baseline: 2400, lat: 11.0089, lng: 76.9503 }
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
        offbeat: 42, safety: 94, isOutdoor: true, lat: 11.0467, lng: 76.8515,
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
        offbeat: 68, safety: 96, isOutdoor: false, lat: 11.0085, lng: 76.9794,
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
        offbeat: 30, safety: 95, isOutdoor: false, lat: 11.0012, lng: 76.9748,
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
      { name: "Poombarai Terraced Cottage", area: "Poombarai Village (35m away)", outskirts: true, price: 1100, baseline: 3200, lat: 10.2535, lng: 77.4036 },
      { name: "Lakefront Boutique Hotel", area: "Kodai Lake Center", outskirts: false, price: 3200, baseline: 3200, lat: 10.2345, lng: 77.4852 }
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
        offbeat: 35, safety: 92, isOutdoor: true, lat: 10.2313, lng: 77.4912,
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
        offbeat: 86, safety: 90, isOutdoor: true, lat: 10.2528, lng: 77.4041,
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
      { name: "Thiruparankundram Heritage Stay", area: "Thiruparankundram (25m away)", outskirts: true, price: 850, baseline: 2200, lat: 9.8825, lng: 78.0717 },
      { name: "West Tower Residency", area: "Near Meenakshi Temple", outskirts: false, price: 2200, baseline: 2200, lat: 9.9195, lng: 78.1165 }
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
        offbeat: 20, safety: 93, isOutdoor: false, lat: 9.9195, lng: 78.1193,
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
        offbeat: 55, safety: 91, isOutdoor: false, lat: 9.9173, lng: 78.1246,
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

function normalizeTier(tier) {
  const t = String(tier || "backpacker").toLowerCase();
  if (t === "standard" || t === "comfort") return t;
  return "backpacker";
}

function buildFareComparison({ destination = "Destination", distanceKm = 180, groupSize = 2, tier = "backpacker" }) {
  const activeTier = normalizeTier(tier);
  const safeKm = Math.max(15, Math.min(1200, Number(distanceKm) || 180));
  const safeGroup = Math.max(1, Number(groupSize) || 1);
  const roundKm = safeKm * 2;

  const busMult = activeTier === "comfort" ? 2.1 : activeTier === "standard" ? 1.55 : 1.15;
  const trainMult = activeTier === "comfort" ? 1.85 : activeTier === "standard" ? 1.1 : 0.75;
  const busHead = Math.max(35, Math.round(safeKm * busMult)) * 2;
  const trainHead = Math.max(30, Math.round(safeKm * trainMult)) * 2;
  const autoTotal = Math.max(140, Math.min(950, Math.min(safeKm, 40) * 24));
  const cabTotal = roundKm * (activeTier === "comfort" ? 16 : 14) + 350;
  const tempoTotal = roundKm * 21 + 500;
  const cabHead = Math.round((safeGroup <= 4 ? cabTotal : tempoTotal) / safeGroup);
  const savedVsCab = Math.max(120, cabHead - busHead);

  return [
    {
      mode: activeTier === "comfort" ? "Volvo / AC Sleeper Coach" : activeTier === "standard" ? "SETC Semi-Sleeper / AC Bus" : "TNSTC / SETC Express Bus",
      perPerson: busHead,
      groupTotal: busHead * safeGroup,
      duration: `${Math.max(1, Math.round(safeKm / 42))}h each way`,
      note: `Cheapest reliable road option to ${destination} Main Bus Stand`,
      bestBudget: true,
      tierPick: activeTier === "backpacker",
      whyPicked: {
        summary: `Highest-frequency public bus route directly into ${destination} central hub.`,
        tradeOff: `Saves ~Rs.${savedVsCab}/person vs Private Cab for ~40m extra boarding & stop time.`,
        comfort: activeTier === "comfort" ? "8/10 • AC reclining seats" : "6/10 • Express push-back seating",
        nightSafety: 84
      }
    },
    {
      mode: activeTier === "comfort" ? "Vande Bharat / AC Chair Car" : activeTier === "standard" ? "Express Train (CC / Sleeper)" : "Express Train (2S / Passenger)",
      perPerson: trainHead,
      groupTotal: trainHead * safeGroup,
      duration: `${Math.max(1, Math.round(safeKm / 50))}h each way`,
      note: "Lowest per-head rail fare; avoids highway congestion",
      bestBudget: false,
      tierPick: activeTier === "standard",
      whyPicked: {
        summary: "Predictable railway schedule protects your return cutoff without highway traffic.",
        tradeOff: `Saves ~Rs.${Math.max(150, cabHead - trainHead)}/person vs Cab and ~20m faster than highway bus.`,
        comfort: activeTier === "comfort" ? "9/10 • AC Chair Car" : "7/10 • Reserved rail seating + restrooms",
        nightSafety: 89
      }
    },
    {
      mode: "Share-Auto / Town Bus Hop",
      perPerson: Math.max(40, Math.round(autoTotal / Math.min(3, safeGroup))),
      groupTotal: autoTotal,
      duration: "Local hub sightseeing",
      note: "Best for local temple/market hops under 25 km",
      bestBudget: false,
      tierPick: false,
      whyPicked: {
        summary: "Avoids waiting charges of hiring a full-day cab for short city loops.",
        tradeOff: "Saves ~Rs.450 vs cab idle fees for ~15m extra wait between local stops.",
        comfort: "6/10 • Open-air local hop",
        nightSafety: 76
      }
    },
    {
      mode: safeGroup <= 4 ? "Private Sedan Cab (4-Seater)" : "Tempo Traveller (7+ Seater)",
      perPerson: cabHead,
      groupTotal: safeGroup <= 4 ? cabTotal : tempoTotal,
      duration: `${Math.max(1, Math.round(safeKm / 55))}h door-to-door`,
      note: `~Rs.${safeGroup <= 4 ? (activeTier === "comfort" ? 16 : 14) : 21}/km round-trip + driver bata; fastest comfort pick`,
      bestBudget: false,
      tierPick: activeTier === "comfort",
      whyPicked: {
        summary: "Door-to-door chauffeur pickup removes bus stand transfers & luggage hassle.",
        tradeOff: `Costs Rs.${savedVsCab}/person more than bus, saving ~45-60m round-trip transfer time.`,
        comfort: "9/10 • Private AC cabin + boot space",
        nightSafety: 92
      }
    }
  ];
}

function buildRoomRents({ city, destination, stayPlan = "", tier = "backpacker" }) {
  const activeTier = normalizeTier(tier);
  const stays = city?.stays || [];
  const outskirts = stays.find((s) => s.outskirts);
  const center = stays.find((s) => !s.outskirts);
  const outRent = outskirts?.price || 950;
  const centerRent = center?.price || 2400;
  const name = city?.name || destination || "Destination";
  const isDayTrip = /no stay|day/i.test(stayPlan);

  return {
    dayTripNote: isDayTrip ? "Day trip confirmed (Rs.0 overnight stay needed). Optional room rates nearby if you extend:" : null,
    tiers: [
      {
        tier: "Budget Dormitory / Railway Retiring Room",
        area: `Near ${name} Railway Jn / Main Bus Stand`,
        rentPerNight: 450,
        savings: Math.max(0, centerRent - 450),
        note: "Clean single bed & locker for solo or transit travelers",
        bestValue: false,
        tierPick: activeTier === "backpacker",
        whyPicked: {
          summary: "Lowest overnight spend right beside early-morning transit departures.",
          tradeOff: `Saves Rs.${Math.max(0, centerRent - 450)}/night vs center hotel; shared dorm washroom.`,
          comfort: "5/10 • Bunk + locker",
          nightSafety: 80
        }
      },
      {
        tier: outskirts?.name || `${name} Outskirts Homestay`,
        area: outskirts?.area || "Quiet Outskirts (~20 min by town bus)",
        rentPerNight: outRent,
        savings: Math.max(0, centerRent - outRent),
        note: "Private room with 50%+ savings vs city center",
        bestValue: true,
        tierPick: activeTier === "backpacker" || activeTier === "standard",
        whyPicked: {
          summary: "Highest value private room vetted with local hosts away from crowded center rates.",
          tradeOff: `Saves Rs.${Math.max(0, centerRent - outRent)}/night for a ~25m bus commute to landmarks.`,
          comfort: "8/10 • Quiet private room + local food",
          nightSafety: 87
        }
      },
      {
        tier: "Standard Budget Lodge (Non-AC / AC)",
        area: `${name} Transit Corridor`,
        rentPerNight: 1350,
        savings: Math.max(0, centerRent - 1350),
        note: "Walkable to bus stand, family-friendly private room",
        bestValue: false,
        tierPick: activeTier === "standard",
        whyPicked: {
          summary: "Balanced private double room within 5 minutes walk of main restaurants & autos.",
          tradeOff: `Saves Rs.${Math.max(0, centerRent - 1350)}/night vs boutique center with zero outskirts travel.`,
          comfort: "7/10 • Private double + 24h reception",
          nightSafety: 86
        }
      },
      {
        tier: center?.name || `${name} Center Boutique Hotel`,
        area: center?.area || "City Center",
        rentPerNight: centerRent,
        savings: 0,
        note: "Walking distance to main landmarks",
        bestValue: false,
        tierPick: activeTier === "comfort",
        whyPicked: {
          summary: "Well-lit central hub steps from top sights, pharmacies & late-night dining.",
          tradeOff: `Costs Rs.${Math.max(0, centerRent - outRent)}/night extra to save ~50m daily commute time.`,
          comfort: "9/10 • Central AC room + lift + room service",
          nightSafety: 93
        }
      }
    ]
  };
}

function buildPackingList({ city, destination, duration = "", transportMode = "bus", rainLikely = false }) {
  const dest = (city?.name || destination || "Destination").toLowerCase();
  const mode = String(transportMode || "").toLowerCase();
  const isHills = dest.includes("kodai") || dest.includes("ooty") || dest.includes("munnar");
  const isTempleCity = dest.includes("madurai") || dest.includes("vadalur") || dest.includes("rameswaram");
  const isMultiDay = /([2-9]|\d{2,})\s*day/i.test(duration);

  const items = [
    { id: "id", label: "Govt ID & Digital Bus/Train Ticket", reason: "Needed for check-in & TNSTC/IRCTC boarding" },
    { id: "power", label: "10,000mAh Power Bank & USB Cable", reason: "Keeps offline survival card & maps alive" },
    { id: "cash", label: "Small Rs.50/100 Notes + UPI", reason: "Bus conductors & tea stalls prefer small change" }
  ];

  if (isHills || rainLikely) {
    items.push({ id: "fleece", label: "Warm Fleece Jacket & Foldable Rain Poncho", reason: "Evening mist drops temperatures & brings drizzle" });
  } else {
    items.push({ id: "sun", label: "Light Cotton Scarf, Hat & Sunscreen", reason: "Protects from midday plains sun" });
  }

  if (isTempleCity) {
    items.push({ id: "modest", label: "Modest Temple Wear & Extra Socks", reason: "Traditional dress code & warm stone courtyards" });
  }

  if (mode.includes("two") || mode.includes("bike")) {
    items.push({ id: "rider", label: "Driving Licence, UV Sleeves & Sunglasses", reason: "Safe open-road two-wheeler sightseeing" });
  } else if (mode.includes("cab") || mode.includes("car")) {
    items.push({ id: "cabkit", label: "Car USB Adapter & Motion Mint", reason: "Highway charging & ghat curve comfort" });
  } else {
    items.push({ id: "buskit", label: "Light Neck Pillow & Earplugs", reason: `Comfortable rest on ${transportMode || "bus/train"} transit` });
  }

  if (isMultiDay) {
    items.push({ id: "med", label: "First-Aid Pouch, Quick-Dry Towel & Toiletries", reason: `Essential for ${duration || "multi-day"} overnight stays` });
  } else {
    items.push({ id: "daypack", label: "Compact Daypack + 1L Refill Bottle", reason: `Hands-free hopping for ${duration || "day"} schedule` });
  }
  return items;
}

function buildSurvivalCard({ city, destination, scheduledStops = [] }) {
  const name = city?.name || destination || "Destination";
  const baseLat = city?.lat ?? 11.0168;
  const baseLng = city?.lng ?? 76.9558;
  const hubLabel = city?.hub?.en || `${name} Main Bus Stand`;
  const stays = city?.stays || [];
  const outskirts = stays.find((s) => s.outskirts) || stays[0];

  const targets = [
    { label: hubLabel, hint: "Main Bus Stand (Return Cutoff Hub)", lat: baseLat, lng: baseLng }
  ];
  if (outskirts) {
    targets.push({
      label: outskirts.name,
      hint: `Recommended Stay • ${outskirts.area} (Rs.${outskirts.price}/nt)`,
      lat: outskirts.lat || +(baseLat + 0.018).toFixed(4),
      lng: outskirts.lng || +(baseLng - 0.016).toFixed(4)
    });
  }
  const stopsToMap = scheduledStops.length > 0 ? scheduledStops : (city?.stops || []);
  stopsToMap.forEach((s) => {
    targets.push({
      label: s.en || s.name || "Stop",
      hint: s.busEn || "Sightseeing Stop",
      lat: s.lat || +(baseLat + 0.012).toFixed(4),
      lng: s.lng || +(baseLng + 0.012).toFixed(4)
    });
  });

  return {
    emergencyNumbers: [
      { label: "All-in-One SOS", number: "112" },
      { label: "Women Helpline", number: "181" },
      { label: "Ambulance", number: "108" },
      { label: "Railway Help", number: "139" }
    ],
    phrases: [
      { en: "Does this bus go to the main stand?", ta: "இந்த பஸ் மெயின் ஸ்டாண்ட் போகுமா? (Intha bus main stand poguma?)", hi: "क्या यह बस मुख्य स्टैंड जाती है? (Kya yeh bus main stand jaati hai?)" },
      { en: "Please stop at the next stand.", ta: "அடுத்த ஸ்டாப்பில் நிறுத்துங்கள் (Adutha stop-il niruththungal)", hi: "कृपया अगले स्टॉप पर रोकें (Kripya agle stop par rokein)" },
      { en: "How much is the fare?", ta: "கட்டணம் எவ்வளவு? (Kattanam evvalavu?)", hi: "किराया कितना है? (Kiraya kitna hai?)" },
      { en: "Where is the nearest hospital / police?", ta: "அருகிலுள்ள மருத்துவமனை / காவல் நிலையம் எங்கே?", hi: "नज़दीकी अस्पताल / पुलिस स्टेशन कहाँ है?" }
    ],
    geoLinks: targets.map((t) => ({
      ...t,
      geoUri: `geo:${t.lat},${t.lng}?q=${t.lat},${t.lng}(${encodeURIComponent(t.label)})`,
      mapsUrl: `https://maps.google.com/?q=${t.lat},${t.lng}`
    }))
  };
}

function planSafeItinerary({ cityId, startHour, returnHour, budgetInr, groupSize, trigger, tier = "backpacker", delayMin = 0 }) {
  const city = CITIES[cityId] || CITIES.coimbatore;
  const activeTier = normalizeTier(tier);
  const safeDelay = Math.max(0, Number(delayMin) || 0);
  const bufferMin = 45;
  const effectiveReturnMin = returnHour * 60 + (trigger === "BUS_DELAYED" ? 120 : 0);
  const safeDeadline = effectiveReturnMin - bufferMin;

  // Build candidate stops with budget & trigger filters first
  let candidates = [];
  let runningCost = 0;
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

    const stopCost = s.fee + s.estCost;
    if (runningCost + stopCost <= budgetInr || budgetInr <= 0) {
      candidates.push(s);
      runningCost += stopCost;
    }
  }

  // Schedule from startHour * 60 + safeDelay while strictly protecting safeDeadline!
  const delayedStart = startHour * 60 + safeDelay;
  const scheduleAll = (list) => {
    let cursor = delayedStart;
    return list.map((s) => {
      const arrival = cursor + s.travelMin;
      const departure = arrival + s.durationMin;
      cursor = departure;
      return {
        ...s,
        startLabel: formatMin(arrival),
        endLabel: formatMin(departure),
        endMin: departure,
        backAtHub: departure + s.returnMin,
        totalStopCost: s.fee + s.estCost
      };
    });
  };

  let working = [...candidates];
  const trimmedStops = [];
  while (working.length > 0) {
    const testSched = scheduleAll(working);
    const last = testSched[testSched.length - 1];
    if (last.backAtHub <= safeDeadline) break;
    // Trim lowest-priority stop (keep first iconic stop when multiple exist)
    let victimIdx = 0;
    if (working.length > 1) {
      let lowestScore = Infinity;
      working.forEach((st, idx) => {
        const score = (idx === 0 ? 45 : 0) + (st.fee === 0 ? 15 : 0) + (st.safety || 90) / 2 - st.durationMin / 3;
        if (score < lowestScore) {
          lowestScore = score;
          victimIdx = idx;
        }
      });
    }
    const [removed] = working.splice(victimIdx, 1);
    trimmedStops.push(removed.en);
  }

  const scheduled = scheduleAll(working);
  const totalSpend = scheduled.reduce((sum, s) => sum + s.totalStopCost, 0);
  const delayAlert = safeDelay > 0
    ? (trimmedStops.length > 0
      ? `Transit Delay (+${safeDelay}m): Auto-trimmed ${trimmedStops.join(", ")} to protect your ${formatMin(safeDeadline)} return cutoff.`
      : `Transit Delay (+${safeDelay}m): Tighter gap absorbed — all stops still clear ${formatMin(safeDeadline)}!`)
    : null;

  const outskirtsStay = city.stays.find((st) => st.outskirts);
  const staySavings = outskirtsStay ? outskirtsStay.baseline - outskirtsStay.price : 0;
  const vehicleTip = activeTier === "comfort"
    ? "Private AC Sedan / Tempo Traveller (Comfort tier door-to-door)"
    : groupSize <= 2
      ? "Bike Taxi / TNSTC City Bus (lowest cost for 1-2 people)"
      : groupSize <= 4
        ? "Compact Shared Cab (best split for 3-4 people)"
        : "7-Seater / Tempo Traveller (cheapest per head for 5+ people)";

  const transportModeStr = activeTier === "comfort" ? "cab" : activeTier === "standard" ? "train" : "bus";

  return {
    city,
    tier: activeTier,
    delayMin: safeDelay,
    trimmedStops,
    delayAlert,
    leaveByLabel: formatMin(safeDeadline),
    mustReturnByLabel: formatMin(effectiveReturnMin),
    scheduled,
    totalSpend,
    staySavings,
    vehicleTip,
    fareComparison: buildFareComparison({ destination: city.name, distanceKm: 180, groupSize, tier: activeTier }),
    roomRents: buildRoomRents({ city, destination: city.name, stayPlan: "1 night", tier: activeTier }),
    packingList: buildPackingList({ city, destination: city.name, duration: `${Math.max(1, returnHour - startHour)} hours`, transportMode: transportModeStr, rainLikely: trigger === "RAINING" }),
    survivalCard: buildSurvivalCard({ city, destination: city.name, scheduledStops: scheduled })
  };
}

// Keyless Multilingual Travel Intake Engine (mirrors TourMate's exact 15-field JSON spec)
function normalizeSpokenText(raw) {
  return String(raw || "")
    .replace(/\b(um|uh|like|aah|basically|actually)\b/gi, " ")
    .replace(/\boru aayiram\b/gi, "1000")
    .replace(/\baayiram\b/gi, "1000")
    .replace(/\bone thousand\b/gi, "1000")
    .replace(/\btwo thousand\b/gi, "2000")
    .replace(/\bfive hundred\b/gi, "500")
    .replace(/\b(\d+)\s*k\b/gi, (_, n) => String(Number(n) * 1000))
    .replace(/\bvada\s+lure\b/gi, "Vadalur")
    .replace(/\s+/g, " ")
    .trim();
}

function extractIntakeUpdate(text, currentState) {
  const s = { ...currentState };
  const cleaned = normalizeSpokenText(text);
  const lower = cleaned.toLowerCase();

  // Origin -> Destination patterns ("Madurai to Vadalur", "from Chennai to Pondicherry")
  const routeMatch = cleaned.match(/(?:from\s+)?([A-Za-z][A-Za-z\s]{2,22}?)\s+(?:to|->)\s+([A-Za-z][A-Za-z\s]{2,28}?)(?=,|\.|\bfor\b|\bin\b|\bwith\b|\bbudget\b|\bon\b|\b1\b|\b2\b|\b3\b|\bmorning\b|\bevening\b|$)/i);
  if (routeMatch) {
    const o = routeMatch[1].trim();
    const d = routeMatch[2].trim();
    if (!/^(morning|eight|nine|ten|today|tomorrow|full|day)$/i.test(o) && !/^(six|seven|eight|evening|night)$/i.test(d)) {
      s.origin = o.replace(/\b\w/g, (c) => c.toUpperCase());
      s.destinations = d.replace(/\b\w/g, (c) => c.toUpperCase());
    }
  } else {
    if (!s.origin && /\bfrom\s+([A-Za-z]{3,20})/i.test(cleaned)) {
      s.origin = RegExp.$1.replace(/\b\w/g, (c) => c.toUpperCase());
    }
    const knownCities = ["Coimbatore", "Kodaikanal", "Madurai", "Vadalur", "Chennai", "Ooty", "Pondicherry", "Trichy", "Thanjavur", "Rameswaram", "Kanyakumari", "Munnar", "Bengaluru"];
    for (const c of knownCities) {
      if (lower.includes(c.toLowerCase())) {
        if (!s.origin && lower.includes(`from ${c.toLowerCase()}`)) s.origin = c;
        else if (!s.destinations && s.origin.toLowerCase() !== c.toLowerCase()) s.destinations = c;
      }
    }
  }

  // Budget
  const budgetMatch = cleaned.match(/(?:rs\.?|inr|₹|rupees|budget)?\s*(\d{3,6})\s*(?:rs\.?|inr|₹|rupees)?/i);
  if (budgetMatch) {
    const val = Number(budgetMatch[1]);
    if (val >= 100) s.budget_amount = val;
  }
  if (/per head|per person|each/i.test(lower)) s.budget_scope = "per_person";
  else if (/total|all of us|together|whole group/i.test(lower)) s.budget_scope = "total_group";
  else if (s.budget_amount && !s.budget_scope) s.budget_scope = "per_person";

  // Duration & Timing
  if (/full day/i.test(lower)) {
    s.duration = s.duration || "1 day";
    s.start_time = s.start_time || "08:00";
    s.end_time = s.end_time || "20:00";
    s.stay_plan = "No stay";
  }
  const dayMatch = lower.match(/(\d+)\s*days?/);
  if (dayMatch) {
    const days = Number(dayMatch[1]);
    s.duration = `${days} day${days > 1 ? "s" : ""}`;
    if (days === 1) s.stay_plan = "No stay";
    else if (!s.stay_plan || s.stay_plan === "No stay") s.stay_plan = "Budget outskirts lodge";
  } else if (/daytime|one day|single day/i.test(lower)) {
    s.duration = "1 day";
    s.stay_plan = "No stay";
  }
  const hourGapMatch = lower.match(/(\d+)\s*(?:free\s*)?hours?/);
  if (hourGapMatch && !s.duration) {
    s.duration = `${hourGapMatch[1]} hours`;
    s.stay_plan = "No stay";
  }

  const timeRange = lower.match(/(\d{1,2}(?::\d{2})?\s*(?:am|pm)?)\s*(?:to|-)\s*(\d{1,2}(?::\d{2})?\s*(?:am|pm)?)/i);
  if (timeRange) {
    s.start_time = normalizeTimeToken(timeRange[1], true);
    s.end_time = normalizeTimeToken(timeRange[2], false);
  }
  if (/morning\s*8:30|8:30\s*morning/i.test(lower)) s.start_time = "08:30";
  if (/evening\s*6|6\s*evening/i.test(lower)) s.end_time = "18:00";
  if (s.duration === "1 day" && !s.start_time) s.start_time = "08:30";
  if (s.duration === "1 day" && !s.end_time) s.end_time = "18:00";

  // Group & Transport
  if (/family/i.test(lower)) s.group_type = "family";
  else if (/friends/i.test(lower)) s.group_type = "friends";
  const grpMatch = lower.match(/(\d+)\s*(?:people|persons|friends|members|travelers)/);
  if (grpMatch) s.group_size = Math.max(1, Number(grpMatch[1]));
  if (/train/i.test(lower)) s.transport_mode = "train";
  else if (/cab|taxi|car/i.test(lower)) s.transport_mode = "cab";
  else if (/bike|two[- ]wheeler|scooter/i.test(lower)) s.transport_mode = "two-wheeler";
  else if (/bus/i.test(lower)) s.transport_mode = "public bus";

  // Output language
  if (/\btamil\b|தமிழ்/i.test(lower)) s.language = "Tamil";
  else if (/\btanglish\b/i.test(lower)) s.language = "Tanglish";
  else if (/\bhindi\b|हिन्दी/i.test(lower)) s.language = "Hindi";
  else if (/\benglish\b/i.test(lower)) s.language = "English";
  else if (/\btelugu\b/i.test(lower)) s.language = "Telugu";
  else if (/\bmalayalam\b/i.test(lower)) s.language = "Malayalam";

  return s;
}

function normalizeTimeToken(tok, isStart) {
  const m = tok.trim().match(/^(\d{1,2})(?::(\d{2}))?\s*(am|pm)?$/i);
  if (!m) return tok;
  let h = Number(m[1]);
  const min = m[2] || "00";
  const ap = (m[3] || "").toLowerCase();
  if (ap === "pm" && h < 12) h += 12;
  else if (ap === "am" && h === 12) h = 0;
  else if (!ap && !isStart && h >= 1 && h <= 10) h += 12;
  return `${String(h).padStart(2, "0")}:${min}`;
}

function buildKeylessPlanFromSpec(spec, tier = "backpacker", delayMin = 0) {
  const activeTier = normalizeTier(tier);
  const safeDelay = Math.max(0, Number(delayMin) || 0);
  const matchedCity = Object.values(CITIES).find((c) => spec.destinations.toLowerCase().includes(c.id));
  const fares = buildFareComparison({
    destination: spec.destinations,
    distanceKm: matchedCity ? 180 : 140,
    groupSize: spec.group_size || 1,
    tier: activeTier
  });
  const rooms = buildRoomRents({
    city: matchedCity,
    destination: spec.destinations,
    stayPlan: spec.stay_plan,
    tier: activeTier
  });
  const pickedFare = fares.find((f) => f.tierPick) || fares[0];
  const pickedRoom = rooms.tiers.find((r) => r.tierPick) || rooms.tiers[1];
  const stayCost = /no stay/i.test(spec.stay_plan) ? 0 : (pickedRoom?.rentPerNight || 950);
  const foodEst = Math.min(Math.round((spec.budget_amount || 1000) * 0.3), 350 * (spec.group_size || 1));
  const transportEst = pickedFare.groupTotal;
  const bufferEst = Math.max(100, Math.round((spec.budget_amount || 1000) * 0.1));

  const baseSteps = [
    `${spec.start_time || "08:30"}${safeDelay > 0 ? ` (+${safeDelay}m delay)` : ""}: Depart ${spec.origin} Main Bus Stand / Railway Junction via ${pickedFare.mode} (Rs.${pickedFare.perPerson}/head).`,
    `Morning Cluster: Arrive in ${spec.destinations}, cover main priority landmark first with zero backtracking.`,
    `Lunch: Authentic local mess / temple annadhanam or tiffin stall (~Rs.${Math.round(foodEst / Math.max(1, spec.group_size))}/head).`,
    `Afternoon Market & Cultural Stop: Explore secondary neighborhood loop before evening rush.`,
    `${spec.end_time || "18:00"} (Leave 45m early): Board return ${pickedFare.mode} back to ${spec.origin} hub safely.`
  ];

  // Auto-trim low-priority afternoon cluster when delay >= 60m to preserve return cutoff
  const trimmedStops = [];
  let routeSteps = [...baseSteps];
  let delayAlert = null;
  if (safeDelay >= 60) {
    trimmedStops.push("Afternoon Market & Cultural Stop");
    routeSteps.splice(3, 1);
    delayAlert = `Transit Delay (+${safeDelay}m): Auto-trimmed Afternoon Market & Cultural Stop to protect your ${spec.end_time || "18:00"} return cutoff.`;
  } else if (safeDelay > 0) {
    delayAlert = `Transit Delay (+${safeDelay}m): Compressed lunch break by ${safeDelay}m — all core stops remain safely before ${spec.end_time || "18:00"}.`;
  }

  return {
    title: `${spec.origin} -> ${spec.destinations} (${spec.duration})`,
    tier: activeTier,
    delayMin: safeDelay,
    trimmedStops,
    delayAlert,
    routeSteps,
    budgetBreakdown: {
      transportInr: transportEst,
      stayInr: stayCost,
      foodInr: foodEst,
      bufferInr: bufferEst
    },
    fareComparison: fares,
    roomRents: rooms,
    packingList: buildPackingList({
      city: matchedCity,
      destination: spec.destinations,
      duration: spec.duration,
      transportMode: activeTier === "comfort" ? "cab" : spec.transport_mode,
      rainLikely: false
    }),
    survivalCard: buildSurvivalCard({ city: matchedCity, destination: spec.destinations }),
    safetyTip: "Keep 45m return buffer; dress modestly at temples; share live trip summary with family."
  };
}

function processKeylessIntakeTurn(userText, state, awaitingConfirm, tier = "backpacker", delayMin = 0) {
  const isConfirmYes = awaitingConfirm && /^(yes|yeah|yep|ok|okay|seri|haan|sure|go ahead|plan|confirm)\b/i.test(userText.trim());

  if (isConfirmYes) {
    const finalJson = {
      origin: state.origin,
      destinations: state.destinations,
      travel_date: state.travel_date || "flexible",
      duration: state.duration || "1 day",
      start_time: state.start_time || "08:30",
      end_time: state.end_time || "18:00",
      budget_amount: state.budget_amount || 1000,
      currency: state.currency || "INR",
      budget_scope: state.budget_scope || "per_person",
      stay_plan: state.stay_plan || "No stay",
      group_type: state.group_type || "solo adult",
      group_size: state.group_size || 1,
      transport_mode: state.transport_mode || "public transport",
      interests: state.interests || "none specified",
      language: state.language || "English"
    };
    return {
      status: "confirmed",
      reply: `Confirmed! Here is your clean trip JSON and clear fare, room rent, and route plan in ${finalJson.language}.`,
      state: finalJson,
      awaitingConfirm: false,
      intakeJson: finalJson,
      plan: buildKeylessPlanFromSpec(finalJson, tier, delayMin)
    };
  }

  const updated = extractIntakeUpdate(userText, state);
  const missing = [];
  if (!updated.origin) missing.push("starting city");
  if (!updated.destinations) missing.push("destination");
  if (!updated.duration || !updated.start_time || !updated.end_time) missing.push("trip duration and timing");
  if (!updated.budget_amount) missing.push("budget per person or total");
  if (!updated.language) missing.push("preferred itinerary language");

  if (missing.length > 0) {
    const ask = missing.slice(0, 2).join(" and ");
    return {
      status: "collecting",
      reply: `Got it. Please share your ${ask}.`,
      state: updated,
      awaitingConfirm: false
    };
  }

  const summary = `${updated.origin} to ${updated.destinations}, ${updated.duration}, ${updated.start_time} to ${updated.end_time}, ${updated.budget_amount} rupees ${updated.budget_scope.replace("_", " ")}, ${updated.stay_plan}, in ${updated.language}. Shall I plan this?`;
  return {
    status: "confirming",
    reply: summary,
    state: updated,
    awaitingConfirm: true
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

function readJsonBody(req) {
  return new Promise((resolve) => {
    let body = "";
    req.on("data", (chunk) => { body += chunk; });
    req.on("end", () => {
      try { resolve(JSON.parse(body || "{}")); } catch { resolve({}); }
    });
  });
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://localhost:${PORT}`);

  if (url.pathname === "/api/status") {
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({
      app: "TourMate AI",
      runtime: "100% Keyless Built-In Fallback + Key-Free Open-Meteo Weather",
      mode: "keyless"
    }));
    return;
  }

  if (url.pathname === "/api/intake" && req.method === "POST") {
    const body = await readJsonBody(req);
    const result = processKeylessIntakeTurn(
      body.message || "",
      body.state || {
        origin: "", destinations: "", travel_date: "flexible", duration: "", start_time: "", end_time: "",
        budget_amount: 0, currency: "INR", budget_scope: "", stay_plan: "", group_type: "solo adult",
        group_size: 1, transport_mode: "public transport", interests: "none specified", language: ""
      },
      Boolean(body.awaitingConfirm),
      body.tier || "backpacker",
      body.delayMin || 0
    );
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify(result));
    return;
  }

  if (url.pathname === "/api/intake-recalc" && req.method === "POST") {
    const body = await readJsonBody(req);
    const spec = body.intakeJson || {};
    const plan = buildKeylessPlanFromSpec(spec, body.tier || "backpacker", body.delayMin || 0);
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({ intakeJson: spec, plan }));
    return;
  }

  if (url.pathname === "/api/plan") {
    const cityId = url.searchParams.get("city") || "coimbatore";
    const startHour = Number(url.searchParams.get("startHour") || 14);
    const returnHour = Number(url.searchParams.get("returnHour") || 20);
    const budgetInr = Number(url.searchParams.get("budget") || 1500);
    const groupSize = Number(url.searchParams.get("group") || 2);
    const trigger = url.searchParams.get("trigger") || "";
    const tier = url.searchParams.get("tier") || "backpacker";
    const delayMin = Number(url.searchParams.get("delayMin") || 0);
    const plan = planSafeItinerary({ cityId, startHour, returnHour, budgetInr, groupSize, trigger, tier, delayMin });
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
