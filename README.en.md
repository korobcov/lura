# TV History for Android TV

[Русский](README.md) · **English** · [العربية](README.ar.md)

A fast, lightweight **Android TV 10-foot launcher** (and history hub) that turns the home screen and the system **Continue watching** and **Favourites** lists into a clean, ad-free showcase: an app shelf, clock and weather with precipitation, TV inputs, 2:3 movie/series posters, 16:9 YouTube cards, a frosted-glass details panel, and a title page before handing off to the streaming app.

Built for TVs and boxes whose stock launcher is cluttered with banners or hides your own rows. Tested on Android TV 9 (SDK 28, Full HD).

![Launcher home screen](docs/screenshots/launcher.png)

## Home screen and shelves

- **Header with clock & weather**: large time, date, and a single-line weather summary — condition icon, temperature, precipitation type and amount in `mm` (rain, snow, sleet, drizzle, thunderstorm, fog), and city. Location is detected automatically by IP (`ip-api.com` → `ipwho.is` → `geojs.io` → `ipapi.co`) or set manually, with selectable weather providers (`Auto`, `Yandex Weather` with API key, `Yr.no (MET Norway)`, `Open-Meteo`, `wttr.in`).
- **Top menu**: compact frosted-glass pills **TV & inputs**, **TV Settings**, and **tvhistory**. Returning from any header screen (or pressing Down) restores focus to the exact app tile you came from.
- **App shelf**: quick launch for your chosen apps, with a Watch Next / Favourites counter underneath. Long-pressing `OK` on a tile opens **Move** (arrow reorder confirmed by `OK`), **Hide from shelf**, **App info**, and **Uninstall**.
- **All apps grid**: centered 6-column frosted-glass overlay over the dimmed home screen, with a context menu to pin or unpin apps.
- **Content shelves** (`watch_next_program` and `preview_program`): per-app Continue Watching and Favourites rows. Films and series use portrait `2:3` posters while YouTube videos keep `16:9` landscape cards with clean word-boundary title truncation.
- **Right details panel & full-screen backdrop**: focusing a card reveals a frosted-glass details panel with TMDB/IMDb/RT/Metacritic ratings, year, overview, and watch progress over a full-screen TMDB backdrop. Shelves clip cleanly before the panel edge and never slide underneath it.

![Details panel and TMDB backdrop](docs/screenshots/launcher-details.png)

![YouTube 16:9 shelf](docs/screenshots/launcher-youtube.png)

## All apps, app menu and TV inputs

![All apps](docs/screenshots/launcher-all-apps.png)

![TV inputs](docs/screenshots/launcher-inputs.png)

- **TV & inputs** opens as a centered frosted-glass overlay over the dimmed launcher listing the broadcast tuner, HDMI, and AV inputs with active connection indicators.
- **App context menu & move mode**: reorder or hide app tiles right from the remote.

![App context menu](docs/screenshots/launcher-app-menu.png)

![App move mode](docs/screenshots/launcher-app-move.png)

## Title page & deep links

Pressing `OK` on a card (unless "Open service directly" is enabled) opens a full-screen title page in the launcher's frosted-glass aesthetic over the TMDB backdrop: a rounded poster on the left, year and ratings, D-pad scrollable overview, watch-progress bar, and **▶ Open in …** / **Back** buttons (preserving Kinopoisk `kpatv://…?filmId=…` series-page links and Plex resume deep links).

![Title page](docs/screenshots/title-page.png)

- **Works without direct TMDB access**: automatically falls back through mirrors (`apitmdb.cub.red`, `imagetmdb.com`, etc.), or uses custom API/image proxies from Settings.
- **Full localisation**: Russian, English, and Arabic (RTL) for both UI and TMDB metadata.
- **Ad & dead-app filtering**: drops Kinopoisk promo banners and rows from uninstalled apps; hold `OK` on any card to hide it from the shelf.

## Settings

Behind **`◆ tvhistory`** in the top-right corner. A frosted-glass drawer slides in on the right with **4 sections**:

![Launcher settings](docs/screenshots/settings.png)

