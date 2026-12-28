# Natish Card Game — v3.0 PhonePe App Store (Indus Appstore) Submission Pack

> **Status:** Prepared for review. Nothing has been published to GitHub Releases or PhonePe App Store.

---

## 1. App Identity & Build Metadata

| Field | Value |
| --- | --- |
| **App Name** | NATISH |
| **Package Name / Application ID** | `com.aistudio.courtpiece.krmvxq` |
| **Version Name** | `3.0` |
| **Version Code** | `8` |
| **Orientation** | Landscape (`screenOrientation="landscape"`) |
| **Min SDK / Target SDK** | Android 7.0 (API 24) / API 36 |
| **Category** | Games — Card (Trick-Taking / Court Piece) |
| **Monetization** | Free, No Ads, No In-App Purchases, No Real-Money Gambling |
| **Privacy Policy URL** | `https://munu917.github.io/natish-card-game/privacy.html` |
| **Source HTML File for GitHub Pages** | `docs/privacy.html` |
| **Self-Updater Behavior in Store Release (`release`)** | Disabled (`BuildConfig.ENABLE_SELF_UPDATE = false`) and `REQUEST_INSTALL_PACKAGES` is stripped via `app/src/release/AndroidManifest.xml`. Preserved in `debug`/GitHub builds (`ENABLE_SELF_UPDATE = true`). |

---

## 2. Store Listing Copy — English

- **App Title (<= 30 chars):** `Natish Card Game` (in-app launcher label remains `NATISH`)
- **Short Description (<= 80 chars):** `Play 4-player & 6-player Natish (Court Piece) offline vs AI or online.`
- **Full Description:**
  Experience classic Natish (Court Piece), the beloved trick-taking card game, in a handcrafted 3D emerald-and-gold card palace.

  **Game Modes:**
  - **Offline Guest Mode:** Jump straight into 4-player or 6-player matches against smart AI bots—no sign-in required. Customize your Guest name and golden-framed avatar locally, and upgrade to Google Sign-In anytime while keeping your profile.
  - **Online Multiplayer:** Sign in with Google to host or join private 4-player and 6-player rooms using a 6-character room code, complete with optional live room voice chat.

  **Key Features in v3.0:**
  - Authentic 4-player (2v2) and 6-player (3v3) Court Piece rules, including 3-card Hidden Trump Picker, Joker play rules, Naresh Court solo-hand mode, and trick/hand disqualifications.
  - Smooth 60 FPS card dealing, floating tabletop animations, felt-seated 3D trump deck, and a 1-second trick viewing pause before collection.
  - In-app Rules Book, audio/vibration controls, offline-friendly Guest Mode, and full in-app Account & Data Deletion.

  **Fair Play Notice:** Natish Card Game is a pure entertainment skill card game using virtual points only. There is no real-money betting, cash deposits, or cashouts.

- **What's New in v3.0 (Release Notes):**
  - Added Offline Guest Mode with persistent local name & avatar customization plus seamless Google Sign-In upgrade with offline retry safety.
  - Added full in-app Account & Data Deletion (verifies recent login before removing data) and built-in Privacy Policy summary.
  - Optimized card table rendering, avatars, palace background caching, and touch drag responsiveness for smoother 60 FPS gameplay.
  - Added validated network checks, backup exclusions for stale auth/upgrade state, and stricter voice-stream payload limits in Firestore rules.
  - Prepared store-compliant release configuration without APK sideloading permissions (`isMinifyEnabled = false` retained pending separate shrinking review).

---

## 3. Store Listing Copy — Odia (`ଓଡ଼ିଆ`)

