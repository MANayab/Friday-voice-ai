# Friday — Product Plan

## Product direction

Friday is an owner-only Android voice assistant. The first delivery target is Android; iOS and Windows are later possibilities, not part of the current Android milestone.

The product is intended to support:
- English by default, Hindi and Hinglish, with automatic language switching.
- A conversational Human mode and a concise Robot mode.
- Push-to-talk first, then wake-word operation when the background service is implemented.
- Streaming replies and interruption (barge-in).
- On-device processing where practical, with privacy and clear permission boundaries.

## Planned architecture

The intended voice pipeline is:

1. Wake-word detection and voice activity detection (VAD).
2. Speaker verification.
3. Speech-to-text (STT).
4. Rule-based command routing.
5. A registered device tool or the language model (LLM).
6. Text-to-speech (TTS).

Planned technology choices:
- Kotlin and Jetpack Compose for the Android app.
- A platform-independent Kotlin core module for command contracts and routing.
- Room for local persistence when needed.
- llama.cpp for the implemented M1 Module 3 on-device text inference engine (CPU-only in the first build).
- sherpa-onnx for planned wake-word, VAD, speaker-verification and STT work.
- Android TextToSpeech for the initial speech output.

These are planned integrations, not claims that the components are already implemented. New dependencies and model assets require a license review before adoption.

## Security and privacy requirements

- Friday is designed to respond only to its enrolled owner.
- Voice enrollment is planned for 5–10 phrases recorded in a quiet room.
- Re-enrollment requires the app PIN.
- A PIN is required before sending messages, calling new contacts, deleting data, disabling the app lock, or making payments.
- A PIN is not required for low-risk actions such as music controls, flashlight, timers, or opening apps.
- After three failed PIN attempts, the app must lock out further attempts (planned for M5).
- No analytics, advertising, purchases, or cloud account requirement are planned.
- Permissions must be requested only when a feature needs them, with limitations documented.

## Milestones

| Milestone | Scope | Status |
| --- | --- | --- |
| M1 | Text core loop foundation | Complete — Modules 1–3 merged; PR #6 main CI green (owner-reported) |
| M2 | Text-to-speech | In progress — PR #7 merged; missing-offline-voice device acceptance remains open |
| M3 | Speech-to-text | Round 1 complete — PR #9 merged as `d2f58300c71b54cccadd2b43c6f1769e2d62b7af`; Main CI Run #65 (`53177636885`) passed; Redmi acceptance is owner-reported |
| M4 | Wake word, foreground service and device-specific background behavior | Planned |
| M5 | Voice identity, code word and PIN protection | Planned |
| M6 | Contacts and calls | Planned |
| M7 | YouTube / YouTube Music intents and floating media controls | Planned |
| M8 | WhatsApp workflows | Planned |
| M9 | App lock and phone-lock integration | Planned |
| M10 | Multi-step routines, memory and suggestions | Planned |

### M1 — Module 1 rounds

- Round 0: Repository access and baseline check — complete.
- Round 1: Import existing PC project — skipped because no surviving project files were available.
- Round 2: Android project skeleton, Gradle wrapper and GitHub Actions CI — merged.
- Round 3: Android Studio open, Gradle JDK setup and successful sync — complete.
- Round 4: Typed tool API and registry — merged, with 14 core tests.
- Round 5: Project, Android Studio and third-party license documentation — merged.
- Round 6: Main-branch CI, APK artifact and Android Studio sync — verified.

### M1 — Module 2 (current)

- Deterministic rule-based command routing for typed English, Hindi and Hinglish input. The complete normalized input must match a supported phrase; only the approved edge words “please”, “friday”, “hey friday” and “zara” may be added.
- Inputs containing negation, extra unsupported words, unsupported timer units, decimal durations, cancellation language or partial phrase matches must not produce a ToolCall.
- Flashlight on/off and timer tools are dispatched only through ToolRegistry.
- The Android timer adapter sends ACTION_SET_TIMER to a compatible Clock app with the duration, a Friday label and the documented skip-UI flag.
- The app declares com.android.alarm.permission.SET_ALARM and package visibility for ACTION_SET_TIMER. If no handler is available or launch is rejected, the timer tool returns Error.
- A successful handoff is reported as “Timer request sent to the Clock app”; Friday does not claim that the Clock app accepted or started the timer.
- A timer handed to the Clock app is expected to continue independently of Friday's process, subject to the receiving Clock app and device behavior. This must be checked on the target Redmi device.
- A minimal Compose text input and result line provide a manual test surface. No LLM, microphone, speech recognition, wake word, foreground service or custom countdown service is included.
- Timer durations are passed as Long seconds and limited to 1 second through 24 hours, matching the documented Clock intent length range.
- Status: PR #5 was merged by the owner; main CI run #16 passed, and the owner reports the Redmi device test is complete.

