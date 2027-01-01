# Friday-voice-ai

> **Project status — M1 is complete; M2 device acceptance remains in progress; M3 Round 1 is merged and its main-branch CI is green.** The owner reports successful Redmi testing of English, Hindi and Hinglish offline speech recognition, including operation in Airplane mode. M3 uses sherpa-onnx v2.0.4; the owner imports the model files and Friday does not download models or use cloud recognition.

Your personal Android voice assistant project, designed around owner verification, a code word and a PIN. Screen-off use is limited because many actions need the phone to be unlocked. Android first, then iOS and Windows.

[![Android CI](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/MANayab/Friday-voice-ai/actions/workflows/android-ci.yml)

## Project status

The core tool registry, deterministic English/Hindi/Hinglish command router, flashlight tool and Android Clock timer handoff are merged. M1 Module 3 adds CPU-only llama.cpp inference and a button-driven on-device benchmark. The owner can import Qwen3.5-0.8B or Qwen3.5-2B Q4_K_M GGUF files with Android's file picker; Friday verifies SHA-256 and stores them privately. Qwen3.5-2B is the selected default; Qwen3.5-0.8B remains the fast alternative. MiniCPM5-1B is retired from the recommended shortlist after 15/15 blank Redmi measured runs, although its legacy importer/selector remains unchanged in this PR. The app does not download models and does not request Android INTERNET permission. It includes a typed prompt/reply control and a single-model benchmark. LLM output is text-only and cannot execute device tools.

The app requests microphone permission only after the owner taps Start on the manual STT screen. Audio is captured for up to 15 seconds, processed locally in memory, and displayed for review; recognized text is never dispatched as a command. The sherpa-onnx runtime and model files are not bundled into Friday's APK. The debug APK contains -O3 -DNDEBUG optimized native inference code. Redmi results for Qwen3.5-2B were 1,187.70 ms median TTFT, 6.69 tokens/sec and 2,651.40 MB sampled peak process PSS; Qwen3.5-0.8B measured 488 ms and 15.2 tokens/sec, with poor Hindi quality reported. The 2B model's memory footprint and response latency remain risks. M2 adds a manual test screen using Android's installed offline TTS voices. On the Redmi, the owner tested English and Hindi playback and Stop successfully; Romanized Hinglish pronunciation remains imperfect, and the missing-offline-voice message has not yet been tested. M2 acceptance therefore remains open. For M3 Round 1, the owner reports that the English/Hindi model imported successfully, English and Hindi transcripts were correct, the separate Hinglish model imported and transcribed successfully, and all three recognition paths continued working in Airplane mode. The Hinglish connected-versus-Airplane-mode attempts used different sentences, so no accuracy improvement can be attributed to Airplane mode. These are owner-reported device results; latency, memory and a controlled accuracy comparison were not measured.

## Project documents

- [Product plan and milestone status](docs/PLAN.md)
- [Android Studio setup](docs/ANDROID_STUDIO.md)
- [Third-party components and licenses](docs/THIRD_PARTY.md)
- [Model benchmark instructions and model file verification](docs/LLM_BENCHMARK.md)
