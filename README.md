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
