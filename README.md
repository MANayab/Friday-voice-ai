# Friday-voice-ai

> **Project status — M1 Module 3 is under review.** The owner has completed Redmi model testing and selected Qwen3.5-2B Q4_K_M as Friday's default, with Qwen3.5-0.8B as a fast alternative. The final updated-head CI run must pass before PR #6 is marked ready for review. No voice pipeline or background service is included.

Your personal Android voice assistant project, designed around owner verification, a code word and a PIN. Screen-off use is limited because many actions need the phone to be unlocked. Android first, then iOS and Windows.

[![Android CI](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml)

## Project status

The core tool registry, deterministic English/Hindi/Hinglish command router, flashlight tool and Android Clock timer handoff are merged. M1 Module 3 adds CPU-only llama.cpp inference and a button-driven on-device benchmark. The owner can import Qwen3.5-0.8B or Qwen3.5-2B Q4_K_M GGUF files with Android's file picker; Friday verifies SHA-256 and stores them privately. Qwen3.5-2B is the selected default; Qwen3.5-0.8B remains the fast alternative. MiniCPM5-1B is retired from the recommended shortlist after 15/15 blank Redmi measured runs, although its legacy importer/selector remains unchanged in this PR. The app does not download models and does not request Android INTERNET permission. It includes a typed prompt/reply control and a single-model benchmark. LLM output is text-only and cannot execute device tools.

The debug APK contains -O3 -DNDEBUG optimized native inference code. Redmi results for Qwen3.5-2B were 1,187.70 ms median TTFT, 6.69 tokens/sec and 2,651.40 MB sampled peak process PSS; Qwen3.5-0.8B measured 488 ms and 15.2 tokens/sec, with poor Hindi quality reported. The 2B model's memory footprint and response latency remain risks. CI does not claim device performance.

## Project documents

- [Product plan and milestone status](docs/PLAN.md)
- [Android Studio setup](docs/ANDROID_STUDIO.md)
- [Third-party components and licenses](docs/THIRD_PARTY.md)
- [Model benchmark instructions and model file verification](docs/LLM_BENCHMARK.md)
