<div align="center">
  <img src="app/src/main/res/drawable/img_tideway_icon_1796170213610.jpg" alt="Tideway App Icon" width="112" height="112" style="border-radius: 24px;" />

  # Tideway

  **Real-time coastal tides, weather & sunrise/sunset, UV safety, and beach water quality for Android.**

  ![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)
  ![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
  ![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%7C%20M3-2DD4BF?style=flat-square)
  ![Min SDK](https://img.shields.io/badge/Min%20SDK-24%2B-0B6E7F?style=flat-square)
  ![License](https://img.shields.io/badge/License-MIT-94A3B8?style=flat-square)

  *Built with an offline-first architecture, interactive touch-scrubbable Canvas charts, and zero API keys required.*
</div>

---

## Screenshots

<p align="center">
  <table>
    <tr>
      <td align="center" width="33%">
        <img src="docs/screenshots/tides.jpg" alt="Tideway Tides Screen" width="260" /><br />
        <sub><b>Tides</b> — Live height, extremes &amp; 48h curve</sub>
      </td>
      <td align="center" width="33%">
        <img src="docs/screenshots/uv.jpg" alt="Tideway UV &amp; Sun Safety Screen" width="260" /><br />
        <sub><b>UV &amp; Sun</b> — Cloud attenuation &amp; skin safety</sub>
      </td>
      <td align="center" width="33%">
        <img src="docs/screenshots/water.jpg" alt="Tideway Water Quality Screen" width="260" /><br />
        <sub><b>Water Quality</b> — Beaches, favorites &amp; VCH</sub>
      </td>
    </tr>
  </table>
</p>

## Overview

**Tideway** brings together coastal hydrographic tides, full local weather with sunrise & sunset tracking, UV & atmospheric attenuation forecasts, and beach water quality into a single distraction-free Material 3 Android app. It works for **any location worldwide**—supporting live city search, device location detection, and automatic local timezones—while surfacing official **Vancouver Coastal Health (VCH)** beach water quality exclusively when viewing the Metro Vancouver area.

Designed for swimmers, paddlers, beachgoers, and coastal commuters, Tideway renders instantaneously from its local Room cache and refreshes silently in the background so conditions remain readable even at low-signal beaches.

---

## Key Features

### Global Location Picker & Favorites
- **Search Anywhere**: Live worldwide city and coastline search powered by Open-Meteo Geocoding, plus one-tap **Use Current Location** and curated coastal quick-picks.
- **Saved Favorites**: Star any city or coastline from the top bar or picker to keep your favorite locations pinned at the top across restarts.
- **Automatic Local Timezones**: Tide curves, solar windows, lunar rise/set, and footer clocks automatically adapt to each location's IANA timezone.

### Tides, Swell & Moon Phase
- **Multi-Provider Global Tides**: Automatically resolves official **DFO Canada** stations across Canada (including Point Atkinson `07795`), official **NOAA CO-OPS** stations across the United States, and **Open-Meteo Marine** sea-level predictions for coastlines worldwide.
- **Live Interpolated Tide Height**: Continuous water height with Rising/Falling indicator, vertical datum label, and live countdown to the next High or Low tide.
- **Next Extremes & Sparklines**: Dedicated bento tiles for approaching High and Low tides with custom Canvas `TideMiniCurve` sparklines and daily tidal range.
- **Interactive 48-Hour Tide Curve**: Smooth GPU-accelerated Canvas chart with water-height gradient fills, extrema dots, synchronized **Now** marker, and horizontal touch scrubbing.
- **Ocean Swell, Wave Period & Sea Temp**: Global marine swell height, wave period quality (*Groundswell / Mid-Period / Wind Swell*), directional compass bearing, and sea surface temperature.
- **Moon Phase & Spring/Neap Tides**: Custom Canvas lunar disc showing live illumination, moonrise/moonset times, and whether today's tidal range is amplified (*Spring Tide*) or gentler (*Neap Tide*).

### Weather & Sunrise / Sunset
- **Dynamic Weather Imagery**: Custom coastal hero backdrops with subtle animated rain, snowfall, sunlit glow, or twinkling stars tailored to live weather conditions and temperature.
- **Live Conditions & Feels Like**: Current temperature, apparent temperature, today's high/low, and day/night WMO condition summaries.
- **Sunrise, Sunset & Lunar Cycle**: Custom Canvas horizon arc displaying live solar progress, exact sunrise and sunset times, daylight duration, and countdown—paired with live moon phase and moonrise/moonset.
- **24-Hour & 7-Day Forecasts**: Scrollable hourly outlook with precipitation probabilities and a 7-day forecast with thermal range bars.
- **Atmospheric Telemetry**: Bento metric tiles for wind & gusts, rain chance & cloud cover, relative humidity, and barometric pressure (`hPa` / `inHg`).

### UV & Sun Safety
- **Real-Time UV Index & EPA Scale**: Dynamic 5-tier color coding (*Low → Moderate → High → Very High → Extreme*) alongside daily peak UV and anticipated peak time.
- **Cloud Cover & Clear-Sky Attenuation**: Compares live cloud-attenuated UV against clear-sky UV predictions.
- **Fitzpatrick Skin Type Calculator (Types I–VI)**: Interactive selector persisted in DataStore that dynamically computes safe unshaded exposure minutes.
- **Interactive Daylight UV Curve**: Scrubbable bell-curve forecast overlaid with a dashed clear-sky comparison curve.

### Water Quality & Beaches *(Vancouver, BC Only)*
- **Location-Aware Tab**: Automatically appears when your selected location is within the Metro Vancouver / Burrard Inlet / North Shore region and stays hidden elsewhere.
- **Swim Safety Status**: Glanceable status banners (*Safe for Swimming*, *Advisory*, *Closed*, or *Off-Season Monitoring*) paired with Health Canada *E. coli* threshold context (`200 CFU / 100 mL`) and one-tap **Verify on VCH** portal links.
- **Live Sea Conditions**: Real-time sea surface temperature, surface swell height, salinity profile, and Vancouver-date sampling recency.
- **Searchable Beach Directory & Favorites**: Instant filtering and quick-star favorites across 12 Vancouver & North Shore beaches (Kitsilano, English Bay, Jericho, Spanish Banks, Third Beach, Sunset Beach, Locarno, Second Beach, Trout Lake, Ambleside, Deep Cove, and Sandy Beach on Bowen Island).

### Adaptive & Native Polish
- **Pacific Coastal Adaptive Theme**: Custom Light (*Coastal Fog*) and Dark (*Deep Ocean Slate*) palettes with System/Light/Dark switching.
- **Instant Unit Conversion**: Toggle seamlessly between Metric (`m`, `°C`, `km/h`, `hPa`) and Imperial (`ft`, `°F`, `mph`, `inHg`) across all cards and chart axes.
- **Customizable Bottom Menu**: Drag-and-drop or tap arrows in **Display & Units** to reorder your bottom navigation tabs in any order.
- **Shareable Conditions Card**: One-tap share preview that renders a coastal snapshot PNG (or clean text summary) of current tides, weather, swell, sunset, and moon phase via Android's native Share Sheet.
- **Responsive Form Factors**: Bottom `NavigationBar` on phones and `NavigationRail` with centered max-width content on tablets and foldables.

---

## Live Public Data Sources (No API Keys Required)

| Data Stream | Provider | Details |
| :--- | :--- | :--- |
| **Global Location Search** | [Open-Meteo Geocoding API](https://open-meteo.com/en/docs/geocoding-api) | Worldwide city/coast lookup with coordinates and IANA timezones |
| **Canada Tide Predictions** | [Fisheries and Oceans Canada (DFO IWLS API)](https://api-iwls.dfo-mpo.gc.ca/) | Nearest operating Canadian tidal station (`wlp` & `wlp-hilo`), including Point Atkinson `07795` |
| **US Tide Predictions** | [NOAA CO-OPS Tides & Currents API](https://api.tidesandcurrents.noaa.gov/) | Nearest US tidal station predictions (`MLLW`, 15-min & `hilo`) |
| **Global Coastal Sea Level & Swell** | [Open-Meteo Marine API](https://open-meteo.com/en/docs/marine-weather-api) | Global `sea_level_height_msl`, `sea_surface_temperature`, and `wave_height` |
| **Weather, UV, Wind & Solar** | [Open-Meteo Forecast API](https://open-meteo.com/) | Worldwide current weather, 24h hourly & 7-day forecasts, `sunrise`/`sunset`/`daylight_duration`, `uv_index`, `cloud_cover`, `pressure_msl`, and wind gusts |
| **Vancouver Beach Water Quality** | [Vancouver Coastal Health (VCH)](https://www.vch.ca/en/service/public-beach-water-quality) | Shown exclusively in the Vancouver area — advisory checks, seasonal status, and direct report links |

---

## Architecture

```text
Jetpack Compose UI (Material 3 · Adaptive NavigationBar / NavigationRail · Custom Canvas Charts)
        │  collectAsStateWithLifecycle
        ▼
TidewayViewModel (Reactive StateFlow · 30s Vancouver Clock Ticker · Pull-to-Refresh)
        │
        ▼
Offline-First Repositories (TideRepository · UvRepository · WaterQualityRepository)
   ├── Local Cache: Room SQLite (TidePoints, TideExtremes, UvHourly, BeachWater, SyncMetadata)
   ├── Preferences: Jetpack DataStore (UnitSystem, ThemePreference, SkinType, SelectedBeach)
   └── Network: Retrofit + OkHttp + Moshi (DFO IWLS · Open-Meteo Forecast & Marine · VCH)
```

---

## Getting Started

### Prerequisites
- **Android Studio** Ladybug or newer (AGP 9.x / Kotlin 2.4)
- **JDK 11+**
- **Android SDK 36** (minimum device API 24 / Android 7.0)

### Build & Run
1. Clone the repository:
   ```bash
   git clone https://github.com/<your-username>/<your-repo>.git
   cd <your-repo>
   ```
2. Open the project in **Android Studio** and sync Gradle, or build from the command line:
   ```bash
   gradle :app:assembleDebug
   ```
3. Run unit tests:
   ```bash
   gradle :app:testDebugUnitTest --tests com.example.ExampleUnitTest
   ```

> **Note:** No API keys or `.env` configuration are needed to run the app—all marine, tide, UV, and water-quality feeds use open public endpoints.

---

## Automated APK Releases (GitHub Actions)

This repository includes a ready-to-use GitHub Actions workflow ([`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml)) that tests, builds, and publishes an installable `.apk` directly to **GitHub Releases**:

- **Push / publish to `main` (or `master`)**: Automatically runs tests, builds the APK, and publishes a new latest release (`v1.0.<run_number>`).
- **Push a custom version tag** (e.g., `git tag v1.2.0 && git push origin v1.2.0`), **or**
- Open the **Actions** tab on GitHub, select **Build & Release Android APK**, and click **Run workflow**.

By default it builds immediately with zero secrets required. To sign official release builds instead, add three repository secrets under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64` — Base64-encoded `.jks` keystore (key alias `upload`)
- `STORE_PASSWORD` — Keystore password
- `KEY_PASSWORD` — Key password

---

## GitHub Pages Showcase

A static project landing page is included in [`docs/index.html`](docs/index.html). To publish it on GitHub Pages:
1. Open your repository **Settings → Pages**.
2. Under **Build and deployment**, select **Deploy from a branch**.
3. Choose your default branch and the **`/docs`** folder, then click **Save**.

---

## Marine Safety Disclaimer

Tideway is provided as a supplemental coastal conditions reference. Always consult official [Fisheries and Oceans Canada](https://www.tides.gc.ca/) charts for marine navigation and verify active swimming advisories directly with [Vancouver Coastal Health](https://www.vch.ca/en/service/public-beach-water-quality) before entering the water.

---

## License

Released under the [MIT License](LICENSE).
