# Pastlight

A one-thumb arcade game. Grab the light; every path you take comes back as an afterimage that hunts you.

One game file, three places to play:

| Where | What builds it | Native extras |
|---|---|---|
| iPhone app | Codemagic workflow `pastlight-ios` → App Store Connect / TestFlight | Haptics, share sheet, Game Center (`ios/App/App/PastlightPlugin.swift`), optional daily reminder |
| Android app | Codemagic workflow `pastlight-android` → an `.aab` you upload to Google Play | Vibration, share menu, save prints to Photos, Back button (`android/app/src/main/java/com/chrisburbank/pastlight/`), optional daily reminder |
| Website | GitHub Actions workflow `Website` → GitHub Pages | Installable, works offline, challenge links open in any browser and carry the sender's ghost |

The game itself is `www/index.html`. It checks where it is running and turns the right extras on.

## How it gets built

You don't need a Mac or Android Studio. Codemagic builds both apps in the cloud (`codemagic.yaml`), and GitHub builds the website on every push (`.github/workflows/website.yml` runs `scripts/build-site.mjs`). Follow the launch guide for the one-time setup of each.

## Files you might change

| What | Where |
|---|---|
| The game itself | `www/index.html` |
| App Store link | `APP_ID` near the top of the script in `www/index.html` |
| Google Play link | `PLAY_LIVE` in `www/index.html` (set to `true` once the app is live) |
| Website address (challenge links in shared messages) | `SITE` in `www/index.html` |
| Game Center leaderboard IDs | `LB_BEST` and `LB_DAILY` in `www/index.html` (default `pastlight.best`, `pastlight.daily`) |
| Website pages | `site/index.html` (home), `site/privacy/index.html` (privacy and support) |
| App ID / package name | `capacitor.config.json`, `ios/App/App.xcodeproj/project.pbxproj`, `android/app/build.gradle`, `codemagic.yaml` |
| Version shown in the stores | iPhone: `MARKETING_VERSION` in `ios/App/App.xcodeproj/project.pbxproj`. Android: `versionName` in `android/app/build.gradle`. Build numbers are set automatically. |
| App icon | iPhone: `ios/App/App/Assets.xcassets/AppIcon.appiconset/AppIcon-512@2x.png`. Android: `android/app/src/main/res/mipmap-*`. Website: `site/icons/`. |

After changing anything in `www/`, push to GitHub. The website rebuilds itself; start new Codemagic builds for the apps. Each build copies the game into its project (`npx cap sync`).

## Android signing

Google Play needs every upload signed with your upload key, `pastlight-upload.jks` (alias `upload`). It is not in this folder and must never be: `.gitignore` blocks `*.jks` and `keystore.properties`. Codemagic signs with the copy you add under Code signing identities > Android keystores, reference `pastlight_upload`.

To build on your own computer instead, create `android/keystore.properties`:

```
storeFile=/full/path/to/pastlight-upload.jks
storePassword=YOUR_PASSWORD
keyAlias=upload
keyPassword=YOUR_PASSWORD
```

## Working on it locally (optional)

```
npm install
npx cap sync
node scripts/build-site.mjs     # website into _site/
```

The Capacitor CLI needs Node 24 or newer. The iPhone project needs Xcode 26 on a Mac; the Android project builds with JDK 21 and the Android SDK (`cd android && ./gradlew bundleRelease`).

Fonts: Unbounded and DM Sans, SIL Open Font License (licenses in `www/fonts/`).
