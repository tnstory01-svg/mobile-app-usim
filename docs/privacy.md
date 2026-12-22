# Privacy & Data Safety Policy (Local-Only Boundary)

## Zero External Data Collection
`mobile-app-usim` (`com.tnstory.mobileappusim`) processes all eSIM QR images, activation codes, and links strictly on-device:

- **No network access:** `android.permission.INTERNET` is explicitly removed via `tools:node="remove"` in `AndroidManifest.xml`.
- **No prohibited runtime permissions:** `CAMERA`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, and `READ_PHONE_STATE` are never requested.
- **No backup of app data:** `android:allowBackup="false"`.
- **No secret persistence:** Activation codes, `LPA:` envelopes, URIs, hashes, and framework callback `Intent`s are never written to DataStore, SharedPreferences, SavedState, navigation arguments, logs, exceptions, or TalkBack descriptions.
- **Screen capture protection:** `WindowManager.LayoutParams.FLAG_SECURE` is enabled while the QR/manual/link import screen is visible.
- **Offline QR decoding:** Bundled ML Kit (`com.google.mlkit:barcode-scanning`) runs locally with bounded image intake (10 MiB, 4096 px/side, 16,777,216 total pixels) and a 5-second logical timeout.
- **Allowlisted DataStore keys only:** `last_stage`, `has_completed_intro`, `usim_before_checked`, `confirm_installed`, `confirm_line_active`, `confirm_data_working`, `confirm_usim_continuous`, `updated_at_ms`.

## Limitations Stated Honestly
- The app cannot claim JVM heap zeroization of transient `String` objects, nor erase OS-owned gallery images or third-party IME buffers.
- The app does not claim hard cancellation of ML Kit's native task; timeout invalidates the UI generation and suppresses late results while completion releases the owned `Bitmap` once.
