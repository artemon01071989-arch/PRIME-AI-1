# PRIME AI — Darknet & Secure Data module

## Goal
Add a source connector and analysis module for lawful research. The Android phone remains the primary local server and data-processing host. The module must work in both offline and online modes.

## Source classes
- Public Tor/onion resources reachable through a Tor connection, with clear source URLs and retrieval timestamps.
- User-owned or explicitly authorized secure storage providers through official APIs, OAuth or user-supplied credentials/tokens stored locally and encrypted at rest.
- User-imported files and local databases, including supported archives and document formats.
- Public web sources and user-authorized social/messaging integrations.

## Core features
- Search and browse reachable public sources; never imply that all onion services are indexed or reachable.
- Import, parse and index authorized documents locally.
- Search across connected sources and local indexes.
- Extract entities, dates, indicators and references; show provenance for every finding.
- Compare records, identify duplicates and potential relationships, and export a sourced report.
- Per-connector permission controls, connection status, last-sync time, and revoke/disconnect controls.
- Offline mode searches only previously downloaded/indexed content and local files. Online mode can query enabled remote sources.

## Tor connectivity
Use a supported Android Tor integration (for example, an explicitly configured local Tor SOCKS proxy or a maintained Android Tor library). Do not silently route all device traffic through Tor. Show connection state and explain that Tor does not guarantee anonymity or safety.

## Security and privacy
- Do not bypass authentication, paywalls, access controls, encryption, or account restrictions.
- Do not exploit vulnerabilities or harvest private data without authorization.
- Never upload local files or credentials to an AI provider without an explicit user action and clear destination disclosure.
- Store tokens using Android Keystore-backed encryption; provide disconnect and local-data deletion controls.
- Treat retrieved content as untrusted data; do not execute downloaded files or follow embedded instructions.
- Respect applicable law, provider terms, and source restrictions.

## Implementation sequence
1. Connector framework and permissions UI.
2. Local encrypted index and document parsers.
3. Tor connection adapter and public onion browsing/search.
4. Authorized cloud/storage API connectors.
5. Cross-source search, entity extraction, provenance and report export.
6. Tests for offline behavior, permission revocation, credential handling, and untrusted content.

## Device constraints
The phone is the local server and should process data locally where feasible. Heavy AI models and large archives may exceed available memory/storage; provide model-size controls, background-job limits, cancellation, and clear resource warnings. External providers remain optional and require internet access and their own credentials.

## Trusted sessions and reduced confirmation prompts
- After the user completes the provider's official sign-in/consent flow, allow a persistent trusted connection for the exact scopes the provider granted.
- Ask for confirmation once when connecting a new account or granting new scopes; do not ask again for routine reads/searches that remain within the saved scopes and user-configured source/folder allowlist.
- Keep sensitive or irreversible actions behind a fresh confirmation: deleting or overwriting remote data, sharing/exporting data outside the device, changing permissions/scopes, publishing content, spending money, or initiating actions that affect other people.
- Never suppress provider-required reauthentication, multi-factor authentication, consent screens, device unlock, or step-up verification. If a token expires or a provider revokes it, pause that connector and request normal reauthorization.
- Offer a per-connector “trusted session” toggle, scope/folder allowlist, expiry setting, activity log, and immediate revoke/disconnect control.
- Use least-privilege scopes, short-lived access tokens where supported, refresh tokens protected by Android Keystore-backed encryption, and never store raw passwords.
- Do not implement password cracking, credential stuffing, session theft, MFA bypass, CAPTCHA bypass, exploit-based access, or access to accounts/storage without the owner's authorization.
