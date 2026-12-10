# PRIME AI — Agent Hub & Professional OSINT

## Expert Mode
The app settings include a user-controlled Expert Mode. It asks the connected model for deeper structured analysis, explicit assumptions and limitations, complete code examples with tests, and evidence-aware OSINT reporting. It changes response depth and structure only; it does not bypass provider safeguards, grant access to private data, or remove legal/privacy limits.

## Product direction
The Android application is the Ukrainian-language, black/gold control surface. A separate backend is the preferred place for heavyweight orchestration (AutoGPT), web crawling, scheduled jobs and optional model serving. The phone remains the primary client and may perform lightweight/offline tasks.

## Agent directory
The app registry is in `PrimeAgentCatalog.kt`. It lists:
- PRIME Orchestrator
- Professional OSINT
- Web Research / Firecrawl
- Sherlock and Maigret username research
- Phone & Email
- Photo Intelligence
- Telegram OSINT
- Data Analyst
- Code Engineer
- Cyber Lab
- Automation Agent
- Image Studio
- Digital Engineering
- Document & Report

Each card describes what is available and explicitly labels partial or backend-dependent capabilities. A registry entry is not a claim that a remote service is configured.

## Professional OSINT workflow
The mobile workflow accepts a research query and optional identifier category, runs public-web search through DuckDuckGo, Bing and Yahoo adapters, deduplicates URLs, shows provider diagnostics, and optionally adds Firecrawl results when the user has configured their own key. Results are leads, not identity verification. Reports should preserve source URL, source engine and retrieval time.

Recommended next backend stages:
1. Normalize evidence into case, entity, observation and source records.
2. Add GDELT, Wikidata, GitHub, ICANN RDAP, DNS-over-HTTPS and Wayback adapters already represented in the OSINT expansion work.
3. Add Firecrawl search/scrape/agent orchestration behind a backend proxy to protect keys.
4. Add cross-source corroboration, confidence rationale, timeline and relationship graph.
5. Add exportable report with query history, collection timestamp, citations and limitations.


## Specialized modules now wired into Professional OSINT
- Name / organization: query variations and public profile/code-hosting mentions.
- Username: validates the public username format and searches public web mentions.
- Phone: offline E.164 normalization and numbering-plan checks with libphonenumber; does not identify subscribers.
- Email: syntax plus public DNS MX lookup; does not test mailbox existence or attempt login.
- Domain: public RDAP, DNS A/AAAA/MX/NS/TXT and Wayback index lookups.
- General/public organization: GDELT, Wikidata and public GitHub repository search, merged with web-search results.
- Firecrawl: optional enrichment when the user has supplied their own encrypted API key.
- Evidence summary: counts distinct domains and search engines without claiming identity verification.
- Case workflow: explicit user-triggered AES-GCM encrypted local save, list/reopen last case and share/export report text.

## Privacy, legality and evidence handling
- Search public information or information the user owns / is authorized to access.
- Never attempt password guessing, OTP interception, account takeover, private-profile extraction, hidden subscriber lookup or leaked-data access.
- Do not upload photos without a separate, explicit user action.
- Do not infer that a phone number, photo or username identifies a person from one search hit.
- Keep facts, source claims and analyst hypotheses separate; record contradictions and collection time.
- Use source terms, rate limits, robots rules and applicable law.

## Provider strategy
Free/no-key public endpoints may be enabled by default when their terms and availability allow. Optional API providers are configured by the user in app settings or backend secrets. Paid services must never be activated without explicit consent. API credentials must not be committed to source code or embedded in the APK.

## Current limitations
This feature adds a usable on-device agent directory and a public-web professional OSINT search screen. It does not itself deploy AutoGPT, create API accounts, unlock paid Firecrawl features, or guarantee exhaustive search. Heavyweight backend orchestration, graph visualization, full export formats and additional social network OAuth integrations remain separate implementation stages. The current Android screen now calculates a conservative domain/search-engine corroboration summary and lets the user explicitly save search results into an AES-GCM encrypted local case vault protected by Android Keystore. Saving is user-triggered; no search result is silently retained.