### M1 — Module 3 (completed): native text inference and benchmark harness

- Integrate llama.cpp at exact commit `9965d267ddb48a24f3031691528c0a02b622bd99` (MIT), including its ggml CPU backend.
- Build only `arm64-v8a`; CPU inference first, no GPU backend assumption for the Redmi Dimensity 7025 Ultra.
- Pin Android NDK `27.2.12479018` and CMake `3.22.1`. The native library uses `-O3 -DNDEBUG` even in the debug APK; the Kotlin/UI build remains debuggable.
- No model is bundled or downloaded by the app. The owner imports verified Qwen3.5-0.8B or Qwen3.5-2B Q4_K_M files using Android's system file picker. Qwen3.5-2B is the owner-selected default; Qwen3.5-0.8B is the fast alternative. MiniCPM5-1B is retired from the recommended shortlist after 15/15 blank measured replies in the earlier Redmi test; its existing importer/selector remains unchanged in this docs/default-only update. Friday copies an imported file into private app storage and verifies its SHA-256.
- Benchmark only one selected model at exactly 2 CPU threads, context 1024, greedy sampling, five measured runs after one warm-up, and rotating English/Hindi/Hinglish prompts. Report medians and raw samples for successful replies. No multi-model automatic comparison is performed. The owner selected Qwen3.5-2B as default and Qwen3.5-0.8B as the fast alternative based on Redmi measurements.
- Build the native CPU backend for ARMv8.2-A dotprod and FP16 using `GGML_CPU_ARM_ARCH=armv8.2-a+dotprod+fp16`; CI must verify the exact compile flag. This target is supported by the Cortex-A78/A55 core family used in Dimensity 7025 devices, but the owner must still validate the actual handset's runtime behavior.
- Prompt framing is model-specific. Qwen3.5 uses its non-thinking empty-think assistant prefix. MiniCPM5's OpenBMB tokenizer configuration sets `add_bos_token=false`, so Friday explicitly prepends `<s>` while retaining its no-thinking empty `<think>\\n\\n</think>\\n\\n` suffix. Friday explicitly stops on `<|im_end|>` and also honors llama.cpp's configured EOS/EOT tokens such as `</s>`. Blank replies are FAILED and include sampled token IDs; no zero-speed metric is shown.
- JNI sends prompt UTF-8 bytes and returns output UTF-8 bytes; Kotlin safely decodes a truncated final code point. Hindi and emoji decoder tests cover this path.
- Import and benchmark keep the display awake and lock orientation. The benchmark shows progress/elapsed time, supports cancellation and provides a Copy report button.
- The benchmark button reports model/context load time, TTFT and generation tokens/sec only for successful replies, prompt/output token counts, sampled token IDs, sampled process PSS, sampled Android thermal status and English/Hindi/Hinglish responses for quality review. Blank replies are marked FAILED with token IDs. A one-off typed prompt/reply control can test any imported candidate independently.
- All LLM output is plain text. It is not parsed as tool calls and cannot dispatch ToolRegistry actions. Existing deterministic router and device tools remain separate. The router accepts one optional trailing ASCII full stop or Hindi danda while retaining whole-input matching.
- Android app manifest must not declare `android.permission.INTERNET`. Initial PC Gradle/CMake configuration fetches the pinned llama.cpp source from GitHub; that build-time PC connection is not app runtime network access.
- No microphone, STT, TTS, wake word, background service, cloud API or model auto-download is included. The owner has selected Qwen3.5-2B as the default and Qwen3.5-0.8B as the fast alternative based on Redmi results; CI only verifies compilation and tests.

M1 Module 3 is complete. PR #6 was merged by the owner; the owner reports that the post-merge main CI is green. The merged implementation records the Redmi model evaluation and the owner's Qwen3.5-2B default decision.

### M2 — Round 1: offline Android TTS manual test surface

