# Calculator Pro Max

Native Android calculator with a PIN-protected encrypted private file vault.

- Application ID: `com.calculator.nijigger`
- App name: `Calculator Pro Max`
- Minimum Android: API 26 (Android 8.0)

## Build

Open this repository in Android Studio and sync the Gradle project. Build the `app` debug variant.

## Vault features

- Import photos, videos, audio, and other files.
- Images can be viewed inside the vault.
- Videos can be played inside the vault with playback controls.
- Audio can be played, paused, and resumed inside the vault.
- Restore an item to a location you choose, or remove its encrypted vault copy.

Selected files are copied into app-private storage and encrypted with AES-GCM using a key held by Android Keystore. Media previews temporarily decrypt the selected item into the app's private cache while it is being previewed; the temporary preview file is deleted when the preview closes. Other file types can be restored to another app for opening.

**Important:** Importing creates an encrypted copy. The original selected file is not automatically deleted; remove the original yourself only after checking that the vault copy is present.

The six-digit PIN is verified using PBKDF2-HMAC-SHA256. The PIN is not used directly as the encryption key. Clearing app data or uninstalling the app can make the vault and its encryption key unavailable. There is no PIN recovery feature.
