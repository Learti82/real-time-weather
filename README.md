# Real-Time Weather ("Weather Now")

A native Android weather app for the **Xiaomi 14 Pro (HyperOS, Android 14+)**. Its layout and
features follow the built-in ColorOS Weather app, but all of the code, icons and artwork are
original. It is **100% free**: no API keys, no accounts, no ads, no analytics, no Firebase and no
Google Play Services. All data comes from [Open-Meteo](https://open-meteo.com/).

There's also a **web version (installable PWA)** in [`web/`](web/) with the same look, data,
icons and languages. It can be hosted for free on Vercel. See [Web app (PWA) and Vercel](#web-app-pwa-and-vercel).

| Clear night | Sunny day | Rain | Snow | Thunderstorm |
|---|---|---|---|---|
| ![](docs/screenshots/main_clear_night.jpg) | ![](docs/screenshots/main_sunny_day.jpg) | ![](docs/screenshots/main_rain_day.jpg) | ![](docs/screenshots/main_snow_day.jpg) | ![](docs/screenshots/main_thunderstorm.jpg) |

<details><summary>Full main screen, Albanian + °F, icon set</summary>

![](docs/screenshots/main_all_cards.jpg) ![](docs/screenshots/main_albanian_fahrenheit.jpg) ![](docs/screenshots/icons.jpg)

</details>

> The screenshots are rendered by the real Compose UI in a unit test (`MainScreenRenderTest`) from
> recorded Open-Meteo data for Peja, so they always match the code. The particle animation is
> frozen in these images.

## Features

- **Main screen (ColorOS-style):** city name with a location pin, swipe left/right between saved
  cities, page dots, a huge current temperature, and the line
  `Condition  min° / max°  Air quality: NN – Level`.
- **Animated background:** the full-screen gradient changes with the weather and day/night (blue/purple
  for sunny days, deep navy at night, grey-blue for rain, pale for snow, dark violet for storms). It
  has a slowly drifting light plus rain, snow, sleet, cloud, fog, star and lightning particles. The
  animation pauses when the app isn't visible and respects the system "remove animations" setting.
- **Pollen pill:** Very low / Low / Moderate / High, based on the highest of alder, birch, grass,
  mugwort, olive and ragweed pollen today.
- **24-hour card:** horizontal scroll with time, icon, rain chance and a temperature curve.
  Sunrise and sunset are inserted at their exact minutes (e.g. 16:05).
- **15-day card:** Today / Tomorrow / weekday, date, icon, rain probability, min°/max° and a range bar.
- **Detail grid:** feels like, humidity, wind (speed, compass and a rotating arrow, gusts), UV index,
  pressure, visibility, sunrise/sunset arc, precipitation.
- **Air quality card:** European AQI with the official coloured scale, PM2.5, PM10, O₃, NO₂.
- **Real time:** fetches fresh data every time the app opens and on pull-to-refresh, re-fetches every
  15 minutes while it's visible, and refreshes in the background every 30 minutes (WorkManager).
  It shows "Updated X min ago", and when you're offline it shows the cached data with a note.
- **Location:** the GPS city is detected on first launch using Android's `LocationManager`. Its name
  comes from the nearest Open-Meteo geocoding result to your coordinates. You can also search for,
  add, remove and reorder cities. If location isn't available, the app falls back to Peja, Kosovo
  (42.66, 20.29).
- **Widgets (Glance):** a 4×2 widget (city, temperature, condition, min/max, 4-hour mini forecast) and a
  2×2 compact widget. Tapping either opens the app.
- **Severe weather notifications (optional):** temperature below −10 °C, gusts above 60 km/h, heavy rain
  or snow, freezing rain and thunderstorms, each sent at most once per day.
- **Units:** °C by default (°F toggle in Settings), km/h, hPa.
- **Languages:** English and Albanian (Shqip). On Android 13+ you can choose the language per app.
- **HyperOS onboarding:** a one-time screen with buttons that open **Autostart** and **Battery saver
  ("No restrictions")** using Xiaomi intents, with a safe fallback to the standard Android screens.

## Tech stack

Kotlin · Jetpack Compose (Material 3) · MVVM · Hilt · Retrofit + kotlinx.serialization · Room (offline
cache) · DataStore (settings) · WorkManager · Glance (widgets) · platform `LocationManager`.
minSdk 29, targetSdk 35, compileSdk 36. AGP 8.13, Kotlin 2.2, Gradle 8.14.

## Project structure

```
app/src/main/java/com/realtimeweather/app/
├── WeatherApp.kt, MainActivity.kt     Hilt application (+ WorkManager config), single activity
├── core/weather/WeatherCodes.kt       ← ONE place: WMO code → label, day/night icon, scene, gradient,
│                                         particles, widget background, severity
├── core/weather/Scales.kt             European AQI bands, pollen, UV, compass
├── core/format/                       °C/°F, number and time formatting
├── data/remote/                       Retrofit APIs (forecast, air-quality, geocoding), DTOs, mappers
├── data/local/                        Room: cities + cached weather (JSON)
├── data/settings/                     DataStore settings
├── data/location/                     LocationManager provider, Geocoder → nearest Open-Meteo name
├── data/repository/                   CityRepository, WeatherRepository (cache-first), WeatherRefresher
├── domain/                            Models, hourly timeline (sunrise/sunset), pollen, alert rules
├── ui/main/                           Pager, pull-to-refresh, all cards
├── ui/background/                     Animated gradient + particles
├── ui/cities/ ui/settings/ ui/onboarding/
├── widget/                            Glance 4×2 and 2×2 widgets
├── work/                              30-minute background refresh
├── notify/                            Severe-weather notifications
└── xiaomi/                            Autostart / battery-saver intents with fallbacks
app/src/test/                          Unit tests + recorded API responses (fixtures/)
web/                                   Web version (PWA): index.html, js/, css/, sw.js, manifest
vercel.json                            Serves web/ on Vercel (no build step)
tools/generate_icons.py                Generates the original icons (Android vectors + web SVG/PNG)
```

## Building

Requirements: JDK 17 or newer (21 recommended) and the Android SDK (platform 36). Android Studio
already includes both.

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

To build a smaller, smoother **minified release APK** (signed with the same key, so it installs the same way):

```bash
./gradlew assembleRelease
```

That one lands in `app/build/outputs/apk/release/app-release.apk`.

To run the unit tests (API parsing against real recorded responses, WMO mapping, the
timeline with sunrise/sunset, alert rules, units, and a UI render test):

```bash
./gradlew testDebugUnitTest
```

Every push to `main` also builds both APKs on GitHub Actions. Open the **Actions** tab, pick the latest
run and download `real-time-weather-release` (or `-debug`) under *Artifacts*.

> **Signing:** `app/debug.keystore` is committed on purpose. It's a throw-away key (password
> `android`), and sharing it means every build (your PC, CI) has the same signature, so a newer APK
> installs over an older one without losing your saved cities. If you ever publish the app, use your
> own release key.

## Installing on the Xiaomi 14 Pro

### Option A: copy the APK (no computer tools needed)

1. Get the APK: build it as above, or download it from GitHub Actions → latest run → *Artifacts*
   (the download is a zip, so unzip it to get the `.apk`).
2. Copy the APK to the phone (USB file transfer, Google Drive, Telegram "Saved messages", and so on).
3. On the phone, open **Files** (File Manager), tap the APK and allow **Install unknown apps** for that app
   when HyperOS asks. If HyperOS offers a security scan, let it finish, then tap **Install**.

### Option B: USB debugging with adb

1. **Settings → About phone** → tap **OS version** 7 times to unlock Developer options.
2. **Settings → Additional settings → Developer options**: turn on **USB debugging**, and also
   **Install via USB** (Xiaomi requires this; it may ask you to sign in to a Xiaomi account and have a SIM inserted).
3. Connect the phone, accept the "Allow USB debugging?" prompt, then run:

   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   `-r` keeps your data when updating. You can also run `./gradlew installDebug`.

### First launch: keep it alive on HyperOS

HyperOS aggressively stops background apps. The one-time setup screen has buttons for both of these
settings, and you can reopen it later from Settings → *Show the setup guide again*:

1. **Location → Allow.** Your city is detected automatically. Without it, Peja is shown.
2. **Notifications → Allow** for severe-weather alerts.
3. **Autostart → Open** and switch the app on.
4. **Battery saver → Open** and choose **No restrictions**.

Optionally, open Recent apps, long-press the app's card and tap the **lock** icon so HyperOS doesn't clear it.

### Adding the widgets

Long-press an empty spot on the home screen → **Widgets** → search for **Weather Now** → pick **4×2**
or **2×2**. The widgets show the first city in your list (the GPS city when there is one) and update
after each refresh.

## Web app (PWA) and Vercel

`web/` contains a static web version of the app: plain HTML, CSS and JavaScript modules, with no
build step and no dependencies. It has the same features as the Android main screen:

- City pager with dots, the big temperature and the condition / min–max / AQI line
- Animated gradient with particles
- Pollen pill, 24-hour strip with sunrise/sunset and temperature curve, 15-day list, detail grid, AQI card
- City search, add, remove and reorder; browser geolocation for "My location"; Peja as the fallback
- Pull-to-refresh, refresh on open and every 15 minutes while visible, "Updated X min ago"
- °C/°F, and English or Albanian

It's a **Progressive Web App**:
- A web manifest with regular and maskable icons, so you can install it to the home screen.
- A service worker that makes it work **offline**. It caches the app itself and the last Open-Meteo
  responses, and shows "Offline – showing saved data".
- On Chrome, an installed copy also refreshes the saved forecasts in the background about every 30 minutes (Periodic Background Sync).

The web version has no home-screen widgets and no Xiaomi autostart/battery settings; those need the native Android app.
The browser has no reverse geocoder, so your GPS city is labelled "My location".

**Deploying on Vercel:** import the GitHub repo. The root [`vercel.json`](vercel.json) tells Vercel to serve
the `web/` folder as-is (no build step), so you don't need to change any settings. Vercel deploys the `main` branch to
your production URL. Every other branch or pull request gets its own preview URL.

**Installing the PWA on the phone:** open the site in Chrome → menu ⋮ → **Install app** (or use the
Install button in the app's Settings). On iPhone, use Safari → Share → **Add to Home Screen**.

**Running locally:** any static server works, for example:

```bash
cd web && python3 -m http.server 8080
```

Then open http://localhost:8080. Service workers need `localhost` or HTTPS.

The web icons are generated from the same geometry as the Android icons: `python3 tools/generate_icons.py` writes both.

## Data sources

| What | Endpoint |
|---|---|
| Forecast (current, hourly, 16 days) | `https://api.open-meteo.com/v1/forecast` |
| European AQI, PM2.5, PM10, O₃, NO₂, pollen | `https://air-quality-api.open-meteo.com/v1/air-quality` |
| City search / location naming | `https://geocoding-api.open-meteo.com/v1/search` |

Temperatures are always fetched in °C and converted on the device, so switching to °F needs no
network. Pollen is only available in Europe during pollen season; elsewhere the pollen pill is hidden.

Weather data by [Open-Meteo.com](https://open-meteo.com/), licensed under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Privacy

No account, no ads, no analytics, no tracking SDKs. The only network calls go to the three
Open-Meteo endpoints above, with the coordinates of your saved cities. Background location is never
requested; the background refresh reuses the last known location.

## License

MIT, see [LICENSE](LICENSE). The icons are original and covered by the same license, see
[ICONS-LICENSE.md](ICONS-LICENSE.md). The app is not affiliated with OPPO, ColorOS or Xiaomi.
