// Copies the website's wording, product facts and delivery area into the app, so
// both say the same thing.  Run `node android/make-text.js` after changing any.
const fs = require("fs");
const path = require("path");

const root = path.join(__dirname, "..");
const read = (file) => fs.readFileSync(path.join(root, file), "utf8");
const literal = (source, start) => {
  const from = source.indexOf(start) + start.length - 1;
  const end = source.indexOf(start.endsWith("{") ? "\n};" : "\n  ];", from);
  return eval(`(${source.slice(from, end + (start.endsWith("{") ? 2 : 4))})`);
};

const text = literal(read("web/src/lib/i18n.svelte.js"), "const TEXT = {");
const privacy = literal(read("web/src/pages/Privacy.svelte"), "const TEXT = [");
const info = eval(`${read("web/src/lib/info.js").replace(/^export /gm, "")}; INFO`);

// Where the app differs from the website.
Object.assign(text, {
  locationBlocked: ["Location is blocked. Allow it for this app in your phone's settings, then check again.", "लोकेशन बंद है। फ़ोन की सेटिंग में इस ऐप को अनुमति दें, फिर जाँचें।"],
  imageSaved: ["Saved to your photos.", "फ़ोटो में सहेज लिया।"],
  accounts: ["Accounts on this phone", "इस फ़ोन के अकाउंट"],
  addAccount: ["Add another account", "दूसरा अकाउंट जोड़ें"],
  passwordNeeded: ["Password needed", "पासवर्ड लगेगा"],
  removeAccount: ["Remove", "हटाएँ"],
  removeAsk: ["Remove this account from this phone?", "यह अकाउंट इस फ़ोन से हटाएँ?"],
  keepIt: ["Keep", "रहने दें"],
});
const onPhone = [
  ["On your phone", "The app keeps you signed in, to up to three accounts you add, and remembers your cart, your language and, after you sign out, your phone number on this phone."],
  ["आपके फ़ोन में", "ऐप आपको साइन इन रखता है (आपके जोड़े हुए तीन अकाउंट तक), और आपका कार्ट, भाषा व साइन आउट के बाद आपका फ़ोन नंबर इसी फ़ोन में याद रखता है।"],
];
privacy.forEach((sections, i) => {
  sections[5] = onPhone[i];
  sections[4][1] = sections[4][1].replace("The map on the Contact page comes from Google, which may set its own cookies.", "Maps open in Google Maps.").replace("संपर्क पेज का नक्शा Google से आता है, जो अपनी कुकी रख सकता है।", "नक्शा Google Maps में खुलता है।");
});

const out = { text, privacy, info, mill: JSON.parse(read("lib/mill.json")) };
fs.writeFileSync(path.join(__dirname, "app/src/main/assets/shop.json"), JSON.stringify(out, null, 1) + "\n");
console.log(`${Object.keys(text).length} lines of text, ${privacy[0].length} privacy sections, facts for ${Object.keys(info).length} oils`);
