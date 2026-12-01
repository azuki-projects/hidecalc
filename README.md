# Calculator Pro Max

Native Android calculator with a PIN-protected encrypted private file vault.

- Application ID: `com.calculator.nijigger`
- App name: `Calculator Pro Max`
- Minimum Android: API 26 (Android 8.0)

## Preview support

- Images: Glide-based preview, including common still-image formats and animated GIFs supported by Android/Glide decoders.
- Video and audio: AndroidX Media3 ExoPlayer with playback controls, buffering indication, and playback error feedback.
- Other files: opens with a compatible installed app through a temporary, read-only FileProvider URI. If no app can open the format, use Restore.

The preview recognizes common file extensions when the document provider supplies a generic MIME type. Actual playback still depends on the codecs and formats supported by the installed Android media stack.

## Build

Open this repository in Android Studio and sync the Gradle project. Build the `app` debug variant. The project uses AndroidX Media3, Glide, and AndroidX Core dependencies.

## Vault behavior and security

Selected files are copied into app-private storage and encrypted with AES-GCM using a key held by Android Keystore. For preview, the selected item is decrypted to a temporary file in the app's private cache. The temporary file is deleted when the preview closes or when the app returns from an external viewer.

**Important:** Importing creates an encrypted copy. The original selected file is not automatically deleted; remove the original yourself only after checking that the vault copy is present.

The six-digit PIN is verified using PBKDF2-HMAC-SHA256. The PIN is not used directly as the encryption key. Clearing app data or uninstalling the app can make the vault and its encryption key unavailable. There is no PIN recovery feature.
