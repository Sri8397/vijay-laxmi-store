# Vijay Laxmi Oil & Flour Mill

Online shop for the mill in Patratu, Jharkhand: oils, flours and spices, with home delivery or store pickup, in English and Hindi, by day or night.

**Stack:** Svelte 5 with Vite, a plain Node.js server with no framework, and [Turso](https://turso.tech) (hosted SQLite) as the database.

## Run it

Node.js 22.13 or newer.

```sh
npm install
cp .env.example .env    # set the admin phone number and password
npm start               # builds, then serves; reads .env
```

Open <http://127.0.0.1:3600>. Without Turso settings the data is kept in `saved/shop.db`.

`npm test` checks ordering, stock, accounts and the admin, then throws bad and hostile values at every input. It needs no network.

People sign up and sign in with their mobile number and a password. The shop does not send a code to check the number is theirs; if someone else has used it, the mill sets a new password for its real owner.

Limits worth knowing: an account can have 5 orders in progress, a new password cannot be only numbers or a common word, and repeated sign-in or sign-up attempts are slowed down.

## Before you open the shop

- **Check the oil prices.** Mustard oil (₹220) comes from the mill's preview site. Groundnut, flaxseed, yellow mustard and sesame come from labels in an older shelf photo, so they may be out of date. All are listed as 1 L with a stock of 50.
- **The 5 L sizes, virgin coconut oil and almond oil have sample prices** and are shown. Correct or hide them at `/admin`, which has its own sign in.
- **500 ml coconut oil, flours and spices are hidden.** Their prices are samples. Edit each on the admin's Products page, then switch on **In shop**.
- **Photos:** the oil photos in `web/static/products` show the old price stickers. The logo and mustard bottle load from the preview site's file host. To replace one, edit the product and choose a picture from the gallery or take one. New photos are shrunk and kept in the database.

## Put it online

1. Create a free account at [turso.tech](https://turso.tech) and a database near India.
2. Copy the database URL (`libsql://…`) and create a token for it.
3. On [Render](https://render.com), choose **New**, **Blueprint**, pick this repository, and enter the Turso URL and token, and the admin phone number and password.

Turso's free plan (December 2026): 5 GB, 500 million rows read and 10 million written a month, no card. Render's free server sleeps after 15 minutes without visitors and takes about a minute to wake; the data is safe in Turso.

## Android app (Play Store)

The app is this site, installed: there is no second codebase. Changes to the site reach the app without a new upload.

1. Put the site online (above). Note its address.
2. Open [PWABuilder](https://www.pwabuilder.com), enter the address, choose **Package for stores**, then **Android**. Pick a package ID such as `in.vijaylaxmi.shop` and download the package. Keep the signing key and its passwords safe: updates need them.
3. In Play Console, create the app and upload the `.aab` file.
4. In Play Console under **App integrity**, copy the SHA-256 of the app signing key. Set `ANDROID_PACKAGE` and `ANDROID_CERT_SHA256` on the host (add the upload key's SHA-256 too, separated by a comma, to test the downloaded APK). Without this the app shows a browser bar.
5. Store listing: privacy policy `https://your-site/privacy`, and the same page for account deletion. Play also asks for screenshots, a 512 px icon (`web/static/icon-512.png`), a 1024 × 500 banner and the data safety form (declare location: used to check the delivery range and shared with OpenStreetMap to look up the area; not stored).

A personal developer account created after 13 November 2023 must first run a [closed test with 12 testers for 14 days](https://support.google.com/googleplay/android-developer/answer/14151465) before going live.

## What it does

| | |
| --- | --- |
| Customers | Sign up, cart, checkout, order history, cancel before the mill confirms |
| Delivery | Free within 2 km of the mill (checked against the phone's location, required for delivery), 7–8 PM; after 5 PM or on Sunday it goes the next working day |
| Payment | Cash on delivery or at pickup. No online payment |
| Admin | Orders (confirm, send out, complete, cancel) products (add, edit, hide, delete) and customers (set a new password) |

A customer who forgets their password calls the mill, and the admin sets a new one on the **Customers** page. Customers can change their own on the **Account** page. There is no order notification yet: check the dashboard for new orders.
