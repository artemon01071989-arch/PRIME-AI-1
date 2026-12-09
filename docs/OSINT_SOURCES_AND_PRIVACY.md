# PRIME AI OSINT sources and privacy boundaries

This document describes the public-source adapters and the user-authorized local-data workflows.

## Public sources implemented

| Source | Use | Notes |
|---|---|---|
| DuckDuckGo HTML, Bing HTML, Yahoo HTML | Broad web search | Best-effort HTML parsing; selectors and access may change. |
| GDELT DOC API | Public news and media mentions | Coverage is not complete; query results are leads. |
| Wikidata API | Public structured entities | Same-name results must not be treated as identity confirmation. |
| GitHub Search API | Public repositories | Does not search private repositories or private account content. |
| ICANN RDAP via rdap.org | Domain and IP registration records | Registrant details may be redacted; registry data does not identify a person. |
| Cloudflare DNS-over-HTTPS | A, AAAA, MX, NS and TXT records | DNS answers are technical records, not proof of ownership. |
| Internet Archive Wayback Machine | Public archived pages | An absent snapshot does not mean a page never existed. |

## Phone number workflow

- Parse and normalize the number with Google libphonenumber on-device.
- Search the normalized E.164 form and digit-only variant in public web and public-data sources.
- Search an imported TXT/JSON/HTML archive that the user selected and stored locally.
- No subscriber identity, hidden phonebook, private GetContact tags, account-existence probing, OTP interception or carrier-internal lookup is performed.
- Public web matches are not proof that a page refers to the number's current owner.

## Photo workflow

- The user can select multiple images to create a local photo library (maximum 200 selected URIs).
- A selected query photo is compared against that library using a perceptual hash on the device. The app stores URI references and does not upload those images for local matching.
- Public reverse-image services can be opened separately. The app uses Android's share chooser; the user must choose the destination app/service and confirm any upload.
- Similarity is approximate. A match is not identity recognition, provenance verification or proof of ownership.
- No private image database, social-network private album or closed platform is queried without an official authorized integration.

## User-owned private sources

The existing import workflow stores a user-selected TXT/JSON/HTML export locally on the device and supports local text search. Phone-number matching can be run against that imported archive. The app may later add provider-specific OAuth/API connectors only where the provider documents the API and the user explicitly grants the required scopes.

## API keys and terms

No API key is hard-coded in the APK. Optional providers that require credentials must be added through a secure credential store and must comply with the provider's terms, rate limits, attribution and commercial-use restrictions. In particular, free community API tiers are not automatically licensed for redistribution or use inside a third-party product.

## Reliability labels

- RDAP/DNS records are marked as returned by their source.
- News, repository and search-engine hits remain unverified leads.
- A source result does not prove identity, ownership, location or current control of an account.
