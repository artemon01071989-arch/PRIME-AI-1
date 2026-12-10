# PRIME AI OSINT Engine Gateway

Optional Linux-side runtime for the native Android PRIME AI app. It installs theHarvester, SpiderFoot and recon-ng in isolated Python environments and exposes an authenticated API. The Android APK does not bundle the Python runtimes.

## Target support

| Target | SpiderFoot | theHarvester | recon-ng |
|---|---:|---:|---:|
| Domain | yes | yes | yes |
| Email | yes | — | — |
| Phone (E.164) | yes | — | — |
| IP | yes | — | — |
| Username | yes | — | — |

theHarvester is domain/organization-focused. SpiderFoot supports email and phone targets. recon-ng is currently enabled only for a passive domain-host module. The mobile bridge forces passive mode; active scans, port scans, brute force and exploitation modules are not exposed.

## Install on a Linux host

Requirements: Docker Engine and Docker Compose plugin. The image build can take several minutes because upstream projects and dependencies are installed.

    cd osint-stack
    cp .env.example .env
    python3 -c "import secrets; print('PRIME_OSINT_API_KEY='+secrets.token_urlsafe(48))" >> .env
    # Remove the placeholder PRIME_OSINT_API_KEY line from .env.
    docker compose build
    docker compose up -d
    docker compose logs -f prime-osint-gateway

The service binds to 127.0.0.1:8765 by default. Do not expose this port directly to the public internet. To use it from Android, put the host behind a private VPN or TLS reverse proxy with authentication and IP restrictions, then configure its HTTPS URL in PRIME AI.

## API

- GET /health — service and installed-tool status.
- GET /v1/capabilities — authenticated engine and target capabilities.
- POST /v1/scans — start a bounded passive scan.
- GET /v1/scans/{scan_id} — scan state and normalized evidence.

Send Authorization: Bearer YOUR_API_KEY. Example JSON body:

    {
      "target": "example.org",
      "target_type": "domain",
      "engines": ["SpiderFoot", "theHarvester", "recon-ng"],
      "consent_confirmed": true,
      "scope": "self_or_consented",
      "mode": "passive"
    }

Use only targets you own or have explicit permission to assess. For phone and email, this bridge runs SpiderFoot only. Results are public-source leads, not proof of identity, ownership, residence or current location. No private social-media APIs, account enumeration, hidden photos, data-broker lookups or breach dumps are queried. These three engines do not provide a private-photo retrieval capability.

Provider API keys belong on the Linux host, never in the APK or chat. Upstream repositories are cloned during image build; review their licenses and versions before redistributing an image. theHarvester currently documents Python 3.14 and uv; SpiderFoot and recon-ng are isolated under Python 3.11 virtual environments.

Scan state is kept in gateway memory and is cleared on restart. This initial bridge is for controlled one-off scans, not durable case management.
