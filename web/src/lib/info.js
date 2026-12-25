// What each kind of oil is like, in English and Hindi.  The figures are typical
// values for that kind of oil from the linked page (most cite USDA FoodData
// Central), not a lab test of the mill's own.  Keep to what a food contains:
// FSSAI does not allow cure or disease claims.

const WIKI = (page) => `https://en.wikipedia.org/wiki/${page}`;
const PER_100 = ["Per 100 g", "प्रति 100 ग्राम"];
const ENERGY = ["Energy", "ऊर्जा"];
const FAT = ["Total fat", "कुल वसा"];
const SAT = ["Saturated fat", "संतृप्त वसा"];
const MONO = ["Monounsaturated fat", "मोनोअनसैचुरेटेड वसा"];
const POLY = ["Polyunsaturated fat", "पॉलीअनसैचुरेटेड वसा"];
const OMEGA3 = ["Omega-3 (ALA)", "ओमेगा-3 (ALA)"];
const OMEGA6 = ["Omega-6", "ओमेगा-6"];
const VITE = ["Vitamin E", "विटामिन E"];

const MUSTARD = {
  basis: PER_100,
  rows: [[ENERGY, "884 kcal"], [FAT, "100 g"], [SAT, "≈ 11 g"], [MONO, "≈ 59 g"], [POLY, "≈ 21 g"], [OMEGA3, "≈ 6 g"], [OMEGA6, "≈ 15 g"]],
  points: [
    ["Mostly unsaturated fat.", "ज़्यादातर असंतृप्त वसा।"],
    ["Contains the omega-3 fat ALA.", "इसमें ओमेगा-3 वसा ALA होती है।"],
  ],
  uses: ["Everyday vegetables, fish, and pickles.", "रोज़ की सब्ज़ी, मछली और अचार।"],
  note: [
    "Mustard oil naturally contains erucic acid. Some countries, including the US, do not allow it to be sold for cooking.",
    "सरसों तेल में प्राकृतिक रूप से इरूसिक एसिड होता है। अमेरिका समेत कुछ देश इसे खाना पकाने के लिए बेचने की अनुमति नहीं देते।",
  ],
  source: WIKI("Mustard_oil"),
};

const INFO = {
  "mustard-oil": MUSTARD,
  "yellow-mustard-oil": MUSTARD,
  "groundnut-oil": {
    basis: PER_100,
    rows: [[ENERGY, "884 kcal"], [FAT, "100 g"], [SAT, "16 g"], [MONO, "57 g"], [POLY, "20 g"]],
    points: [["More than half of its fat is monounsaturated.", "इसकी आधी से ज़्यादा वसा मोनोअनसैचुरेटेड है।"]],
    uses: ["Frying and everyday cooking.", "तलने और रोज़ का खाना पकाने के लिए।"],
    note: [
      "Made from peanuts. Cold-pressed oil can keep peanut allergens, so avoid it if you have a peanut allergy.",
      "मूंगफली से बना है। कोल्ड-प्रेस्ड तेल में एलर्जी वाले तत्व रह सकते हैं, मूंगफली से एलर्जी हो तो न लें।",
    ],
    source: WIKI("Peanut_oil"),
  },
  "sesame-oil": {
    basis: PER_100,
    rows: [[ENERGY, "884 kcal"], [FAT, "100 g"], [SAT, "14.2 g"], [MONO, "39.7 g"], [POLY, "41.7 g"], [VITE, "1.4 mg"]],
    points: [["A near-even mix of monounsaturated and polyunsaturated fat.", "मोनो और पॉलीअनसैचुरेटेड वसा लगभग बराबर।"]],
    uses: ["Cooking, dressings and pickles.", "खाना पकाने, ड्रेसिंग और अचार में।"],
    note: ["Avoid it if you have a sesame allergy.", "तिल से एलर्जी हो तो न लें।"],
    source: WIKI("Sesame_oil"),
  },
  "flaxseed-oil": {
    basis: ["Per tablespoon (14 g)", "एक बड़े चम्मच (14 ग्राम) में"],
    rows: [[ENERGY, "126 kcal"], [FAT, "14 g"], [OMEGA3, "≈ 8 g"], [OMEGA6, "≈ 2 g"]],
    points: [["Rich in the omega-3 fat ALA.", "ओमेगा-3 वसा ALA से भरपूर।"]],
    uses: ["Add to food after cooking. It is not meant for frying.", "पकने के बाद खाने में डालें। तलने के लिए नहीं है।"],
    note: ["It turns stale quickly. Keep it closed and in the fridge.", "यह जल्दी ख़राब होता है। बंद करके फ़्रिज में रखें।"],
    source: WIKI("Linseed_oil"),
  },
  "coconut-oil": {
    basis: PER_100,
    rows: [[ENERGY, "890 kcal"], [FAT, "99 g"], [SAT, "82.5 g"], [MONO, "6.3 g"], [POLY, "1.7 g"]],
    points: [["About half of its fatty acids are lauric acid.", "इसके लगभग आधे फ़ैटी एसिड लॉरिक एसिड हैं।"]],
    uses: ["Cooking, sweets, and hair and skin.", "खाना, मिठाई, और बाल व त्वचा के लिए।"],
    note: [
      "Very high in saturated fat. Health bodies such as the WHO advise limiting it.",
      "संतृप्त वसा बहुत ज़्यादा है। WHO जैसी संस्थाएँ इसे सीमित लेने की सलाह देती हैं।",
    ],
    source: WIKI("Coconut_oil"),
  },
  "almond-oil": {
    basis: PER_100,
    rows: [[ENERGY, "884 kcal"], [FAT, "100 g"], [SAT, "8.2 g"], [MONO, "69.9 g"], [POLY, "17.4 g"], [VITE, "39.2 mg"]],
    points: [["Rich in vitamin E.", "विटामिन E से भरपूर।"], ["Mostly monounsaturated fat.", "ज़्यादातर मोनोअनसैचुरेटेड वसा।"]],
    uses: ["Dressings, sweets, and hair and skin.", "ड्रेसिंग, मिठाई, और बाल व त्वचा के लिए।"],
    note: ["Made from nuts. Avoid it if you have a nut allergy.", "मेवे से बना है। मेवों से एलर्जी हो तो न लें।"],
    source: WIKI("Almond"),
  },
};
INFO["virgin-coconut-oil"] = INFO["coconut-oil"];

