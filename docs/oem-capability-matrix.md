# OEM Capability & Mobile Layout Matrix

Do not record secrets, IMEIs, phone numbers, IMSIs, QR images, or activation codes here.

| OEM / Model | Android / API | eSIM Feature | eUICC Enabled | Physical USIM Continuity | Layout Checks (Compact/Landscape/Split-Screen/200% Font) | TalkBack & Switch Access | Verdict |
|---|---|---|---|---|---|---|---|
| Pending | API 29+ (minSdk) | Pending | Pending | Pending | Pending | Pending | Pending |
| Pending | API 34/35 (current) | Pending | Pending | Pending | Pending | Pending | Pending |

## Mobile Layout Acceptance Checklist
- Narrow compact phone (`< 360dp` width): no clipping or horizontal overflow, buttons wrap cleanly.
- Landscape / split-screen (`< 560dp` height): bottom CTA automatically moves into scroll container.
- Foldable / tablet (`>= 600dp` width): content centered at `maxWidth = 640dp` with `32dp` padding.
- System insets: `enableEdgeToEdge()` + `WindowInsets.safeDrawing` + `imePadding()` verified against gesture bar, notch/cutout, and soft keyboard.
- Font scale 200%: generous Korean line heights (`~1.45×`), `softWrap = true`, CTA moves into scroll content at `>= 1.5×`.
