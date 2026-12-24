// English and Hindi.  Each entry is [English, Hindi]; the wording comes from the
// mill's preview site, with a few lines added for screens it did not show.
const TEXT = {
  brand: ["Vijay Laxmi", "विजय लक्ष्मी"],
  tagline: ["Oil & Flour Mill", "तेल एवं आटा मिल"],

  home: ["Home", "होम"],
  shop: ["Shop", "दुकान"],
  contact: ["Contact", "संपर्क"],
  myOrders: ["My Orders", "मेरे ऑर्डर"],
  account: ["Account", "अकाउंट"],
  admin: ["Admin", "एडमिन"],
  signIn: ["Sign In", "साइन इन"],
  signOut: ["Sign Out", "साइन आउट"],
  privacy: ["Privacy and account deletion", "गोपनीयता और अकाउंट हटाना"],
  cart: ["Cart", "कार्ट"],

  heroTitle: ["Fresh oil from our mill in Patratu", "पतरातू की हमारी मिल से ताज़ा तेल"],
  heroSub: ["Cold-pressed oils in 1 L and 5 L sizes. Free home delivery within 2 km, or collect at the mill.", "1 लीटर और 5 लीटर में कोल्ड-प्रेस्ड तेल। 2 किमी के भीतर मुफ़्त होम डिलीवरी, या मिल से ले जाएँ।"],
  shopCta: ["Order now", "ऑर्डर करें"],
  shelfAlt: ["Bottles of oil on the shelf at the mill", "मिल की अलमारी पर तेल की बोतलें"],
  ourProducts: ["Our oils", "हमारे तेल"],
  evening: ["Delivered 7–8 PM", "शाम 7–8 बजे डिलीवरी"],
  storyTitle: ["Our story", "हमारी कहानी"],
  byCategory: ["Shop by category", "श्रेणी से खरीदें"],
  oil: ["Oils", "तेल"],
  flour: ["Flours", "आटा"],
  spice: ["Spices", "मसाले"],
  all: ["All", "सभी"],
  story1: ["For generations, families across Patratu and Ramgarh have trusted Vijay Laxmi for the taste of proper mustard oil, freshly-milled flour, and the aroma of masalas ground the day you buy them. No preservatives, no shortcuts.", "पीढ़ियों से पतरातू और रामगढ़ के परिवार असली सरसों तेल के स्वाद, ताज़ा पिसे आटे और ख़रीद के दिन पिसे मसालों की ख़ुशबू के लिए विजय लक्ष्मी पर भरोसा करते आए हैं। न कोई प्रिज़र्वेटिव, न कोई शॉर्टकट।"],
  story2: ["We source directly from farmers, press slowly in traditional wooden kolhus, and stone-grind our flours so the nutrition — and the flavour — stays intact.", "हम सीधे किसानों से ख़रीदते हैं, लकड़ी के पारंपरिक कोल्हू में धीरे-धीरे पेरते हैं और आटा पत्थर की चक्की में पीसते हैं, ताकि पोषण और स्वाद बना रहे।"],

  addToCart: ["Add to cart", "कार्ट में जोड़ें"],
  inStock: ["In stock", "उपलब्ध"],
  outOfStock: ["Out of stock", "स्टॉक ख़त्म"],
  back: ["Back to shop", "दुकान पर लौटें"],
  noProducts: ["No products found.", "कोई उत्पाद नहीं मिला।"],
  notFound: ["Page not found.", "पेज नहीं मिला।"],
  loading: ["Loading…", "लोड हो रहा है…"],
  retry: ["Try again", "फिर कोशिश करें"],

  cartTitle: ["Your cart", "आपका कार्ट"],
  cartEmpty: ["Your cart is empty.", "आपका कार्ट खाली है।"],
  startShopping: ["Start shopping", "खरीदारी शुरू करें"],
  subtotal: ["Subtotal", "उप-योग"],
  qty: ["Qty", "मात्रा"],
  remove: ["Remove", "हटाएँ"],
  checkout: ["Proceed to checkout", "चेकआउट करें"],
  cartNote: ["Free delivery · Cash on Delivery available", "मुफ़्त डिलीवरी · डिलीवरी पर नक़द भुगतान"],

  checkoutTitle: ["Checkout", "चेकआउट"],
  method: ["How would you like to receive your order?", "आप ऑर्डर कैसे प्राप्त करना चाहेंगे?"],
  delivery: ["Home Delivery", "होम डिलीवरी"],
  deliveryText: ["Within 2 km of the mill · 7:00–8:00 PM daily (order by 5:00 PM).", "मिल से 2 किमी के भीतर · रोज़ शाम 7–8 बजे (शाम 5 बजे तक ऑर्डर करें)।"],
  pickup: ["Store Pickup", "स्टोर पिकअप"],
  pickupText: ["Collect from Vijay Laxmi Mill, Opposite SBI Bank, New Market, Patratu.", "विजय लक्ष्मी मिल, SBI बैंक के सामने, न्यू मार्केट, पतरातू से प्राप्त करें।"],
  within: ["My address is within 2 km of the mill.", "मेरा पता मिल से 2 किमी के भीतर है।"],
  notes: ["Notes (optional)", "विशेष निर्देश (वैकल्पिक)"],
  payment: ["Payment", "भुगतान"],
  cod: ["Cash on Delivery (COD)", "डिलीवरी पर नक़द भुगतान (COD)"],
  codPickup: ["Pay at pickup", "पिकअप पर भुगतान"],
  total: ["Total", "कुल"],
  place: ["Place order", "ऑर्डर पक्का करें"],
  placed: ["Order placed successfully!", "ऑर्डर सफलतापूर्वक दर्ज हुआ!"],

  welcome: ["Welcome back", "वापस स्वागत है"],
  welcomeSub: ["Sign in to continue your order.", "अपना ऑर्डर जारी रखने के लिए साइन इन करें।"],
  create: ["Create your account", "अकाउंट बनाएँ"],
  createSub: ["Just a few details to get started.", "बस कुछ ही विवरण और आप तैयार।"],
  name: ["Full name", "पूरा नाम"],
  email: ["Email", "ईमेल"],
  password: ["Password", "पासवर्ड"],
  passwordHint: ["At least 8 characters", "कम से कम 8 अक्षर"],
  phone: ["Phone number", "फ़ोन नंबर"],
  address: ["Address", "पता"],
  createBtn: ["Create account", "अकाउंट बनाएँ"],
  newHere: ["New here?", "नए हैं?"],
  createLink: ["Create an account", "अकाउंट बनाएँ"],
  haveAccount: ["Already have an account?", "पहले से अकाउंट है?"],
  save: ["Save", "सहेजें"],
  saved: ["Saved.", "सहेज लिया।"],
  deleteAccount: ["Delete account", "अकाउंट हटाएँ"],
  deleteText: ["This removes your account and details for good.", "इससे आपका अकाउंट और जानकारी हमेशा के लिए हट जाती है।"],
  deleteConfirm: ["Delete your account for good?", "क्या अकाउंट हमेशा के लिए हटाएँ?"],
  nutrition: ["Nutrition", "पोषण"],
  goodToKnow: ["Good to know", "जानने योग्य"],
  bestFor: ["Best for", "किस काम आता है"],
  please: ["Please note", "ध्यान दें"],
  typical: ["Typical figures for this kind of oil. Oil is high in energy, so use it in moderation.", "इस तरह के तेल के सामान्य आँकड़े। तेल में ऊर्जा ज़्यादा होती है, सीमित मात्रा में लें।"],
  source: ["Source", "स्रोत"],
  reviews: ["Customer reviews", "ग्राहकों की राय"],
  noReviews: ["No reviews yet.", "अभी कोई राय नहीं।"],
  reviewRule: ["Received this? Write your review from", "यह मिल चुका है? अपनी राय यहाँ से दें:"],
  writeReview: ["Write review", "राय लिखें"],
  reviewPosted: ["Review posted.", "राय भेज दी गई।"],
  see: ["See it", "देखें"],
  yourRating: ["Your rating", "आपकी रेटिंग"],
  yourReview: ["Your review (optional)", "आपकी राय (वैकल्पिक)"],
  postReview: ["Post review", "राय भेजें"],
  removeReview: ["Remove this review?", "यह राय हटाएँ?"],
  map: ["Map to the mill", "मिल का नक्शा"],
  signInFirst: ["Sign in to see this page.", "यह पेज देखने के लिए साइन इन करें।"],

  noOrders: ["You haven't placed any orders yet.", "आपने अभी तक कोई ऑर्डर नहीं दिया है।"],
  order: ["Order", "ऑर्डर"],
  cancelOrder: ["Cancel order", "ऑर्डर रद्द करें"],
  deliveryOn: ["Delivery on", "डिलीवरी"],
  pending: ["Placed", "दर्ज"],
  confirmed: ["Confirmed", "पक्का"],
  out_for_delivery: ["Out for delivery", "डिलीवरी के लिए निकला"],
  ready: ["Ready for pickup", "पिकअप के लिए तैयार"],
  delivered: ["Completed", "पूरा हुआ"],
  cancelled: ["Cancelled", "रद्द"],

  visit: ["Visit our mill", "हमारी मिल पर आइए"],
  timings: ["Timings", "समय"],
  hours: ["Mon–Sat · 8:00 AM – 8:00 PM", "सोम–शनि · सुबह 8 – रात 8"],
  addressLine: ["Vijay Laxmi Oil and Flour Mill, Opposite SBI Bank, New Market, Patratu, District Ramgarh, Jharkhand — 829119", "विजय लक्ष्मी ऑयल एंड फ्लोर मिल, SBI बैंक के सामने, न्यू मार्केट, पतरातू, ज़िला रामगढ़, झारखंड — 829119"],
  owner: ["Anand Agrawal", "आनंद अग्रवाल"],
  licence: ["FSSAI License", "FSSAI लाइसेंस"],
  freeDelivery: ["Free home delivery within 2 km of the mill", "मिल से 2 किमी के भीतर मुफ़्त होम डिलीवरी"],
  slot: ["Daily delivery slot · 7:00 PM – 8:00 PM", "रोज़ की डिलीवरी · शाम 7 – 8 बजे"],
  cutoff: ["Order by 5:00 PM to get it delivered the same evening", "शाम 5 बजे तक ऑर्डर करें, उसी शाम पहुँच जाएगा"],
  directions: ["Open in Maps", "नक़्शे में देखें"],
  built: ["Freshly milled · Locally sourced · Traditionally made", "ताज़ा पिसा · स्थानीय · पारंपरिक"],
};

const stored = () => {
  try {
    return localStorage.getItem("lang");
  } catch {
    return null;
  }
};

export const lang = $state({ hi: stored() === "hi" });
document.documentElement.lang = lang.hi ? "hi" : "en";

export const t = (key) => TEXT[key]?.[lang.hi ? 1 : 0] ?? key;

/** A product's name or description in the chosen language. */
export const local = (item, field) => (lang.hi && item[`${field}_hi`]) || item[field];

export function toggleLang() {
  lang.hi = !lang.hi;
  document.documentElement.lang = lang.hi ? "hi" : "en";
  try {
    localStorage.setItem("lang", document.documentElement.lang);
  } catch {
    // Storage can be blocked; the choice then lasts until the page is closed.
  }
}
