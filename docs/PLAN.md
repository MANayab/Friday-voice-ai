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
- llama.cpp for a later on-device LLM evaluation.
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
| M1 | Text core loop foundation | In progress — Module 2 command router and device tools under review |
| M2 | Text-to-speech | Planned |
| M3 | Speech-to-text | Planned |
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

- Deterministic rule-based command routing for typed English, Hindi and Hinglish input.
- Flashlight on/off and countdown timer tools implemented as core Tool contracts and routed only through ToolRegistry.
- Android adapters use CameraManager.setTorchMode and CountDownTimer.
- A minimal Compose text input and result line provide a manual test surface.
- No LLM, microphone, speech recognition, wake word, foreground service, or background timer guarantee is included.
- Timer durations are passed as non-negative Long seconds and limited to 1 second through 24 hours.
- Status: implementation is under review in PR for branch m1/command-router; M1 remains in progress until the owner merges and main CI is verified.

M1 Module 2 is not complete until the owner reviews and merges its PR and the resulting main CI succeeds. Do not begin the next module without the owner's explicit approval.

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

## LLM evaluation plan (future work)

No model is selected or bundled yet. When the app has a suitable text/voice integration point, evaluate:
- Qwen3.5-0.8B at Q4.
- One Apache-2.0-compatible model in the approximately 1B parameter class.

Run the comparison on the target Redmi Note 14 5G, record model file size, RAM use, time to first token, generation speed, thermal behavior and output quality. Prefer responsiveness and reliable operation over model size or benchmark scores. Confirm the exact model version, quantization and license before downloading or bundling anything. This document records a plan only; no benchmark has been run.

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
- Screen-off use is limited because many actions need the phone to be unlocked. Background execution and battery behavior must be tested on the target HyperOS device.
- The current timer is in-process only; it is not a guaranteed alarm and may stop if Friday's process is terminated.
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