- **App Title (Odia):** `ନାତିଶ ତାସ୍ ଖେଳ (NATISH)`
- **Short Description (Odia):** `୪ ଓ ୬ ଜଣଙ୍କ ନାତିଶ (କୋର୍ଟ ପିସ୍) ତାସ୍ ଖେଳ — ଅଫଲାଇନ୍ AI ଓ ଅନଲାଇନ୍ ରୁମ୍।`
- **Full Description (Odia):**
  ଆକର୍ଷଣୀୟ 3D ସବୁଜ ଓ ସୁନେଲି ପ୍ୟାଲେସ୍ ଟେବୁଲ୍‌ରେ ପାରମ୍ପରିକ ନାତିଶ (Court Piece) ତାସ୍ ଖେଳ ଖେଳନ୍ତୁ।

  **ଖେଳର ମୁଖ୍ୟ ବୈଶିଷ୍ଟ୍ୟ:**
  - **ଅଫଲାଇନ୍ ଗେଷ୍ଟ ମୋଡ୍:** ବିନା ଲଗଇନ୍‌ରେ AI ବଟ୍ ସହିତ ୪ ଜଣ (2v2) କିମ୍ବା ୬ ଜଣ (3v3) ମ୍ୟାଚ୍ ଖେଳନ୍ତୁ। ନିଜର ନାମ ଓ ଆଭାଟାର୍ ବାଛନ୍ତୁ ଏବଂ ଚାହିଁଲେ ପରେ Google Sign-In କରି ଅନଲାଇନ୍‌କୁ ଅପଗ୍ରେଡ୍ କରନ୍ତୁ।
  - **ଅନଲାଇନ୍ ମଲ୍ଟିପ୍ଲେୟାର:** Google Sign-In ସହିତ ୬-ଅଙ୍କ ରୁମ୍ କୋଡ୍ ଦ୍ୱାରା ବନ୍ଧୁମାନଙ୍କ ସହ ୪ ଓ ୬ ଜଣିଆ ପ୍ରାଇଭେଟ୍ ରୁମ୍‌ରେ ଖେଳନ୍ତୁ ଏବଂ ଲାଇଭ୍ ଭଏସ୍ ଚାଟ୍ ବ୍ୟବହାର କରନ୍ତୁ।
  - **ସମ୍ପୂର୍ଣ୍ଣ ନାତିଶ ନିୟମ:** ୩-କାର୍ଡ ହିଡେନ୍ ଟ୍ରମ୍ପ୍ ପିକର୍, ଜୋକର୍ ନିୟମ, ନରେଶ କୋର୍ଟ ଓ ଟ୍ରମ୍ପ୍ ନିୟମ ସହିତ ମସୃଣ 60 FPS କାର୍ଡ ଆନିମେସନ୍।

  **ସୂଚନା:** ଏହା କେବଳ ମନୋରଞ୍ଜନ ପାଇଁ ଏକ ଦକ୍ଷତା-ଭିତ୍ତିକ ତାସ୍ ଖେଳ। ଏଥିରେ କୌଣସି ଟଙ୍କା ବାଜି, ଜମା କିମ୍ବା ଉଠାଣ ନାହିଁ।

- **Release Notes (Odia):**
  - ବିନା ଲଗଇନ୍‌ରେ ଅଫଲାଇନ୍ ଗେଷ୍ଟ ମୋଡ୍ ଓ Google Sign-In ଅପଗ୍ରେଡ୍ ଯୋଡ଼ାଗଲା।
  - ଆପ୍ ଭିତରେ ଆକାଉଣ୍ଟ ଓ ଡାଟା ଡିଲିଟ୍ ଏବଂ ପ୍ରାଇଭେସି ପଲିସି ସୁବିଧା।
  - 60 FPS ପାଇଁ କାର୍ଡ ଟେବୁଲ୍ ଆନିମେସନ୍ ଆହୁରି ମସୃଣ କରାଗଲା।

---

## 4. Permissions Declaration (`release` Manifest)