- Use the Android platform `TextToSpeech` API and the voice data already installed on the device. No Maven/Gradle runtime dependency, external voice asset, app download, cloud API or new Android permission is added.
- Friday selects only voices whose Android `Voice.isNetworkConnectionRequired` property is false. It must not silently fall back to a network-required voice. If the requested offline locale is unavailable, the test screen reports that the owner must install an offline voice in Android's text-to-speech settings.
- A dedicated manual test screen provides a text field, Auto / English / Hindi / Hinglish selection, Speak and Stop controls, and engine/playback status. It is not connected to LLM replies in this round.
- English uses `en-IN`; Hindi uses `hi-IN`; explicit Hinglish uses `en-IN` for Romanized text. Auto selects Hindi when Devanagari characters are present and otherwise selects `en-IN`. Roman Hinglish cannot be reliably distinguished from English without a language model; users must select Hinglish manually.
- Stop flushes the current utterance. The TTS engine is stopped and shut down with the test activity lifecycle.
- Core unit tests cover script/selection-to-locale routing. GitHub Actions can verify core tests and Android compilation, but cannot verify that the Redmi has the required offline voices or that audio is audible.
- Owner tested English and Hindi playback and Stop successfully on the Redmi Note 14 5G. Romanized Hinglish pronunciation remains imperfect. The missing-offline-voice message and the no-network-required-voice path still need handset acceptance before M2 can be declared complete.
- Excluded: automatic LLM reply speech, streaming TTS, barge-in, microphone/STT, wake word, background service, voice cloning, and cloud/network TTS.

### M3 — Round 1: manual offline speech-recognition test

- Use the sherpa-onnx Android AAR v2.0.4 (Apache-2.0), pinned as `com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.4` through JitPack.
- The owner imports model files using Android's document picker. Friday does not download model files, call cloud APIs, or declare INTERNET permission.
- English and Hindi use the multilingual Whisper small export from the approved model repository. The owner explicitly selects English or Hindi; Friday passes the corresponding Whisper language hint.
- Hinglish uses the separate Oriserve Whisper-Hindi2Hinglish-Swift export. The owner explicitly selects Hinglish; the model is configured for Hindi speech transcription and emits Romanized Hinglish according to its model card.
- Each model consists of exactly three selected files: encoder.int8.onnx, decoder.int8.onnx and tokens.txt. Friday copies them into app-private storage using a staging directory so a failed import does not replace a working model.
- Request RECORD_AUDIO only after the owner taps Start. Capture 16 kHz mono PCM for at most 15 seconds, with a visible Stop and transcribe control. Audio is held in memory and is not saved.
- Load the selected model and decode on a worker thread using CPU inference and two threads. Do not claim real-time performance before Redmi measurements.
- Display the transcript for owner review only. Do not send it to FridayCommandRouter, ToolRegistry or the LLM in this round.
- No wake word, always-listening, background microphone service, VAD, speaker verification, streaming transcription, audio persistence, cloud fallback or model auto-download.
- Core tests verify explicit language-to-model mapping. GitHub CI can verify compilation and unit tests, but cannot verify audio quality, model compatibility, or runtime/memory performance on the Redmi Note 14 5G. Those require owner device testing.
- Owner-reported Redmi Note 14 5G device acceptance: English + Hindi model import succeeded; English and Hindi transcription produced correct results; the separate Hinglish model imported and transcribed successfully; and all three recognition paths continued working with Airplane mode enabled.
- The owner used different Hinglish sentences between connected and Airplane-mode attempts. This does not establish that Airplane mode improves recognition accuracy; a controlled comparison with identical audio is still needed before making any comparative accuracy claim.
- GitHub Actions Run #61 (`53158995182`) completed successfully for implementation head `5bd9f4b8043ca7bd1e64e3415d7445bc69e37b01`. This verifies the CI build/tests, not handset performance. No controlled latency, memory or accuracy benchmark has been recorded for STT.
- Status: PR #9 was squash-merged as `d2f58300c71b54cccadd2b43c6f1769e2d62b7af`; Main CI Run #65 (`53177636885`) completed successfully. Device testing remains owner-reported, with no quantitative STT latency, memory or controlled accuracy benchmark. No STT-to-command integration is included.

## M1 technical baseline

