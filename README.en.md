# tvhistory for Android TV

[Русский](README.md) · **English** · [العربية](README.ar.md)

[![Latest release](https://img.shields.io/github/v/release/korobcov/tvhistory)](https://github.com/korobcov/tvhistory/releases/latest)

**tvhistory** is a fast, clean home screen (launcher) for Android TV and Google TV boxes.

No ads, banners, or clutter — just your apps, **Continue Watching**, **Favourites**, a clock with detailed weather, and easy TV / HDMI-CEC input switching.

![Launcher home screen](docs/screenshots/launcher.png)

---

## Install (2 minutes)

1. Download the latest **`tvhistory-….apk`** from [Releases](https://github.com/korobcov/tvhistory/releases/latest).
2. Copy the APK to a USB stick and open it on your TV with any file manager (or send it with *Send Files to TV*).
3. Confirm installation (you may need to allow installs from that source once).
4. Open the app and **grant TV listings access** on first launch so your movies and shows can appear.
5. To make it your Home screen, open **`◆ tvhistory` → System → Set as default home screen** and choose `tvhistory`.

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

Press **`OK`** on any poster to open a full-screen title page with a scrollable overview, progress bar, and **Open in …** button.

![Title page](docs/screenshots/title-page.png)

The **All apps** tile at the end of the top row opens every installed app in a clean centred grid.

![All apps](docs/screenshots/launcher-all-apps.png)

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

Open **`◆ tvhistory`** in the top-right corner for 4 clear sections:

- **Home screen** — **themed online default background** (Bing Photo of the Day, Cinema backdrops, Nature, Space, Night city, Mountains, Ocean, Minimalism, or dark), custom wallpaper, backdrop dimming, weather & city, weather provider, "TV & inputs" button mode, language (Russian / English / Arabic with RTL), 6 colour themes, poster size.
- **Apps & shelves** — app order and visibility, Continue Watching / Favourites toggles, sorting, Kinopoisk ad filter.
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
4. Enter it at: **`◆ tvhistory` → Home screen → Yandex Weather key**.

*Yandex Weather responses are cached for **6 hours** to stay well within free limits. Without a key, Auto mode uses Yr.no (MET Norway), Open-Meteo, or wttr.in.*

### 2. OMDb (IMDb, Rotten Tomatoes & Metacritic ratings)

1. Open [omdbapi.com/apikey.aspx](https://www.omdbapi.com/apikey.aspx).
2. Select **`FREE! (1,000 daily limit)`**, enter your email, name, and a short note (e.g. `Personal Android TV app`).
3. Click the activation link in your email.
4. Enter it at: **`◆ tvhistory` → Metadata & network → OMDb key**.

---

## FAQ

- **Why do some apps show rows and others don't?**
  tvhistory reads what apps publish to Android TV (Kinopoisk, Lampa, Plex, YouTube, TorrServe, etc.). Other apps still appear in the top app shelf for quick launching.
- **How do I switch back to the stock TV launcher?**
  Open TV Settings → *Apps* → *tvhistory* → *Open by default* → *Clear defaults*, then press **Home**.
- **Does it work if TMDB is blocked by my ISP?**
  Yes — requests and posters automatically fall back to mirrors (`apitmdb.cub.red`, `imagetmdb.com`, etc.), or you can set your own proxy in Settings.
- **Supported devices:** Android TV / Google TV, Android 5.0+.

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
