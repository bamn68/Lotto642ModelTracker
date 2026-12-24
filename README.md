# Lotto 6/42 Model Tracker — Android V1.1.8

A local-first Android app for **prospectively** generating and auditing Philippine Lotto 6/42 model portfolios. It does not claim to predict a fair lottery; all distinct 6-number combinations remain equally likely. The model is a disciplined selection/coverage framework and is evaluated against an equal-size random-control portfolio.

## V1.0 features

- Ask **number of recommended lines first** (1–100; quick choices 5/10/15/20), with estimated cost at ₱20/line.
- Model V1.0: 40% last-30 z-score + 25% last-20 + 20% last-10 + 15% long-run frequency z-score.
- HOT / NEUTRAL / COLD classifications; OVERDUE is flagged separately and **does not receive a probability bonus**.
- Portfolio optimizer controls overlap and coverage across however many lines were requested.
- Equal-size deterministic **random control portfolio** per draw for prospective model-vs-chance comparison.
- Mark a line **Bought & Locked** with timestamp. Only purchased locked lines can trigger Major Win Alert.
- Save a verified result manually; automatically score every generated/control ticket as 0–6 matches.
- Performance dashboard with match distribution and model-vs-random average matches.
- Local Room/SQLite database.
- `.l642` backup with SHA-256 integrity check; restore creates a local safety snapshot before replacing data.
- Android Storage Access Framework: **Back Up Now** can save to Google Drive/OneDrive/device providers.
- Select a persistent document-provider folder and optionally auto-backup after every completed draw.
- Dedicated `major_win_alert` notification channel with bundled custom sound + vibration for 5/6 and 6/6 Bought & Locked matches.
- Package ID fixed as `com.gsbtechnologies.lotto642modeltracker`; versionCode starts at 1. Future releases must retain the same ID/signing key and use non-destructive Room migrations for in-place updating.

## Seed data

V1.0 contains the latest 31 completed draws from **2026-07-02 through 2026-09-10**, plus the long-run frequency counts through the Sep 10 draw. The Sep 10 result seeded is `07,12,23,27,29,33`, based on the verified LottoMatik screenshot reviewed during development. Earlier recent draws and the 2,677-draw baseline were transcribed from the public Lottolyzer 6/42 history/frequency tables, then the Sep 10 numbers were added to make the baseline 2,678 draws.

## Build

The repository includes a GitHub Actions workflow that installs Gradle 8.13, runs unit tests, builds a debug APK, and uploads it as a testing artifact. **Do not use CI debug APKs as the permanent installed release**: each build environment can use a different debug signing key. For true in-place upgrades, the first distributed APK and every later APK must be signed by the same permanent release key. Configure that stable release key before the first production/private-distribution install.

Local build requires JDK 17 and Android SDK 36:

```bash
gradle testDebugUnitTest
gradle assembleDebug
```

## Online result updates

The app checks the official PCSO result search on launch. Results → Refresh Results retries the check and displays its status. Session cookies are preserved across the search form submission; only validated Lotto 6/42 rows are accepted. HTTP errors or unreadable pages leave saved data intact. PCSO may deny automated requests, in which case the app reports the failure and verified results can still be entered manually. If direct requests are denied, Results → Import from PCSO Browser opens a user-operated official search. Search Lotto 6/42, add displayed result pages, then tap Done. Read [1.1.4 release notes](RELEASE_NOTES_1.1.4.md) for validation limits.

## Upgrade policy

Never use `fallbackToDestructiveMigration()` on the production database. Every schema change must ship with a tested migration. Keep the application ID and release signing identity unchanged. Major model changes increment `MODEL_VERSION` and never rewrite historical model runs.

## Automatic long-term baseline

Version 1.1.5 rebuilds the long-term baseline from the immutable 2,678-draw September 10, 2026 anchor plus all unique verified post-anchor draws saved locally. It catches up on launch, updates atomically with result saves and imports, supports out-of-order backfills and corrections, and persists the latest included date. Repeat imports never add the same draw twice. A non-destructive database migration preserves existing history and tickets. See [1.1.5 release notes](RELEASE_NOTES_1.1.5.md).

## Last draw jackpot

Home shows the latest completed draw's jackpot amount, number of jackpot winners and draw date directly below Next Draw. Prize details are captured with PCSO result imports. Re-import a saved result to enrich its optional jackpot fields without changing its winning numbers, matches or baseline count. Unknown fields are labeled Not yet imported. See [1.1.6 release notes](RELEASE_NOTES_1.1.6.md).

## Ticket draw dates

Both Tickets and Generate show the stored target draw date on every ticket card. Each date comes from that ticket's own model run, so historical tickets keep their original draw date as results advance. A missing run is labeled Unknown rather than being assigned the current next draw.

## Delete selected tickets

Tickets provides per-card selection, Select All, Clear and Delete Selected. Confirming removes the selected tickets, their paired random-control lines and match history. Draw results, baseline data and unselected tickets remain. See [1.1.8 release notes](RELEASE_NOTES_1.1.8.md).