/** "sesame-oil-5l" and "sesame-oil-1l" are the same oil. Products added by the admin have none. */
export const infoFor = (id) => INFO[id.replace(/-\d+(ml|l|kg|g)$/, "")];

/**
 * The panels for one product, in one language: what the admin typed, and the
 * standard text for that kind of oil in any box left empty.  Null when there is
 * nothing to show.
 */
export function factsFor(product, hindi) {
  const own = product.info ?? {};
  const standard = infoFor(product.id);
  const pick = (pair) => pair?.[hindi ? 1 : 0] ?? "";
  const typed = (key) => (hindi && own[`${key}_hi`]) || own[key] || "";
  const lines = (value) => value.split("\n").map((line) => line.trim()).filter(Boolean);

  const ownRows = lines(typed("rows")).map((line) => {
    const at = line.indexOf(":");
    return [line.slice(0, at).trim(), line.slice(at + 1).trim()];
  });
  const rows = ownRows.length ? ownRows : (standard?.rows ?? []).map(([label, value]) => [pick(label), value]);
  const ownPoints = lines(typed("points"));
  const facts = {
    rows,
    basis: typed("basis") || (ownRows.length ? pick(PER_100) : pick(standard?.basis)),
    typical: !ownRows.length && rows.length > 0, // the footnote is about the standard figures only
    source: own.source || (ownRows.length ? "" : (standard?.source ?? "")), // the standard link says nothing about other figures
    points: ownPoints.length ? ownPoints : (standard?.points ?? []).map(pick),
    uses: typed("uses") || pick(standard?.uses),
    note: typed("note") || pick(standard?.note),
  };
  return facts.rows.length || facts.points.length || facts.uses || facts.note ? facts : null;
}

/** The standard text for one oil, box by box, as the admin's form holds it. */
export function standardBoxes(id) {
  const standard = id ? infoFor(id) : null;
  if (!standard) return {};
  const boxes = {};
  for (const [end, i] of [["", 0], ["_hi", 1]]) {
    boxes[`rows${end}`] = standard.rows.map(([label, value]) => `${label[i]}: ${value}`).join("\n");
    boxes[`basis${end}`] = standard.basis[i];
    boxes[`points${end}`] = standard.points.map((point) => point[i]).join("\n");
    boxes[`uses${end}`] = standard.uses[i];
    boxes[`note${end}`] = standard.note[i];
  }
  if (standard.source) boxes.source = standard.source;
  return boxes;
}

const nutritionLines = (text) =>
  (text ?? "")
    .split("\n")
    .filter((line) => line.trim())
    .map((line) => {
      const at = line.indexOf(":");
      return at < 0 ? { name: line.trim(), amount: "" } : { name: line.slice(0, at).trim(), amount: line.slice(at + 1).trim() };
    });

/** The two lists as one, line by line: a name in each language and a single amount. */
export function joinNutrition(english, hindi) {
  const en = nutritionLines(english);
  const hi = nutritionLines(hindi);
  return Array.from({ length: Math.max(en.length, hi.length) }, (_, i) => ({
    name: en[i]?.name ?? "",
    hindi: hi[i]?.name ?? "",
    amount: en[i]?.amount || hi[i]?.amount || "",
  }));
}

/** Back to the two lists.  A language with no names at all gets none; one missing name borrows the other. */
export function splitNutrition(rows) {
  const used = rows.filter((row) => row.name.trim() || row.hindi.trim() || row.amount.trim());
  const list = (own, other) =>
    used.some((row) => row[own].trim())
      ? used.map((row) => `${row[own].trim() || row[other].trim()}: ${row.amount.trim()}`).join("\n")
      : "";
  return [list("name", "hindi"), list("hindi", "name")];
}

/** What the form opens with: the admin's own text, and the standard text in the rest. */
export function filledBoxes(own, standard) {
  const boxes = { ...own };
  for (const [key, text] of Object.entries(standard)) {
    // Where only the English is the admin's own, the Hindi page shows that, so leave the box empty.
    // The two nutrition lists share their amounts, so neither is filled beside the admin's own.
    if (!own[key] && !(key.endsWith("_hi") && own[key.slice(0, -3)]) && !(key === "rows" && own.rows_hi)) boxes[key] = text;
  }
  return boxes;
}

/** What to save: standard text left as it was is not the admin's own, so it is left out. */
export function typedBoxes(boxes, standard) {
  const typed = {};
  for (const [key, value] of Object.entries(boxes)) {
    if (value?.trim() && value.trim() !== standard[key]) typed[key] = value;
  }
  // The two nutrition lists go together, as they share amounts.  Figures of the
  // admin's own also keep their "per", which would otherwise read "Per 100 g".
  if (typed.rows || typed.rows_hi) {
    for (const key of ["rows", "rows_hi", "basis", "basis_hi"]) if (boxes[key]?.trim()) typed[key] = boxes[key];
  }
  return typed;
}