- Android application ID: io.github.manayab.friday
- Android namespace: io.github.manayab.friday
- Minimum SDK: 29
- Compile SDK / target SDK: 36
- Java and Kotlin bytecode target: 17
- Gradle wrapper: 9.8.1
- Android Gradle Plugin: 9.4.1
- Kotlin: 2.5.0
- Compose BOM: 2026.04.01
- Core unit-test framework: JUnit 4.13.2

## M1 Module 3 model benchmark

The app contains a button-driven, CPU-only benchmark harness. The owner-selected default is Qwen3.5-2B Q4_K_M at 2 CPU threads; Qwen3.5-0.8B Q4_K_M remains the fast alternative. MiniCPM5-1B is retired from the recommended shortlist after its earlier 15/15 blank Redmi runs, although its legacy importer/selector remains in this PR. Imported files are SHA-256 verified, are not bundled in the APK and are not downloaded by Friday. Sources, licenses, checksums, model-specific prompt framing, fixed test procedure and owner device results are recorded in [docs/LLM_BENCHMARK.md](LLM_BENCHMARK.md).

On the Redmi Note 14 5G, Qwen3.5-2B completed 5/5 runs with 1,187.70 ms median TTFT, 6.69 tokens/sec and 2,651.40 MB sampled peak process PSS (2,557.28 MB sampled increase). English/Hindi/Hinglish samples were coherent but truncated by the 64-token cap; this is not a comprehensive quality evaluation. The 0.8B alternative measured 488 ms TTFT and 15.2 tokens/sec, with poor Hindi quality reported by the owner. Memory pressure and end-to-end spoken latency remain risks. CI only verifies source compilation and unit tests; it is not a device benchmark.

## APPROVED M7 REQUIREMENTS

These requirements were explicitly approved for the later M7 YouTube / YouTube Music milestone. They are planning requirements, not claims that M7 functionality exists today.

1. **YouTube and YouTube Music entry points:** Open YouTube and YouTube Music using supported Android intents and deep links.
2. **Media controls:** Control playback through Android MediaSession / MediaController. Access to another app's media session requires the user to grant Notification Access.
3. **Use the player apps' own PiP/floating behavior:** Prefer YouTube / YouTube Music's own picture-in-picture or floating-window capabilities where available. Do not build a custom video player and do not scrape either service.
4. **Friday-owned mini controller:** Provide a Friday overlay mini controller that can be dragged, snaps to screen corners, and can be resized. It must expose play/pause, next-track, and volume controls.
5. **Voice control of the overlay:** Support the voice commands “minimize”, “move music to the top right”, and “bigger” for the mini controller/window.
6. **Window launch bounds:** Try ActivityOptions.setLaunchBounds when launching the player; if the platform or target app does not honor it, fall back to a normal launch.
7. **Playback while using other apps:** Aim to keep playback available while the user uses other apps, but playback continuity is controlled by the player app and Android. Friday cannot guarantee it.
8. **No Premium assumption:** Do not require YouTube Premium. Be explicit that background playback may be blocked by YouTube / YouTube Music without Premium or by the app's current policy.
9. **Target-device verification and limitations:** Test the behavior on the owner's target Redmi Note 14 5G phone and record actual results and known limitations in docs/LIMITATIONS.md. Do not claim success before those tests are performed.

## Current limitations and risks

- The Android app does not yet implement the voice pipeline.
- No wake-word or always-listening service is implemented.
- Screen-off use is limited because many actions need the phone to be unlocked. The Clock app owns handed-off timers; actual acceptance and ringing behavior must be verified on the target HyperOS device.
- Flashlight access can fail if Android camera resources are busy or the camera service is unavailable.
- Speaker verification must be tested against replay and voice-cloning risks.
- Third-party model and training-data licenses must be reviewed separately.
- WhatsApp automation may be restricted by the service; no unsupported automation is promised.
- YouTube background playback depends on the YouTube app, account and service policy; background playback may be blocked without Premium.
- First spoken word under two seconds is a product target, not a measured result.

## Development rules

- GitHub main is the source of truth.
- GitHub Actions is the official CI evidence.
- Changes are proposed through pull requests for owner review.
- Do not merge, push directly to main, change repository settings, add secrets, or deploy without the owner's explicit approval.
- Do not add dependencies or accept toolchain upgrades without approval and a documented license review.
- Keep each round small; do not begin the next round until the owner explicitly approves it.
