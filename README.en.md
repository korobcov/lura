![Lura](docs/banner.png)

# Lura for Android TV

[Русский](README.md) · **English** · [العربية](README.ar.md)

[![Latest release](https://img.shields.io/github/v/release/korobcov/lura)](https://github.com/korobcov/lura/releases/latest)

**Lura** is a fast, clean home screen (launcher) for Android TV and Google TV boxes.

No ads, banners, or clutter — just your apps, **Continue Watching**, **Favourites**, **Search & “Where to watch”**, a clock with detailed weather, and easy TV / HDMI-CEC input switching.

![Launcher home screen](docs/screenshots/launcher.png)

---

## Install (2 minutes)

1. Download the latest **`lura-….apk`** from [Releases](https://github.com/korobcov/lura/releases/latest).
2. Copy the APK to a USB stick and open it on your TV with any file manager (or send it with *Send Files to TV*).
3. Confirm installation (you may need to allow installs from that source once).
4. Open the app and **grant TV listings access** on first launch so your movies and shows can appear.
5. To make it your Home screen, open **`◆ Lura` → System → Set as default home screen** and choose `Lura`.

After that, the app checks for new versions itself and offers in-app updates.

---

## What you get

### Clock & detailed weather

- **Line 1:** weather icon, temperature, and your city (auto-detected or set manually).
- **Line 2:** sky conditions, precipitation in mm (or **no precipitation**), feels-like temperature, wind speed & direction, humidity, and atmospheric pressure.

Text brightness, shadow, and the top gradient keep the header readable on both dark and bright backdrops.

### Your apps, Continue Watching & Favourites

Select an app in the top row to immediately see its **Continue Watching** and **Favourites** shelves plus an item counter below the row.

- Movies and series appear as **vertical 2:3 posters**.
- YouTube videos appear as **wide 16:9 cards**.
- Focusing a card opens a frosted-glass details panel on the right with year, overview, ratings (**TMDB**, **IMDb**, **Rotten Tomatoes**, **Metacritic**), and watch progress over a full-screen TMDB backdrop.

![Details panel and ratings](docs/screenshots/launcher-details.png)

![YouTube 16:9 shelf](docs/screenshots/launcher-youtube.png)

- Long titles (such as anime) show up to 3 lines under the poster and scroll vertically on focus; missing Russian descriptions fall back to AniXart.

Press **`OK`** on any poster to open a full-screen title page with a scrollable overview, progress bar, and **Watch in …** buttons.

![Title page](docs/screenshots/title-page.png)

The **All apps** tile at the end of the top row opens every installed app in a clean centred grid.

![All apps](docs/screenshots/launcher-all-apps.png)

### Search & “Where to watch”

The **Search** button in the header opens a film/TV search:

- **local database** — apps, Continue Watching, Favourites;
- **live TMDB search** — films and series not on your shelves;
- **voice input** and an on-screen keyboard (Russian, English, Arabic, symbols).

![Search](docs/screenshots/search.png)

On the film page the **“Where to watch”** block offers buttons that open the film straight in the right app:

- **“Watch in LAMPA”** — opens the title directly in LAMPA;
- **“Watch in NUM”** — opens the exact title card by TMDB ID;
- **“Watch in FreeZona”** — finds the title via FreeZona's search provider and opens its card directly;
- **“Watch in Kinopoisk”** — when the film is on Kinopoisk;
- **“Watch in Okko”** — when the film is on Okko (needs the RuStore build of Okko);
- **“Watch in Plex”** — when the film is in your Plex library (sign in with a `plex.tv/link` code under Settings → Search → Plex);
- **“Watch in AniXart”** — when the anime is on AniXart;
- **“Search in …”** — search in other installed apps.

Which apps appear in “Where to watch” (and whether the Search button is shown in the header) is set under Settings → Search.

### TV & HDMI-CEC inputs

Click **TV & inputs** in the top bar to switch sources. Connected HDMI-CEC devices show their **device name** as the title (for example, `Yandex.Station`, `PlayStation 4`, `Nintendo Switch`) with the port number and status underneath.

Switching goes through the system TV player, so sleeping devices **wake up automatically** and respond to your TV remote over HDMI-CEC.

![TV and HDMI-CEC inputs](docs/screenshots/launcher-inputs.png)

### Remote controls

| Button | Action |
|---|---|
| **D-pad ← → ↑ ↓** | Move across apps, posters, header buttons, and menus |
| **OK** | Open an app, title page, or switch TV input |
| **Hold OK on an app** | Menu: *Move*, *Hide from shelf*, *App info*, *Uninstall* |
| **Hold OK on a card** | Hide the card from the shelf (undo button appears below) |
| **Back** | Close a dialog/settings and return to where you were |
| **Home** | Return to the launcher home screen |

![App tile menu](docs/screenshots/launcher-app-menu.png)

![Moving an app tile](docs/screenshots/launcher-app-move.png)

### Settings & updates

Open **`◆ Lura`** in the top-right corner for 5 clear sections:

- **Home screen** — **themed online default background** (Bing Photo of the Day, Cinema backdrops, Nature, Space, Night city, Mountains, Ocean, Minimalism, or dark), custom wallpaper, backdrop dimming, weather & city, weather provider, "TV & inputs" button mode, genres (details panel and title page), language (Russian / English / Arabic with RTL), 6 colour themes, poster size.
- **Search** — Search button toggle in header, search scope & background, add year to query, Apps in search, Plex sign-in.
- **Apps & shelves** — **app sorting** (by name / most used / manual), app order and visibility, Continue Watching / Favourites toggles, sorting, Kinopoisk ad filter.
- **Metadata & network** — TMDB language, mirrors/proxies, custom TMDB & OMDb keys, rating toggles, real disk cache size/limit and clear buttons.
- **System** — set as default home screen, update check, startup check toggle, About info.

![Launcher settings](docs/screenshots/settings.png)

![Home and weather settings](docs/screenshots/settings-home.png)

![Cache settings](docs/screenshots/settings-cache.png)

When a new release is out, a frosted-glass dialog shows release notes from [CHANGELOG.md](CHANGELOG.md) (D-pad scrollable) and an **Install** button.

---

## Optional free API keys

The app works **out of the box with no keys**. Optionally you can add:

### 1. Yandex Weather (more accurate for RU/CIS)

1. Open [Yandex Weather for Smart Home](https://yandex.ru/pogoda/b2b/smarthome) (free personal non-commercial tier).
2. Sign in with a Yandex ID (use a separate account if yours was used for commercial Weather API).
3. Confirm your phone number and accept the terms — the key activates in 2–5 minutes.
4. Enter it at: **`◆ Lura` → Home screen → Yandex Weather key**.

*Yandex Weather responses are cached for **6 hours** to stay well within free limits. Without a key, Auto mode uses Yr.no (MET Norway), Open-Meteo, or wttr.in.*

### 2. OMDb (IMDb, Rotten Tomatoes & Metacritic ratings)

1. Open [omdbapi.com/apikey.aspx](https://www.omdbapi.com/apikey.aspx).
2. Select **`FREE! (1,000 daily limit)`**, enter your email, name, and a short note (e.g. `Personal Android TV app`).
3. Click the activation link in your email.
4. Enter it at: **`◆ Lura` → Metadata & network → OMDb key**.

---

## FAQ

- **Why do some apps show rows and others don't?**
  Lura reads what apps publish to Android TV (Kinopoisk, Lampa, FreeZona, Plex, YouTube, TorrServe, etc.). Other apps still appear in the top app shelf for quick launching.
- **How do I switch back to the stock TV launcher?**
  Open TV Settings → *Apps* → *Lura* → *Open by default* → *Clear defaults*, then press **Home**.
- **Does it work if TMDB is blocked by my ISP?**
  Yes — requests and posters automatically fall back to mirrors (`apitmdb.cub.red`, `imagetmdb.com`, etc.), or you can set your own proxy in Settings.
- **Supported devices:** Android TV / Google TV, Android 9+.

---

## What's new

See [CHANGELOG.md](CHANGELOG.md).

<details>
<summary><b>For developers: build from source, ADB & releases</b></summary>

Pure Java (Android Views / Canvas) with no Gradle. Build with `./build.sh` (`aapt2` + `javac` + `d8` + `zipalign` + `apksigner`).

```bash
echo YOUR_TMDB_V3_KEY > tmdb.key
./build.sh            # -> out/app.apk
```

Install over ADB:

```bash
adb connect <device-ip>:5555
adb install -r out/app.apk
adb shell pm grant com.nsof.tvhistory android.permission.READ_TV_LISTINGS
```

GitHub Actions (`.github/workflows/release.yml`) builds and publishes signed APKs automatically when pushing a `vX.Y.Z` tag:

```bash
git tag vX.Y.Z && git push origin vX.Y.Z
```

Contributor & AI agent guidelines live in [AGENTS.md](AGENTS.md).

</details>

## License

MIT — see [LICENSE](LICENSE).
