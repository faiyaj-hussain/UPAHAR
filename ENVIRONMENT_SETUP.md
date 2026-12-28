# UPAHAR Environment Configuration & Release Guide

This guide documents how to configure **staging** and **production** environments cleanly without assuming any live database region, inventing project IDs, or hardcoding development URLs.

---

## 1. Inspect Your Actual Firestore Database Location First

Before deploying Cloud Functions v2, inspect the actual `locationId` of your Firestore named database (never guess `us-central1` or `asia-south1`):

```bash
firebase firestore:databases:get <YOUR_FIRESTORE_DATABASE_ID> --project <YOUR_FIREBASE_PROJECT_ID>
# or
gcloud firestore databases describe \
  --database=<YOUR_FIRESTORE_DATABASE_ID> \
  --project=<YOUR_FIREBASE_PROJECT_ID>
```

Choose **one canonical GCP region** (`UPAHAR_FUNCTIONS_REGION`) that is Eventarc-compatible with that `locationId`:
- **Regional Firestore database** (e.g., `asia-south1`, `asia-east1`, `us-central1`): `UPAHAR_FUNCTIONS_REGION` **must match the exact database region**.
- **Multi-region Firestore database**:
  - `nam5` → compatible with `us-central1`, `us-east1`, `us-east4`, `us-west1`, `us-west2`, `us-west3`, `us-west4`.
  - `eur3` → compatible with `europe-west1`, `europe-west2`, `europe-west3`, `europe-west4`, `europe-west6`.

Both `functions/src/config.ts` and Android's `EnvironmentConfig.kt` validate `UPAHAR_FUNCTIONS_REGION` so staging and production cannot silently diverge.

---

## 2. Configure Firebase CLI Aliases (`.firebaserc`)

Copy `.firebaserc.example` to `.firebaserc` locally and replace the placeholders with your actual staging and production Firebase project IDs:

```bash
cp .firebaserc.example .firebaserc
```

Update `firebase.json`'s `firestore[0].database` (or use environment-specific deploy configs) to match the exact named Firestore database ID of the target project.

---

## 3. Configure Cloud Functions Environment (`functions/.env.<alias>`)

Copy `functions/.env.example` to environment-specific files (already excluded in `.gitignore`):
- `functions/.env.staging` (loaded when deploying with `-P staging`)
- `functions/.env.production` (loaded when deploying with `-P production`)

Set all required keys:
- `UPAHAR_FIRESTORE_DATABASE_ID` — exact named Firestore database ID
- `UPAHAR_FIRESTORE_LOCATION_ID` — actual database `locationId` (enables automatic Eventarc compatibility check)
- `UPAHAR_FUNCTIONS_REGION` — canonical GCP region matching Android's `.env`
- `UPAHAR_STORAGE_BUCKET` — exact Firebase Storage bucket (e.g., `<project-id>.firebasestorage.app`)
- `UPAHAR_RESERVATION_EXPIRY_HOURS` — `72` (default; for isolated staging expiry QA only, temporarily set `0.05` = 3 minutes, test, then restore `72`)

---

## 4. Configure Android Environment (`.env` & Exported Repo Strategy)

Copy `.env.example` to `.env` (git-ignored) and set:
- `UPAHAR_FUNCTIONS_REGION=<exact same canonical region as functions/.env.<env>>`
- `UPAHAR_LEGAL_BASE_URL=https://<your-staging-or-production-hosting-domain>`

Release builds fail fast at runtime initialization if `UPAHAR_FUNCTIONS_REGION` is blank or invalid.

### Gradle Product Flavor Limitation in AI Studio vs. Exported Git Repository
The AI Studio workspace template prohibits adding Gradle `productFlavors` directly in `app/build.gradle.kts`. In your exported GitHub repository (`upahar-android`) for local/CI release builds, separate staging and production cleanly using flavors:

1. Add `flavorDimensions += "env"` with `staging` (`applicationIdSuffix = ".staging"`) and `production` flavors in `app/build.gradle.kts`.
2. Place environment-specific Firebase client configs in separate source sets:
   - `app/src/staging/google-services.json` and `app/src/staging/res/values/firebase_applet_config.xml`
   - `app/src/production/google-services.json` and `app/src/production/res/values/firebase_applet_config.xml`
3. Inject `UPAHAR_FUNCTIONS_REGION` and `UPAHAR_LEGAL_BASE_URL` per flavor via `buildConfigField` or CI `.env` generation so staging and production APKs/AABs can be installed side-by-side on the same test device with zero credential overlap.

---

## 5. Privacy-First Approximate Location Trade-Off

UPAHAR rounds both search centers and stored listings to **2 decimal places (`0.01°`, ~1.1 km grid)** so exact home addresses are never stored.
- Two points rounded independently can differ by up to one full grid diagonal (`~1.48 km` at 27.4°N, `~1.57 km` at the equator).
- Supported approximate search options are **3, 5, 10, 20 km**, and **Entire area** (`1 km` removed).
- Both geohash candidate retrieval and approximate proximity filtering expand the nominal radius by `maxRelativeCoarseningErrorKm(centerLat)`:
  - **Zero false negatives:** Genuinely nearby gifts (even 200 m apart across a `0.01°` rounding boundary) are never hidden.
  - **Bounded false positives:** Listings physically up to ~`1.5–3.0 km` beyond the nominal ring in extreme corner cases may appear; UI copy honestly labels filters (`About 3 km`) and proximity (`Nearby (~1–2 km)`, `About 2–3 km away`, `About N km away`) without misleading `0.1 km` decimal accuracy.

---

## 6. Release Gate: `targetSdk = 37`

`app/build.gradle.kts` currently targets `compileSdk = 37` and `targetSdk = 37` (inherited from the AI Studio toolchain). **Before submitting a production AAB to Google Play Console**, verify the currently accepted stable `targetSdk` level in Play Console; do not assume a preview API level is accepted for production tracks.
