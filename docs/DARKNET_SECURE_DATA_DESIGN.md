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
