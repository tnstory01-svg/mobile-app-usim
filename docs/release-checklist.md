# Release Checklist

- [x] Single-module Kotlin + Compose Android app (`minSdk = 29`, `targetSdk = 35`, no Hilt)
- [x] Edge-to-edge + `safeDrawing` + `imePadding` + adaptive bottom CTA + 200% font scale + Light/Dark M3 theme
- [x] Merged manifest verified free of `CAMERA`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_PHONE_STATE`, `INTERNET`
- [x] `switchAfterDownload = false` enforced to protect active physical USIM
- [ ] Signed `activation-feasibility-probe` physical evidence on 2 OEM devices (API 29+ & current)
- [ ] Two-OEM TalkBack, Switch Access, contrast, and 200% font-scale manual verification
- [ ] 12-person novice comprehension study (≥10/12 completion, 0 critical misunderstandings)
- [ ] Release keystore signing and Google Play Data Safety submission
