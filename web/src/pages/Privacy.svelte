<script>
  import { lang, t } from "../lib/i18n.svelte.js";
  import { link } from "../lib/router.svelte.js";
  import { PHONE, TEL } from "../lib/shop.svelte.js";

  const TEXT = [
    [
      ["What we keep", "Your name, phone number, delivery address and orders. Your password is stored only as a scrambled hash."],
      ["Location", "When you press Use my location, it is used to check you are within 2 km of the mill for home delivery, and is sent to OpenStreetMap to find your area and PIN code. We do not save the location itself with your order or account."],
      ["Reviews", "If you review a product, everyone can see your first name, rating and words. They are removed if you delete your account."],
      ["Why", "To take your order, deliver it and let you sign in. We do not sell this information or use it for advertising."],
      ["Order alerts", "The mill is told of each new order on Telegram, with your name, phone number, delivery address and what you ordered."],
      ["Where", "On the services that host this shop and its database. Product photos may load from other websites, which see your network address. The map on the Contact page comes from Google, which may set its own cookies."],
      ["Cookies", "One cookie keeps you signed in. Your cart, your language and, after you sign out, your phone number are remembered on your own device."],
      ["Deleting your account", "Sign in, open Account and choose Delete account. Your account, name, phone and address are removed. The items and totals of past orders are kept for the mill's records, without your details."],
    ],
    [
      ["हम क्या रखते हैं", "आपका नाम, फ़ोन नंबर, डिलीवरी का पता और ऑर्डर। पासवर्ड केवल गुप्त रूप (hash) में रखा जाता है।"],
      ["लोकेशन", "जब आप लोकेशन का बटन दबाते हैं, तो उससे जाँचा जाता है कि होम डिलीवरी के लिए आप मिल से 2 किमी के भीतर हैं, और आपका इलाक़ा व पिन कोड खोजने के लिए वह OpenStreetMap को भेजी जाती है। हम लोकेशन को आपके ऑर्डर या अकाउंट के साथ सहेजते नहीं।"],
      ["राय", "आप किसी उत्पाद पर राय दें तो आपका पहला नाम, रेटिंग और शब्द सबको दिखते हैं। अकाउंट हटाने पर ये भी हट जाते हैं।"],
      ["क्यों", "आपका ऑर्डर लेने, पहुँचाने और साइन इन के लिए। हम यह जानकारी न बेचते हैं, न विज्ञापन में इस्तेमाल करते हैं।"],
      ["ऑर्डर की सूचना", "हर नए ऑर्डर की सूचना मिल को Telegram पर भेजी जाती है, जिसमें आपका नाम, फ़ोन नंबर, डिलीवरी का पता और आपका ऑर्डर होता है।"],
      ["कहाँ", "इस दुकान और उसके डेटाबेस को चलाने वाली सेवाओं पर। कुछ उत्पाद फ़ोटो दूसरी वेबसाइटों से आती हैं, जिन्हें आपका नेटवर्क पता दिखता है। संपर्क पेज का नक्शा Google से आता है, जो अपनी कुकी रख सकता है।"],
      ["कुकी", "एक कुकी आपको साइन इन रखती है। कार्ट, भाषा और साइन आउट के बाद आपका फ़ोन नंबर आपके अपने फ़ोन में याद रहता है।"],
      ["अकाउंट हटाना", "साइन इन करें, अकाउंट खोलें और अकाउंट हटाएँ चुनें। आपका अकाउंट, नाम, फ़ोन और पता हट जाता है। पुराने ऑर्डर की वस्तुएँ और रक़म मिल के रिकॉर्ड में आपकी जानकारी के बिना रहती हैं।"],
    ],
  ];
</script>

<div class="wrap narrow">
  <div class="head"><h1>{t("privacy")}</h1></div>
  {#each TEXT[lang.hi ? 1 : 0] as [title, body]}
    <h3>{title}</h3>
    <p class="note" style="margin: 0.25rem 0 1.25rem">{body}</p>
  {/each}
  <p><a href="/profile" use:link>{t("account")}</a> · <a href={TEL}>{PHONE}</a></p>
</div>
