# Friday-voice-ai

> **Project status — M1 Module 3 is under review.** The app now includes a pinned llama.cpp native CPU engine and an in-app benchmark harness for three user-imported Q4_K_M chat models. The owner must complete the Redmi benchmark test before M1 can be considered complete. No voice pipeline or background service is included.

Your personal Android voice assistant project, designed around owner verification, a code word and a PIN. Screen-off use is limited because many actions need the phone to be unlocked. Android first, then iOS and Windows.

[![Android CI](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml)

## Project status

The core tool registry, deterministic English/Hindi/Hinglish command router, flashlight tool and Android Clock timer handoff are merged. M1 Module 3 adds CPU-only llama.cpp inference and a button-driven on-device benchmark. The owner can import Qwen3.5-0.8B, MiniCPM5-1B or Qwen3.5-2B Q4_K_M GGUF files with Android's file picker; Friday verifies SHA-256 and stores them privately. The owner selects one candidate for a five-run benchmark at exactly 2 CPU threads. The app does not download models and does not request Android INTERNET permission. It includes a typed prompt/reply control and a single-model benchmark. LLM output is text-only and cannot execute device tools.

The debug APK contains -O3 -DNDEBUG optimized native inference code so debug-build speed measurements are meaningful. Actual model speed and language quality still need to be measured on the owner's Redmi Note 14 5G; CI does not claim device performance.

## Project documents

- [Product plan and milestone status](docs/PLAN.md)
- [Android Studio setup](docs/ANDROID_STUDIO.md)
- [Third-party components and licenses](docs/THIRD_PARTY.md)
- [Model benchmark instructions and model file verification](docs/LLM_BENCHMARK.md)
