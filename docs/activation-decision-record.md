# Activation Decision Record

## Status

**Provisional implementation override approved by owner (2026-12-21); physical 2-OEM verification remains required before Play Store release.**

On 2026-12-21, the repository owner explicitly authorized proceeding with full v1 Android native product implementation (`com.tnstory.mobileappusim`, Kotlin + Jetpack Compose) while `activation-feasibility-probe/` remains intact and `docs/activation-feasibility-matrix.md` remains `Pending` pending real physical device evidence.

## Candidate

Use `DownloadableSubscription.forActivationCode(encodedBody)` with `EuiccManager.downloadSubscription(sub, switchAfterDownload = false, callbackPendingIntent)`, then Android's documented resolution callback (`startResolutionActivity`) when required.

## Non-candidates

- Management Settings activities do not transport activation payloads or prove activation (guide/recovery only).
- Undocumented OEM intents, clipboard relay, and permission workarounds are prohibited.
- Provider integration remains deferred.

## Pre-release gate

- Physical 2-OEM (API 29+ and current Android) testing with active physical USIM, TalkBack, Switch Access, 200% font scale, and all negative callback scenarios remains mandatory before Play Store release.
- If physical verification fails on target OEMs, stop release and obtain an explicit owner decision for guide-only scope, provider integration, or a narrower support matrix.