- **Home screen** — custom wallpaper, TMDB backdrop artwork toggle and dim level (`Low` / `Medium` / `High`), header weather toggle (icon, temperature, sky conditions, precipitation / `no precipitation`, feels-like temperature and wind speed in two compact lines), city (manual or auto by IP), **Weather provider** (`Auto`, `Yandex Weather`, `Yr.no`, `Open-Meteo`, `wttr.in`) and Yandex API key, "TV & inputs" pill mode, UI language, 6 colour themes, poster size, right details panel toggle, and season/episode badge.
- **Apps & shelves** — **App order**, **Apps on the shelf**, Continue Watching / Favourites toggles, which shelf comes first, card sorting (`Recent` / `By title`), and Kinopoisk ad filter.
- **Metadata & network** — TMDB language, proxy mode and active source host, custom TMDB & OMDb keys, custom API/image proxies, rating toggles (`TMDB`, `IMDb`, `Rotten Tomatoes`, `Metacritic`), metadata cache TTL, **Image cache** with real disk size and configurable limit (`128`–`1024 MB`), and **Descriptions cache** with file count and clear button.
- **System** — **Set as default home screen** showing the current default launcher and launching the system home chooser (`ResolverActivity` / `RoleManager` / defaults reset even on Android TV firmwares with `EmptyStubActivity`), update check, startup update toggle, and About info.

![Home and weather settings](docs/screenshots/settings-home.png)

![Image and descriptions cache settings](docs/screenshots/settings-cache.png)

## Where to get API keys (Yandex Weather & OMDb)

### Yandex Weather (optional, accurate weather for RU/CIS)

1. Open [Yandex Weather for Smart Home](https://yandex.ru/pogoda/b2b/smarthome) (free tier for personal non-commercial use; the commercial business portal is paid).
2. Sign in with a Yandex ID (use a separate account if yours was previously registered for commercial Weather API).
3. Confirm your phone number and accept the non-commercial terms — the key appears in your dashboard and activates in 2–5 minutes.
4. Enter it in the app: **`Settings → Home screen → Yandex Weather key`**.

Without a key, `Auto` mode falls back to **Yr.no (MET Norway)**, **Open-Meteo**, and **wttr.in**.

### OMDb (optional, IMDb / Rotten Tomatoes / Metacritic ratings)

1. Open [omdbapi.com/apikey.aspx](https://www.omdbapi.com/apikey.aspx).
2. Select **`FREE! (1,000 daily limit)`**, enter your email, name, and brief use description (e.g., personal Android TV app).
3. Click the activation link sent to your email.
4. Enter the key in the app: **`Settings → Metadata & network → OMDb key`**.

## Updates

The app checks GitHub releases itself and offers a frosted-glass update dialog with release notes from [CHANGELOG.md](CHANGELOG.md) (scrollable with the remote D-pad) and an **Install** button.

![Update offered](docs/screenshots/update-offer.png)

## Version and releases

[![Latest release](https://img.shields.io/github/v/release/korobcov/tvhistory)](https://github.com/korobcov/tvhistory/releases/latest)

Version numbers come from `build.sh` (`VERSION_NAME`, `VERSION_CODE`) and are built automatically by `.github/workflows/release.yml` when pushing a `vX.Y.Z` tag.

```bash
git tag vX.Y.Z && git push origin vX.Y.Z   # builds and publishes signed APK
./build.sh                                 # or build locally: out/app.apk
```

## Requirements & Build

- Android 5.0+ (`minSdk 21`), Android TV / Google TV device.
- No Gradle needed (`aapt2`, `javac`, `d8`, `zipalign`, `apksigner`): put a TMDB v3 key in `tmdb.key` and run `./build.sh` → `out/app.apk`.

## Install

Download `tvhistory-<version>.apk` from [Releases](https://github.com/korobcov/tvhistory/releases/latest) via USB or install over ADB:

```bash
adb connect <device-ip>:5555
adb install -r out/app.apk
adb shell pm grant com.nsof.tvhistory android.permission.READ_TV_LISTINGS
```

Open **`◆ tvhistory` → System → Set as default home screen** to make it your TV home screen.

## License

MIT — see [LICENSE](LICENSE).
