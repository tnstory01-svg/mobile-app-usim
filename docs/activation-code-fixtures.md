# Activation Code Fixtures (SGP.22 v2.5 §4.1 Subset)

All fixtures below are synthetic, non-secret test vectors matching `ActivationCodeParserTest.kt`. Never commit real carrier activation codes or QR images.

## Accepted fixtures
| Source | Input | Expected Normalized Body | Notes |
|---|---|---|---|
| `QR_ENVELOPE` | `LPA:1$SMDP.GSMA.COM$04386-AGYFT-A74Y8-3F815$1.3.6.1.4.1.31746$1` | `1$SMDP.GSMA.COM$04386-AGYFT-A74Y8-3F815$1.3.6.1.4.1.31746$1` | Android doc-style body + OID + confirmation-required flag |
| `QR_ENVELOPE` | `LPA:1$smdp.example.com$MATCH-001$$1` | `1$smdp.example.com$MATCH-001$$1` | Empty OID slot preserved, confirmation-required flag `1` |
| `QR_ENVELOPE` | `LPA:1$smdp.example.com$` | `1$smdp.example.com$` | Empty MatchingID allowed |
| `QR_ENVELOPE` | `LPA:1$smdp.example.com$MATCH-001$1.3.6.1.4.1.31746$1$future` | `1$smdp.example.com$MATCH-001$1.3.6.1.4.1.31746$1$future` | Forward extension preserved (up to 4 fields, ≤64 chars each) |
| `MANUAL_BODY` | `1$SMDP.GSMA.COM$04386-AGYFT-A74Y8-3F815$1.3.6.1.4.1.31746` | `1$SMDP.GSMA.COM$04386-AGYFT-A74Y8-3F815$1.3.6.1.4.1.31746` | Exact encoded body without `LPA:` envelope |
| `HTTPS_LINK` | `https://gift.example/e?activationCode=1%24smdp.example.com%24MATCH-001` | `1$smdp.example.com$MATCH-001` | Single `activationCode` query key, strict UTF-8 percent-decode |
| `HTTPS_LINK` | `https://gift.example/e?lpa=1%24smdp.example.com%24MATCH-001%24%241` | `1$smdp.example.com$MATCH-001$$1` | Single `lpa` query key, empty OID preserved |

## Rejected fixtures
- `QR_ENVELOPE` missing `LPA:` envelope → `LOCAL_FORMAT`
- `MANUAL_BODY` containing `LPA:` envelope → `ENVELOPE_NOT_ALLOWED`
- `MANUAL_BODY` containing `https://` URL or inner whitespace → `LOCAL_FORMAT`
- Version `2$` → `UNSUPPORTED_VERSION`
- Lowercase MatchingID, malformed OID (`1.02.3`), flag `$0` or `$CODE` → `LOCAL_FORMAT`
- More than 4 forward extensions or extension length > 64 → `UNSUPPORTED_FORWARD_EXTENSION`
- Encoded body length 256 ASCII chars → `PAYLOAD_TOO_LARGE`
- `HTTPS_LINK` with fragment `#`, user-info `@`, extra/duplicate params, malformed `%`, invalid UTF-8, or `LPA:` in decoded value → `INVALID_HTTPS_LINK` / `ENVELOPE_NOT_ALLOWED`
