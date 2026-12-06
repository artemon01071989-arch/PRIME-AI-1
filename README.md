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
