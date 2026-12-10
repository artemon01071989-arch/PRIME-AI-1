# PRIME AI — Firecrawl integration

## What is integrated
- Firecrawl v2 Search for public-web discovery.
- Firecrawl v2 Scrape for reading a user-supplied public HTTP(S) page as Markdown.
- Firecrawl v2 Agent for asynchronous, bounded multi-page research tasks.
- Results are rendered inside PRIME AI; opening a browser is not required for search and scrape.
- API key is encrypted at rest with an AES-GCM key held by Android Keystore. It is not embedded in source code or APK.

## Setup
1. Create or obtain a Firecrawl API key from the user's own Firecrawl account.
2. Open PRIME AI → OSINT → FIRECRAWL.
3. Paste the key and tap **ЗБЕРЕГТИ API KEY ЗАШИФРОВАНО**.
4. Choose Search, Scrape, or AI Agent and run a query.

## API
The Android adapter calls the official HTTPS endpoints:
- POST /v2/search
- POST /v2/scrape
- POST /v2/agent
- GET /v2/agent/{jobId} while the job is pending

The implementation uses OkHttp and Android's org.json; no Firecrawl server source is copied into the app.

## Limits and privacy
- Search/Scrape/Agent availability and quotas depend on Firecrawl plan and API access.
- Agent polling is bounded to 60 seconds. If it is still running, retry later.
- The API key is stored encrypted on this device. Uninstalling the app or clearing app data can make it unavailable.
- Only public URLs and data the user is authorized to access should be submitted. Do not attempt to bypass login, paywalls, access controls, or robots.txt.
- Search hits are leads, not identity proof. Confirm claims at their original sources.
- Firecrawl's upstream repository is primarily AGPL-3.0. This adapter only calls the service API and does not copy or link Firecrawl server source. Review AGPL obligations before redistributing any upstream components.

## Upstream
- https://github.com/firecrawl/firecrawl
- https://docs.firecrawl.dev/
