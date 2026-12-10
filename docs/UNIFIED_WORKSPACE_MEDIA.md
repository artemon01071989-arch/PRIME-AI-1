# PRIME AI — Unified Workspace and Media

## Navigation
The drawer is intentionally reduced to five functional destinations:
- Chat
- Agents & Research (Agent Hub, Professional OSINT, OSINT, Firecrawl and specialist OSINT tools)
- Media & Style (media search, image studio, and assistant tone)
- Tools (Cyber Lab, Digital Engineering, analysis, learning)
- Data & Connections (plugins, trusted storage, accounts, remote access, Tel-Agent)

Settings remain in the drawer footer. Secondary destinations are grouped in compact native selection dialogs instead of taking separate top-level rows.

## Media & Style
- Search queries use the existing in-app OpenWebSearchHelper and render source title, snippet and URL in PRIME AI.
- The 18+ checkbox is a client-side friction gate for adult-themed search terms, not identity or age verification. Search is limited to legal public material.
- Image creation/editing routes to the existing AI Photo Studio. Actual generation availability depends on the configured provider and its policy.
- Assistant tone preference (Normal / Direct / Profanity) is stored locally and added to the chat system instruction. It does not disable safety or accuracy requirements.

## Safety and privacy
- Do not generate or edit intimate imagery of real people without their explicit consent.
- Never create sexual content involving minors.
- Do not scrape private accounts or bypass access controls. Use official, authorized account integrations.
- Adult search must respect local law, provider terms, and user age restrictions.

## Implementation notes
This change reuses the existing Activity navigation and search/image helpers. It does not claim that an image provider supports explicit adult generation. The age checkbox is not a legally reliable age-verification mechanism; production release should use the applicable store/provider age-rating and access controls.
