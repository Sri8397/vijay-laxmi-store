<h1 align="center">
  <img src="docs/banner.jpg" alt="Vijay Laxmi Oil &amp; Flour Mill, Patratu" width="100%">
</h1>

<p align="center">
  <a href="https://vijay-laxmi-store.onrender.com"><b>Open the shop</b></a>
  &nbsp;·&nbsp;
  <a href="#run-it">Run it</a>
  &nbsp;·&nbsp;
  <a href="#features">Features</a>
  &nbsp;·&nbsp;
  <a href="#how-it-works">How it works</a>
  &nbsp;·&nbsp;
  <a href="#build-and-test">Build and test</a>
  &nbsp;·&nbsp;
  <a href="#host-it">Host it</a>
  &nbsp;·&nbsp;
  <a href="#android-app">Android app</a>
  &nbsp;·&nbsp;
  <a href="#data-and-credits">Data and credits</a>
</p>

<p align="center">
  The online shop of an oil and flour mill in Patratu, Jharkhand.<br>
  Oils, flours and spices, delivered within 2 km or collected at the mill, in English and Hindi.
</p>

<p align="center">
  <a href="https://vijay-laxmi-store.onrender.com"><img src="https://img.shields.io/badge/Open-The%20shop-eab93f?style=for-the-badge&labelColor=2a2110" alt="Open the shop"></a><br>
  <sub>It runs on a free server that sleeps when nobody is visiting, so the first page can take about a minute.</sub>
</p>

![The shop page, with bottles of mustard, groundnut, flaxseed and sesame oil](docs/shop.jpg)

## Run it

