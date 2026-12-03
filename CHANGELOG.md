# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed
- Weights and volumes in Comparisons now use the same decimal separator as the money on screen.
- Outlined buttons use the app's palette instead of the default Material colour.

## [1.0.0] - 2026-12-03

### Added
- Onboarding: name, pack price, sticks per pack and per day, currency, sticks per tree.
- Home screen with a live pixel-art forest scene that follows the time of day (dawn, day, sunset, night).
- Money saved and smoke-free time in real time, based on a price history (price changes apply from that moment on).
- Pixel forest: a tree grows for every N sticks not smoked; soft relapses make the newest tree sick for 72 hours,
  a full relapse withers the forest. The next tree grows smoothly from seed to full size.
- Soft relapse ("smoked a little") and full relapse ("start over"), with a restart suggestion after repeated soft relapses.
- Forest screen with tree cards and one-time animations for changes since the last visit.
- Comparisons tab: savings expressed in things you want to buy (pieces or by weight), with price history per item.
- History: all attempts, totals, best attempt, and 24-hour corrections of relapses and start time.
- Savings milestone notifications (WorkManager), sent once per attempt.
- Resizable home screen widget (2×2 and 4×1).
- Export and import of all data as a checksummed JSON file.
- Settings: name, habit, theme (auto by time of day / light / dark), language (English, Russian), notifications, full reset.
- Clock guard: moving the phone clock back does not change the savings.
- Adaptive pixel-art app icon with a monochrome variant.

[Unreleased]: https://github.com/UladzislauHrynevich/breathe-forest/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/UladzislauHrynevich/breathe-forest/releases/tag/v1.0.0
