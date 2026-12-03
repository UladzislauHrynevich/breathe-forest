<h1 align="center">🌲 Breathe Forest</h1>

<p align="center"><b>Pixel-art quit-smoking tracker: watch your savings and your forest grow.</b></p>

<p align="center">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <a href="LICENSE"><img alt="License: PolyForm Noncommercial 1.0.0" src="https://img.shields.io/badge/license-PolyForm%20Noncommercial-orange"></a>
  <a href="https://github.com/UladzislauHrynevich/breathe-forest/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/UladzislauHrynevich/breathe-forest"></a>
</p>

Every stick you don't smoke is money in your pocket and a little more growth in your forest.
Breathe Forest shows both in real time, on a hand-made pixel landscape that follows the time of day.
Relapses are part of quitting, so the app treats them honestly instead of resetting everything.

## Screenshots

The home scene in four phases of the day (it changes with your phone's clock):

| Dawn | Day | Sunset | Night |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/scene-dawn.png" width="200"> | <img src="docs/screenshots/scene-day.png" width="200"> | <img src="docs/screenshots/scene-sunset.png" width="200"> | <img src="docs/screenshots/scene-night.png" width="200"> |

<!--
App screens: add home.png, forest.png, history.png and soft-relapse.png to docs/screenshots/, then uncomment.

| Home | Forest | History | Soft relapse |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home.png" width="200"> | <img src="docs/screenshots/forest.png" width="200"> | <img src="docs/screenshots/history.png" width="200"> | <img src="docs/screenshots/soft-relapse.png" width="200"> |
-->

## Features

- **Savings in real time.** Money saved and smoke-free time tick every second. Prices keep a history:
  a new pack price counts from that moment on, past savings stay as they were.
- **A pixel forest that grows with you.** A tree grows for every N sticks not smoked (you choose N).
  The next tree grows smoothly from seed to full size. Five species, all drawn in code.
- **Honest relapses.**
  - *Soft relapse* ("smoked a little"): its cost is subtracted, and the newest tree gets sick for 72 hours.
    Another relapse while it's sick makes it wither.
  - *Full relapse* ("start over"): the forest withers and a new attempt begins. History keeps every attempt.
  - After repeated soft relapses within a week, the app suggests starting over; you decide.
- **Equivalents.** See your savings as things you actually want: a coffee, a concert ticket, a kilo of something.
- **Milestones.** A notification when savings cross a milestone, once per attempt.
- **Home screen widget.** Resizable (2×2 and 4×1): the growing tree, money and days.
- **Export / import.** All data as one JSON file, so you can move to a new phone.
- **Small details.** Corrections within 24 hours, clock guard (moving the phone clock back changes nothing),
  automatic dark theme at night, English and Russian.

## Privacy

- No internet permission: the app cannot send anything anywhere.
- No accounts, no ads, no analytics, no trackers.
- All data stays on your device. Android cloud backup is turned off; export is the only way data leaves the phone, and only when you do it.

## Download

<p align="center">
  <a href="https://github.com/UladzislauHrynevich/breathe-forest/releases/latest/download/breathe-forest.apk"><b>⬇️ Download the latest APK</b></a>
</p>

1. Open the link above on your Android phone (Android 8.0 or newer).
2. Open the downloaded `breathe-forest.apk` and tap **Install**.
   The first time, Android asks you to allow installs from your browser or file manager: allow it once.
3. Updates: download the new APK the same way and install it over the old one. Your data stays.

All versions and their notes are on the [Releases](https://github.com/UladzislauHrynevich/breathe-forest/releases) page.

## Build from source

Requirements: [Android Studio](https://developer.android.com/studio) (recent version) with the Android SDK, and JDK 17 or newer
(the Gradle daemon provisions JDK 25 by itself).

```bash
git clone https://github.com/UladzislauHrynevich/breathe-forest.git
cd breathe-forest
./gradlew test            # unit tests (domain rules + scene logic)
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug    # install on a connected phone or emulator
```

Or open the folder in Android Studio and press ▶ Run. The debug build has a small `DBG` panel on the home screen
to force a time of day and to "fast-forward" time, so you can see trees grow and relapses hit without waiting days.

**Release build.** Copy `keystore.properties.example` to `keystore.properties` and fill it in
(or set `BF_KEYSTORE_FILE`, `BF_KEYSTORE_PASSWORD`, `BF_KEY_ALIAS`, `BF_KEY_PASSWORD`), then run `./gradlew assembleRelease`.
Without signing data the release APK is built unsigned.

**Backup key.** Export files carry an HMAC-SHA256 checksum. Its key is set per build: `backup.hmacKey` in
`local.properties` or `BF_BACKUP_HMAC_KEY`; builds without it use a public dev key.
This is a guard against *accidental* edits of the file (for example, a moved quit date), **not** cryptographic
protection: the key ships inside the APK, so anyone determined can extract it.
Files exported by one build can only be imported by a build with the same key.

## Architecture

```
domain/   pure Kotlin, no Android: the rules
app/      Android: data storage and UI
```

- **domain**: savings with price history, forest growth and tree states, the 7-day restart rule, milestones,
  equivalents, 24-hour edit windows, clock guard, backup format and checks.
- **data** (`app/.../data`): Room database for the event history, DataStore for settings,
  `TrustedClock` as the only source of "now".
- **ui** (`app/.../ui`): Jetpack Compose with Material 3; the pixel scene is rendered into a small bitmap and scaled up
  without smoothing. Also a WorkManager job for milestones and a Glance widget.

**Everything is computed from the history.** The database stores only events: attempts, price changes,
relapses, declined restart suggestions, items and their prices. Money, sticks, trees and their states are never stored;
they are recomputed from these events at any moment. That keeps them consistent after corrections, imports and reboots,
and makes the rules easy to test.

**Tests.** The domain rules are covered by plain JUnit tests that use fixed timestamps (no clock, no Android).
The app module tests the forest layout and the scene renderer on the JVM. CI runs all tests and a debug build on every push and pull request.

## License

Breathe Forest is **source-available**, licensed under the [PolyForm Noncommercial License 1.0.0](LICENSE).

Free to use, study, modify and share for any noncommercial purpose. Commercial use is not permitted.
For commercial licensing, contact me.

Fonts are under the SIL Open Font License; see [LICENSES/](LICENSES/).

## Disclaimer

This is a personal project, not a medical product, and nothing in it is medical advice.
If you want help quitting, talk to a doctor or a local quit-smoking service.

---

## Кратко по-русски

**Breathe Forest** — пиксельный трекер отказа от курения для Android. В реальном времени показывает, сколько денег
ты сэкономил, а за каждые N невыкуренных стиков в твоём лесу вырастает дерево. Мягкий срыв делает дерево больным на 72 часа,
полный — засушивает лес и начинает новую попытку. Есть эквиваленты («это 12 чашек кофе»), уведомления о вехах, виджет,
экспорт и импорт данных.

Без интернета, аккаунтов и аналитики: все данные остаются на телефоне.
**[⬇️ Скачать APK](https://github.com/UladzislauHrynevich/breathe-forest/releases/latest/download/breathe-forest.apk)**: открой ссылку на телефоне,
открой скачанный файл и нажми «Установить» (при первой установке Android попросит разрешить установку из браузера).
Обновление ставится так же, поверх старой версии, данные сохраняются.

Код открыт для просмотра (source-available) по лицензии PolyForm Noncommercial 1.0.0: можно использовать, изучать,
менять и делиться в некоммерческих целях. Коммерческое использование запрещено.
Это личный проект, а не медицинский совет.
