# PRIME AI

Android application starter for the PRIME AI project.

## Current status
This repository contains an initial native Android shell with a Ukrainian black-and-gold interface, navigation placeholders for chat, image tools, plugin management and settings, plus a GitHub Actions debug-APK build.

**This is an early development build, not the finished AI assistant.** The chat UI is currently a placeholder; image generation/editing, secure online inference, offline model runtime, voice, document tools and a real signed release APK still need implementation and testing.

## Build
Open in Android Studio or run:

```bash
gradle assembleDebug
```

GitHub Actions builds a debug APK on pushes to `main` and manual workflow dispatch. Download it from the workflow run's Artifacts section.

## Security
Do not commit API keys or model credentials. The current settings screen is a prototype and does not yet call an AI service.


## OSINT: Sherlock username search

PRIME AI includes a native Android adapter for the official Sherlock site manifest. The bundled upstream `sherlock_project/resources/data.json` is from [sherlock-project/sherlock](https://github.com/sherlock-project/sherlock) and is distributed under the MIT license (see `app/src/main/assets/sherlock/LICENSE`). The app checks public profile URLs directly from the device, excludes entries marked NSFW by default, and can refresh the manifest from the upstream data endpoint. It does not bundle or execute Sherlock's Python CLI; this Kotlin adapter implements the manifest-based checks on Android. Results are heuristic and can be affected by CAPTCHAs, WAFs, rate limits, and site changes.

The Android instrumentation test validates that the bundled manifest contains at least 400 sites and at least 350 non-NSFW entries.


## OSINT: Maigret and public Telegram search

The Android OSINT screen now includes a Maigret-compatible adapter. It downloads the official Maigret `maigret/resources/data.json` database from the upstream repository, caches it locally, and checks up to 300 public profiles using conservative GET-based checks. It is not the full Python Maigret runtime: site-specific POST/authentication/advanced checks are skipped, and CAPTCHA/WAF/rate limits can cause false negatives or uncertain results. Results are leads and must be manually verified.

A separate Telegram OSINT screen searches public, search-engine-indexed Telegram references and public Telegram/VK mentions. The supplied third-party ID bot and the public username-to-ID bot are opened externally; PRIME AI does not intercept their replies. A separate read-only Tosint-inspired screen queries the user's own Bot API token for `getMe`, webhook host, commands, and metadata/member counts for a chat the bot can access. It does not export message history or inspect other people's private DMs. No hidden phone numbers, leaked credentials, or unauthorized databases are accessed.

Additional open-source projects evaluated for possible future adapters: [Maigret](https://github.com/soxoj/maigret), [Sherlock](https://github.com/sherlock-project/sherlock), [Blackbird](https://github.com/antoniaci/blackbird), [Tosint](https://github.com/drego85/tosint), and [Telepathy Community](https://github.com/prose-intelligence-ltd/Telepathy-Community). Telepathy Community's README warns that it is not actively maintained and that its default-branch installation is broken. Each project must be checked for maintenance, license compatibility, Android feasibility, and safe data scope before embedding.



## OSINT: phone-number analysis

The Android app includes a local phone-number analysis screen powered by Google's Java [libphonenumber](https://github.com/google/libphonenumber) library (Apache-2.0), the Android-compatible equivalent for the core parsing/formatting/validation tasks provided by the Swift-only PhoneNumberKit. It supports possible/valid number checks against numbering-plan metadata, country/region inference, number type classification, E.164/international/national formatting, and extracting candidate numbers from pasted text. Processing is local on-device. It does not identify a subscriber, reveal a private person's identity or hidden phone number, confirm that a number is assigned/active, or establish current carrier ownership. The PhoneNumberKit repository at `marmelroy/PhoneNumberKit` is frozen; active Swift development moved to [PhoneNumberKit/PhoneNumberKit](https://github.com/PhoneNumberKit/PhoneNumberKit). Android uses Google's Java library directly, currently pinned to `9.0.45`.

## OSINT: native X-OSINT modules

A native Android screen inspired by the public workflows in [TermuxHackz/X-osint](https://github.com/TermuxHackz/X-osint) adds:
- IP intelligence through IPWho.is and RDAP (network/ASN and approximate IP geolocation);
- DNS and domain registration lookups through Google DNS-over-HTTPS and RDAP;
- email-domain checks for MX, SPF and DMARC records (does not verify a mailbox or identify its owner);
- VIN decoding through the public NHTSA vPIC service;
- CVE keyword search through the NIST NVD API.

This is an independent Kotlin implementation using public service APIs; the upstream GPL-3.0 Python program is not copied or embedded. Network lookups require internet access and send the entered query to the selected service. IP geolocation is approximate, not GPS. No private accounts, message histories, leaked databases, subscriber identities, or covert tracking are accessed. Results are informational leads and should be independently verified.


## TEL-AGENT CONNECT

The Android app includes a lightweight connection screen for a separately hosted Tel-Agent installation. It stores the server base URL locally, checks the public `/health` endpoint, and opens the Tel-Agent dashboard. The Android app does not bundle or run Tel-Agent's Python/FastAPI/LiveKit/Redis stack.

This is an initial connectivity bridge only: authenticated conversation browsing, call controls, SIP configuration and transcript synchronization are not implemented yet. Tel-Agent must be installed and secured separately; use HTTPS or a private VPN, keep credentials out of the app's public settings, and enable recording notices/consent where calls are recorded.


## Digital Engineering Lab • дослідницькі матеріали

The app includes a Ukrainian in-app research index for the open-source projects supplied during development:
- [PhoneNumberKit](https://github.com/PhoneNumberKit/PhoneNumberKit): Swift phone-number parsing/formatting reference. Android implementation uses Google's Java libphonenumber.
- [TruecallerJS](https://github.com/sumithemmadi/truecallerjs): documented as a research reference for OTP onboarding, installation ID, single-number and bulk lookup, and response formatting. It uses undocumented Truecaller endpoints and is not integrated as a live client; no account tokens are stored by this module.
- [PhoneInfoga](https://github.com/sundowndev/phoneinfoga) and [Phunter](https://github.com/N0rz3/Phunter): phone OSINT workflow references. Any future adapters must use permitted public sources and clearly label unverified results.
- [Device Activity Tracker](https://github.com/gommzystudio/device-activity-tracker): RTT measurement/history/chart concepts are documented for an explicit opt-in test between the user's own devices/accounts only. No stealth monitoring or silent probes of third parties are implemented.
- [X-osint](https://github.com/TermuxHackz/X-osint): native public-data subset is implemented in the X-OSINT screen (IP, DNS/RDAP, email-domain records, VIN, CVE).
- [Tel-Agent](https://github.com/Dpro-at/Tel-Agent): separately hosted voice-AI gateway; PRIME AI currently provides the initial server connection/health-check screen.

The Digital Engineering Lab is a research index and learning screen, not a claim that every upstream feature has been ported. Each upstream project retains its own license and service terms; the app does not copy their source code into the Android client. Testing is restricted to owned accounts/devices or systems with explicit authorization. No hidden tracking, authentication bypass, or unauthorized access to private records is implemented.



## The Spy's Job • OSINT Lab

Research reference: [XDeadHackerX/The_spy_job](https://github.com/XDeadHackerX/The_spy_job), version 2.1, Python/Bash, GPL-3.0. PRIME AI adds a native Android workflow screen routing to existing modules: Sherlock and Maigret username checks, X-OSINT domain/DNS/RDAP and email-domain checks, Phone OSINT, public Telegram search, and the image studio. Public YouTube analysis is documented as an API-based future integration. The upstream GPL source is not bundled or copied.

The original tool advertises website/company, person, nickname, social-network, email, phone, public-IP, YouTube video/channel, and image workflows. PRIME AI does not reproduce account-existence probing, private-profile extraction, covert identity discovery, stealth tracking, or unauthorized port scanning. Active security checks are limited to systems owned by the user or explicitly authorized. EXIF processing must be limited to images the user is entitled to inspect.



## Dial2Verify Twilio • legacy reference

Reference: [natsu90/dial2verify-twilio](https://github.com/natsu90/dial2verify-twilio), MIT-licensed Lumen/PHP project. It verifies a submitted number by asking the user to place a missed call to a Twilio number within a short time window, then using Twilio call-status callbacks. The upstream README marks the project deprecated and explicitly warns that caller ID spoofing makes this unsuitable for secure authentication. PRIME AI documents this as a security anti-pattern and does not port the missed-call verification flow. For an app that genuinely needs phone ownership verification, prefer the current [Twilio Verify API](https://www.twilio.com/docs/verify) with OTP, server-side credentials, rate limits, expiry, and abuse controls; never embed Twilio secrets in the Android APK. This feature is not needed for PRIME AI's current personal-use OSINT workflow.



## Inspector (N0rz3) • phone OSINT reference

Reviewed [N0rz3/Inspector](https://github.com/N0rz3/Inspector), a Python 3.10+ GPL-3.0 command-line tool primarily tailored to French phone numbers. It uses the Python phonenumbers package for validity, number type, formatting, region/time zone and carrier metadata, then queries external Free-Lookup and reputation pages. It also invokes Ignorant modules for Amazon and Instagram phone-based account-existence checks. PRIME AI does not port those account-enumeration checks: they can expose whether a person has an account on a third-party service and depend on unstable service endpoints/rate limits. The safe number-parsing functions are already covered by PRIME AI's native Google libphonenumber module; reputation references, if added later, must be public, attributed, timestamped and clearly marked unverified. Carrier/region metadata does not identify an owner or establish precise location.



## GetContact Telegram bot • private API review

Reviewed [v1a0/telegram-getcontact-bot](https://github.com/v1a0/telegram-getcontact-bot). It calls GetContact's unofficial private API and returns a display name, crowd-sourced number tags, and subscription quota fields. Its README instructs users to extract TOKEN and FINAL_KEY from GetContact's private Android app preferences; its source reproduces the app's encrypted request protocol and calls private endpoints. PRIME AI does not extract app secrets, impersonate the official client, or retrieve third-party crowd-sourced contact tags. These tags can expose personal information supplied by other users, and unofficial clients put the account token at risk. The existing native Phone OSINT checks (number parsing, validity, region/type metadata and clearly attributed public reputation references) remain the supported approach. See [the source README](https://github.com/v1a0/telegram-getcontact-bot) and [bot implementation](https://github.com/v1a0/telegram-getcontact-bot/blob/master/bot.py).