| Permission | Declared in `release`? | Purpose & Reviewer Justification |
| --- | --- | --- |
| `android.permission.INTERNET` | Yes | Required for Google Sign-In, Cloud Firestore online multiplayer rooms, and optional live voice chat. |
| `android.permission.ACCESS_NETWORK_STATE` | Yes | Checks validated internet connectivity before network/room actions. |
| `android.permission.RECORD_AUDIO` | Yes (Runtime-gated) | Optional; requested at runtime **only** if the player enables their microphone for live voice chat inside an online multiplayer room. Voice frames are live-only and never recorded. |
| `android.permission.MODIFY_AUDIO_SETTINGS` | Yes | Configures voice communication audio routing (speakerphone/AEC) during active room voice chat. |
| `android.permission.VIBRATE` | Yes | Optional tactile turn & card-play feedback (user-toggleable). |
| `android.permission.REQUEST_INSTALL_PACKAGES` | **NO (Removed in `release`)** | Explicitly removed in `app/src/release/AndroidManifest.xml` via `tools:node="remove"` so the PhonePe Store build complies with store policy. |

---

## 5. Data Safety & Privacy Summary

- **Offline Guest Mode:** No sign-in or internet upload. Name & avatar index stay strictly on-device in Jetpack DataStore (`natish_guest_profile`), excluded from cloud backup/device transfer.
- **Online Multiplayer (Google Sign-In + Cloud Firestore):** Collects Firebase UID, display name, avatar index, active room ID, session timestamps, and live match state. Email addresses are **not** stored in Firestore documents or written to application logs.
- **Voice Chat:** Optional live-only 8 kHz G.711 mu-law packets (<= 3 frames, <= 4096 Base64 chars per frame) routed while in a room; no audio files are recorded or permanently stored.
- **Ads / Analytics SDKs:** None.
- **Account Deletion:** Available in-app via **Online Lobby -> Settings -> Delete Account & Data** (verifies recent Google login **before** deleting `users/{uid}` and room data, reports partial cleanup errors instead of silently ignoring them, deletes Firebase Auth user, and clears local guest store).
- **Support / Developer Contact Note:** Add your preferred public support email address in the PhonePe Developer Console form before submitting (kept blank here so no unverified personal email is published).

---

## 6. Reviewer Testing Instructions (For PhonePe App Review Team)

1. **Test Offline Mode Immediately (No Login Needed):**
   - Launch the app -> tap **Continue as Guest** (or tap **Offline 4P** / **Offline 6P** directly from the welcome screen).
   - Optionally edit Guest Name and Avatar in the Guest Lounge, then start a 4-Player or 6-Player match against AI bots.
   - Verify Rules Book, Settings, Audio/Vibration controls, and Privacy Policy info dialog from the Guest Lounge.
2. **Test Online Multiplayer & Google Sign-In:**
   - Tap **Continue with Google** (from Welcome or Guest Lounge) and sign in with any Google account.
   - Create or join a 4P/6P room using a 6-character code, or launch Offline 4P/6P from the Online Lobby.
   - Microphone permission (`RECORD_AUDIO`) is only prompted if you unmute your mic inside an online room.
3. **Test Account Deletion:**
   - Sign in with Google -> open **Settings** in the Online Lobby -> tap **Delete Account & Data** -> confirm deletion.

---

## 7. Screenshots Checklist (Landscape 16:9 — 1920x1080 Recommended)

Capture 6–8 clean landscape screenshots (no status bar overlays where avoidable):
1. **Welcome Screen:** Gold/emerald crest with *Continue with Google*, *Continue as Guest*, and quick *Offline 4P / 6P*.
2. **Offline Guest Lounge:** Guest badge, customized profile card, and Offline 4P / 6P launch cards.
3. **Hidden Trump Picker:** Interactive 3-card face-down trump selection modal over the 3D felt table.
4. **4-Player Active Trick:** Mid-trick cards fanned in center with felt-seated 3D Trump deck & circular golden-framed avatars.
5. **6-Player Table (3v3):** Full 6-seat palace card-room layout showing trick scores and golden turn highlight.
6. **Online Lobby & Room Code:** Create/Join 6-character room panel & active profile header.
7. **Rules Book Dialog:** Built-in Court Piece / Joker / Naresh Court rules view.
8. **Privacy & Account Deletion Settings:** Store-compliant Settings modal showing Privacy Policy & Delete Account & Data.

---

