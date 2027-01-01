# Friday-voice-ai

> **Project status — M1 Module 2 is in progress.** The typed English, Hindi and Hinglish command router, flashlight and timer tools, and minimal on-device text test screen are under development. M1 is not complete; no voice, LLM or background service is included.

Your personal Android voice assistant project, designed around owner verification, a code word and a PIN. Screen-off use is limited because many actions need the phone to be unlocked. Android first, then iOS and Windows.

[![Android CI](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml)

## Project status

The core registry and typed tool API are merged. This Module 2 change adds deterministic text command routing and flashlight/timer tool integrations through ToolRegistry. Timer execution is in-process and is not guaranteed to continue if the app process is stopped. Voice, an LLM, wake word and background service remain planned work.

## Project documents

- [Product plan and milestone status](docs/PLAN.md)
- [Android Studio setup](docs/ANDROID_STUDIO.md)
- [Third-party components and licenses](docs/THIRD_PARTY.md)