You need [Node.js](https://nodejs.org) 22.13 or newer.

```sh
git clone https://github.com/Sri8397/vijay-laxmi-store.git
cd vijay-laxmi-store
npm install
cp .env.example .env    # set ADMIN_PHONE and ADMIN_PASSWORD
npm start
```

Then open <http://127.0.0.1:3600>. Without Turso settings the data is kept in `saved/shop.db`, so there is nothing else to set up.

### Settings

`npm start` reads these from `.env`. On a host, set them there.

| Variable | What it does |
| --- | --- |
| `ADMIN_PHONE`, `ADMIN_PASSWORD` | The admin's sign-in. Changing the password here and restarting resets it |
| `TURSO_DATABASE_URL`, `TURSO_AUTH_TOKEN` | A hosted [Turso](https://turso.tech) database, in place of the local file. Required on Render |
| `PORT` | The port to use. The default is `3600` |
| `HOST` | The address to listen on. The default, `127.0.0.1`, is for this computer only; a hosted copy needs `0.0.0.0` |
| `SITE_URL` | The public address, such as `https://example.com`. Render sets its own |
| `SAVED_DIR` | The folder for the local database. The default is `saved` |
| `ANDROID_PACKAGE`, `ANDROID_CERT_SHA256` | For the [Android app](#android-app) |

## Features

| | |
| --- | --- |
| **Sign-in** | Mobile number and password |
| **Cart and checkout** | Three steps: details, payment, confirm |
| **Delivery** | Free within 2 km of the mill, 7–8 PM. Order by 5 PM for the same day; the mill is closed on Sundays |
| **Location check** | Home delivery needs the phone's location, to confirm it is within range |
| **Pickup** | Collect at the mill |
| **Payment** | Cash on delivery or at pickup. Online payment is marked *coming soon* |
| **Orders** | A receipt with a QR code that can be saved as a picture, and cancelling before the mill confirms |
| **Reviews** | Customers can rate what has been delivered to them |
| **Admin** | Orders, products with photos from the gallery or camera, and customer password resets |
| **Languages** | English and Hindi |
| **Night mode** | The truck switch in the header |

| Order receipt | Products, for the admin |
| --- | --- |
| ![An order with its QR code, status steps and total](docs/order.jpg) | ![The admin's product cards with price, stock and an In shop switch](docs/admin-products.jpg) |

| Night mode, in Hindi |
| --- |
| ![The shop page in Hindi with the dark theme](docs/night-hindi.jpg) |

## How it works

The front end is [Svelte 5](https://svelte.dev), built with [Vite](https://vite.dev). A small Node.js server with no framework serves it and answers the API. The data is SQLite: a local file on your computer, or [Turso](https://turso.tech) when hosted.

- **Passwords** are stored as scrypt hashes, and sign-ins as hashed tokens in HttpOnly cookies.
- **QR codes** are drawn by [`qr.js`](web/src/lib/qr.js), with no library.
- **Limits:** 5 orders in progress per account, 8 sign-in tries per number in 10 minutes, and no passwords that are only numbers or a common word.
- **Phone numbers are not verified** by a code. If someone else has used a number, the mill sets a new password for its real owner.
- **Forgotten passwords:** the customer calls the mill, and the admin sets a new one.
- **New orders** send no notification yet, so check the **Orders** page.

## Build and test

`npm start` builds the front end and starts the server. To only build into `dist/`, run `npm run build`.

```sh
npm test
```

The tests check ordering, stock, accounts and the admin, then send bad and hostile values to every input. They need no network.

<details>
<summary>Where things are</summary>

| Path | Contents |
| --- | --- |
| `server.js` | The API and file server |
| `lib` | Accounts, products, orders, reviews and the database |
| `web` | The Svelte front end |
| `scripts` | Tests |
| `saved` | The local database; not in the repository |
| `docs` | The pictures on this page |
| [`render.yaml`](render.yaml) | The Render setup |

</details>

## Host it

[`render.yaml`](render.yaml) sets up a free server on [Render](https://render.com), with the data in a free Turso database.

1. Create an account at [turso.tech](https://turso.tech) and a database near India.
2. Copy its URL (`libsql://…`) and create a token for it.
3. In Render, choose **New**, then **Blueprint**, and pick your copy of this repository.
4. Enter the Turso URL and token, and the admin's phone number and a new password.

Render's free server sleeps after 15 minutes without visitors and takes about a minute to wake. The data is safe in Turso.

<details>
<summary>Before you open the shop</summary>

- **Check the oil prices.** Mustard oil (₹220) comes from the mill's preview site. Groundnut, flaxseed, yellow mustard and sesame come from labels in an older shelf photo, so they may be out of date. All are listed as 1 L with a stock of 50.
- **The 5 L sizes, virgin coconut oil and almond oil have sample prices** and are shown. Correct or hide them on the admin's **Products** page.
- **500 ml coconut oil, flours and spices are hidden.** Their prices are samples. Edit each, then switch on **In shop**.
- **Photos:** the oil photos in `web/static/products` show the old price stickers. To replace one, edit the product and choose a picture from the gallery or take one.

</details>

## Android app

The Play Store app is this site, installed: there is no second codebase, and changes to the site reach the app without a new upload.

<details>
<summary>Publish it on the Play Store</summary>

1. Put the site online (above). Note its address.
2. Open [PWABuilder](https://www.pwabuilder.com), enter the address, choose **Package for stores**, then **Android**. Pick a package ID such as `in.vijaylaxmi.shop` and download the package. Keep the signing key and its passwords safe: updates need them.
3. In Play Console, create the app and upload the `.aab` file.
4. In Play Console under **App integrity**, copy the SHA-256 of the app signing key. Set `ANDROID_PACKAGE` and `ANDROID_CERT_SHA256` on the host (add the upload key's SHA-256 too, separated by a comma, to test the downloaded APK). Without this the app shows a browser bar.
5. Store listing: privacy policy `https://your-site/privacy`, and the same page for account deletion. Play also asks for screenshots, a 512 px icon (`web/static/icon-512.png`), a 1024 × 500 banner and the data safety form (declare location: used to check the delivery range and shared with OpenStreetMap to look up the area; not stored).

A personal developer account created after 13 November 2023 must first run a [closed test with 12 testers for 14 days](https://support.google.com/googleplay/android-developer/answer/14151465) before going live.

</details>

## Data and credits

| What | Source |
| --- | --- |
| Address lookup | © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, through Nominatim |
| Map on the Contact page | Google Maps |
| Fonts | Anek Latin and Anek Devanagari, from [Fontsource](https://fontsource.org) |
| Sample photos for hidden and placeholder products | [Pexels](https://www.pexels.com) |

The shop's name, logo and product photos belong to Vijay Laxmi Oil & Flour Mill.