## 8. Remaining Steps Before Uploading to PhonePe (Mobile-Friendly Guide)

Before you export and upload the final signed PhonePe `.aab` or `.apk`, two items need your explicit approval/action:

1. **Review & Approve Updated `firestore.rules` Deployment:**
   - `match /users/{userId}` `allow delete` allows owner self-delete (`request.auth.uid == userId`).
   - `isValidVoiceStream` now validates each frame's shape (`seq` int >= 0, `data` string <= 4096 chars, no extra keys).
   - Nothing has been deployed yet. Once you review and approve the rule changes, we can deploy `firestore.rules` to your Firebase project.

2. **Supply Your Release Upload Keystore via GitHub Secrets:**
   - Right now, only `debug.keystore` exists (used for your GitHub/v1.x–v2.1 APKs). Keep `debug.keystore` untouched so existing GitHub sideload installations continue updating smoothly.
   - A separate manual workflow template is prepared at `.github/workflows/build-release.yml` (does NOT touch `build-apk.yml` or create a GitHub Release).
   - When ready on your phone:
     1. Create or supply your separate production upload keystore (`my-upload-key.jks`, alias `upload`).
     2. Add `UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` under **GitHub Repository -> Settings -> Secrets and variables -> Actions**.
     3. Add the upload keystore's **SHA-1** and **SHA-256** fingerprints in **Firebase Console -> Project Settings -> Your Android App** (alongside your existing debug fingerprint).
     4. Run the **Build Signed PhonePe Release (Template)** workflow manually to produce signed `.apk`/`.aab` artifacts (`isMinifyEnabled = false` is kept until a separate shrinking review).

---

## 9. Manual Firebase Console Checklist — Optional Online Guest Mode (Anonymous Auth + App Check)

> **Important:** AI Studio's backend provisions **Google Sign-In only** and does not allow `signInAnonymously()` inside `app/src/main/` here. Enabling online guest authentication requires manual Firebase Console activation and implementation outside this AI Studio sandbox.

1. **Enable Anonymous Authentication (Manual):**
   - Open [Firebase Console](https://console.firebase.google.com/) -> project **`gen-lang-client-0308319179`**.
   - Go to **Build -> Authentication -> Sign-in method**.
   - Click **Add new provider -> Anonymous -> Enable -> Save**.
   - *(Note: Anonymous Auth is OFF by default — never assume it is enabled.)*

2. **Enable App Check (Abuse Protection):**
   - Go to **Build -> App Check -> Apps -> Android (`com.aistudio.courtpiece.krmvxq`)**.
   - Register **Play Integrity** (for PhonePe / Play distribution) and add your **production upload keystore SHA-256** fingerprint.
   - Use **Debug Provider** only for local test devices. Start in **Monitor** mode first, then switch Firestore enforcement ON after verifying real device traffic.

3. **Linking Guest -> Google & Handling Account Collisions:**
   - When upgrading an anonymous user to Google Sign-In, call `currentUser.linkWithCredential(googleCredential)`. On success, the **same Firebase UID** is preserved along with `users/{uid}`, avatar, display name, and room memberships.
   - If the user picks a Google account that **already exists** in Firebase (`FirebaseAuthUserCollisionException` / `ERROR_CREDENTIAL_ALREADY_IN_USE`), you must **not** overwrite either account silently: prompt the user to either switch to their existing Google account (preserving their locally saved guest display name/avatar via `GuestProfileStore` only if they confirm updating it) or cancel and stay as guest.

4. **Firestore Security Rules Consideration:**
   - Current rules check `request.auth != null` for rooms, private hands, trump secrets, and voice streams. Because anonymous accounts also satisfy `request.auth != null`, enabling Anonymous Auth means you **must** enable App Check enforcement and review room/voice rate limits (e.g., Cloud Functions or cleanup TTLs) before exposing online guest play publicly.
   - Remember to update `docs/privacy.html` and `PrivacyPolicyDialog.kt` before publishing if guests begin sending profile/match data to Firebase servers.
