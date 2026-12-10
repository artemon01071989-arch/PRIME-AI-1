# PRIME AI — OSINT expansion plan

## Goals
- Improve public-web search resilience and surface provider failures.
- Normalize results with URL, source, retrieval time, category and verification status.
- Add focused helpers for phone, email, name, photo and username workflows.
- Restrict private-source searches to files/accounts the user owns or is authorized to access.

## Included in this branch
- `OsintResult.kt`: shared result/report models.
- `OpenWebSearchHelper.kt`: multi-engine adapter, URL de-duplication, redirect unwrapping, timeouts and per-engine diagnostics.
- `PhoneOsintHelper.kt`: local libphonenumber analysis only.
- `EmailOsintHelper.kt`: syntax and public MX lookup only; no mailbox verification.
- `NameSearchHelper.kt`: focused query variants; results are leads, not identity proof.
- `UsernameOsintHelper.kt`: focused public query helper; Sherlock/Maigret remain dedicated modules.
- `PhotoReverseHelper.kt`: user-controlled image sharing; no silent upload.

## Search quality and limitations
Search-engine HTML is unofficial and can change, block automation, or return CAPTCHA/localized pages. Results are unverified leads. For production reliability, add a configured search API provider using a user-owned API key and respect quotas and terms. Do not claim comprehensive coverage.

## Privacy and safety
No password guessing, OTP interception, account takeover, private-profile extraction, hidden subscriber lookup, leaked-database access, covert tracking or unauthorized access. Never upload a selected photo without the user's explicit action. Verify findings independently.
