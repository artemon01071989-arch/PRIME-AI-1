# PRIME AI OSINT Gateway

This is a separate Linux service. The Android APK does not bundle the Python runtimes.

## Start

1. Install Docker Engine and the Compose plugin on a Linux host.
2. Copy `.env.example` to `.env` and set `PRIME_OSINT_API_KEY` to a unique random secret.
3. Run `docker compose up --build -d`.
4. Keep port 8080 bound to localhost. Publish it only behind a VPN or an HTTPS reverse proxy with access controls.
5. In PRIME AI → OSINT → OSINT Engine Hub, enter the HTTPS URL and the same key.

## API

- `GET /health` — service status and tool availability.
- `GET /v1/capabilities` — authenticated capabilities.
- `POST /v1/scans` — start a consent-confirmed passive scan.
- `GET /v1/scans/{scan_id}` — poll results.

## Scope and safety

The service accepts only a user-confirmed self/consented target. Domain scans are restricted to a syntactically valid domain. IPs must be public (private, loopback, link-local and reserved ranges are rejected). Email, phone and username inputs are treated as exact public search indicators and are not resolved to subscriber identity, home address, private profiles or private photographs. No login bypass, credential stuffing, exploit modules, brute force, or private-data/leak databases are enabled.

TheHarvester and recon-ng are enabled only for domain targets. SpiderFoot is restricted to a passive module allowlist. Tool output is treated as unverified leads and should be checked at source.

## Important

The container build installs upstream projects from their official repositories. Upstream dependency or CLI changes can break a build; check the image build logs and `/health` before using it. This service has not been independently penetration-tested. Do not expose it directly to the public internet.
