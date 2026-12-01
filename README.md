# Calculator Pro Max

Native Android calculator with a PIN-protected encrypted private file vault.

- Application ID: `com.calculator.nijigger`
- App name: `Calculator Pro Max`
- Minimum Android: API 23 (Android 6.0)

## Build

Open this repository in Android Studio and sync the Gradle project. Build the `app` debug variant.

## Vault behavior

Files selected by the user are copied into app-private storage and encrypted with an AES-GCM key held by Android Keystore. The original selected file is not automatically deleted; remove the original yourself only after checking that the vault copy is present.

The six-digit PIN is verified using PBKDF2-HMAC-SHA256. The PIN is not used directly as the encryption key.
