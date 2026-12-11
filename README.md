# DailyBite — Rajkot Food Delivery & Monthly Tiffin App

Pure native Android app (`Java + XML + SQLite + GPS`) for doorstep food delivery across Rajkot and monthly tiffin subscriptions.

## Live Updates (No APK Rebuild Needed for Menu)
- Edit `menu.json` on `main` to update dishes, descriptions, badges, or prices across all installed apps automatically on launch (or via **Settings → Sync Live Menu from GitHub Now**).

## Automatic Code / UI Updates
- Push any Java/XML changes to `main` — GitHub Actions (`.github/workflows/build-apk.yml`) automatically builds `DailyBite.apk`, publishes it to GitHub Releases, and updates `version.json` so installed devices prompt **Download & Install** automatically.
