# M1 Module 3 — On-device model benchmark

## Scope

This module adds a CPU-only llama.cpp engine and an in-app button that compares two optional, user-imported GGUF chat models. It does not select a winner; the Redmi measurements and response quality must be reviewed by the owner.

## Exact model files

Both candidates are chat/instruct checkpoints, not Base checkpoints, and both use Q4_K_M.

| Candidate | Exact file | Approx. size | License | SHA-256 |
| --- | --- | ---: | --- | --- |
| Qwen3.5-0.8B | `Qwen3.5-0.8B-Q4_K_M.gguf` from LM Studio Community's Qwen3.5-0.8B GGUF conversion | 528 MB | Apache-2.0 | `f5b14da98939b60bbe1019a964eba656407e1e0b64f1fe3003ff6d650e93bfec` |
| MiniCPM5-1B | `MiniCPM5-1B-Q4_K_M.gguf` from official OpenBMB GGUF files | 688 MB | Apache-2.0 | `81b64d05a23b17b34c475f42b3e72fbde62d4b92cc34541f7a8031d0752deafa` |

Sources:

- [Qwen3.5-0.8B post-trained model](https://huggingface.co/Qwen/Qwen3.5-0.8B)
- [Qwen3.5-0.8B Q4_K_M community GGUF](https://huggingface.co/lmstudio-community/Qwen3.5-0.8B-GGUF)
- [MiniCPM5-1B final post-trained model](https://huggingface.co/openbmb/MiniCPM5-1B)
- [Official OpenBMB MiniCPM5-1B GGUF files](https://huggingface.co/openbmb/MiniCPM5-1B-GGUF)

The Qwen GGUF is a conversion published by LM Studio Community, with Qwen/Qwen3.5-0.8B as its source model. The upstream model tree distinguishes this post-trained checkpoint from Qwen3.5-0.8B-Base. The official ggml-org GGUF repository lists Q4_0, not Q4_K_M, so the benchmark uses the community Q4_K_M conversion. MiniCPM5's official repository identifies the selected file as the final post-trained GGUF; it is not the Base or SFT-only model.

## Embedded chat-template verification and thinking mode

Both selected GGUF chat templates use the same assistant generation prefix when thinking is disabled. The relevant template output is:

```text
<|im_start|>assistant
<think>

</think>

```

- Qwen3.5's tokenizer chat template emits that empty block in its non-thinking branch; its template checks whether `enable_thinking` is explicitly true, otherwise it emits the closed empty block. Qwen3.5-0.8B is documented as non-thinking by default.
- MiniCPM5-1B's official OpenBMB GGUF documentation says `enable_thinking=False` prefills the same empty think block and lets the model answer directly.
- Friday now formats both models with the exact prefix above. It does not omit Qwen's think markers.
- The benchmark uses deterministic greedy sampling for both models. This makes decoding repeatable; it does not reproduce each model publisher's recommended sampling temperatures.

Template references:
- Qwen tokenizer template: https://huggingface.co/Qwen/Qwen3.5-0.8B/blob/95ab6d408b035a1ca532ca6ec09f21071fbf4b22/chat_template.jinja
- Qwen3.5-0.8B model card: https://huggingface.co/Qwen/Qwen3.5-0.8B
- Official OpenBMB MiniCPM5 GGUF README: https://huggingface.co/openbmb/MiniCPM5-1B-GGUF/blob/075694439cc4b49f0fdf565c7e99e72d8ef29379/README.md


## Native build

- llama.cpp commit: 9965d267ddb48a24f3031691528c0a02b622bd99
- Upstream CMake project version at that commit: 1.3.0-dev
- llama.cpp / bundled ggml license: MIT
- Android NDK: 27.2.12479018
- CMake: 3.22.1
- ABI: arm64-v8a
- CPU backend only; no GPU acceleration is assumed.
- The native code is compiled with -O3 -DNDEBUG even for the Android debug APK. Kotlin and the app UI remain debuggable.
- CMake fetches the pinned source on the development PC/CI build. This does not add INTERNET permission to Friday and is not an app runtime download.

## Import and privacy

1. Download each exact GGUF file from the linked model repository to the phone or transfer it to the phone.
2. Open Friday and tap the corresponding Import button.
3. Select the GGUF file using Android's system file picker.
4. Friday copies it into its private app storage and verifies the exact SHA-256 before enabling the benchmark.
5. The model files are not bundled in the APK, committed to Git, or downloaded by Friday. No shared-storage permission or Android INTERNET permission is requested.

The two files total about 1.2 GB. Importing copies them into app-private storage, so allow about 2.5 GB free while the original Downloads copies and private copies coexist. You may delete the original Downloads copies after both imports are verified.

## Fixed benchmark settings

- CPU only; test 2, 4 and 6 inference threads.
- Context size: 1,024 tokens.
- Greedy sampling (temperature-free deterministic selection).
- One warm-up prompt per model/thread setting, excluded from the five measured runs.
- Five measured runs per model/thread setting, rotating English, Hindi and Hinglish prompts.
- Maximum generated output: 64 tokens per measured run.
- Report the median TTFT and median generation tokens/sec from each set of five runs, plus all raw samples.
- Model-first order alternates by thread group: Qwen first at 2 threads, MiniCPM5 first at 4 threads, Qwen first at 6 threads.
- Models are loaded sequentially; both are never resident in the engine at the same time.
- The app displays progress, elapsed time and a Cancel button. Cancellation is checked during native token generation.
- The screen stays awake and orientation is locked during model import and the benchmark. The app handles configuration changes without activity recreation.
- A Copy report button copies the complete report to the Android clipboard.

The app reports load/context setup time, median and raw TTFT/generation speed, prompt/output token counts, sampled process PSS, sampled Android thermal status and response snippets for quality review. A separate one-off text prompt/reply control lets the owner test either imported model; it loads and unloads that model for each request. JNI passes prompts and generated model text as UTF-8 byte arrays; Kotlin decodes them and discards an incomplete trailing code point if generation stops mid-character.

TTFT includes prompt tokenization and prompt evaluation. Generation tokens/sec excludes the first-token TTFT interval. PSS is sampled after model load and after each prompt; it is not a continuous peak-memory measurement. Android thermal status is sampled at load and after prompts; it is a severity category, not a temperature reading.

## Redmi Note 14 5G test procedure

1. Install the CI debug APK on the Redmi Note 14 5G (Android 16 / HyperOS).
2. Keep the phone unplugged, close other heavy apps and let the device cool to room temperature.
3. Import the exact Qwen3.5 and MiniCPM5 files through the in-app file picker.
4. Tap Run benchmark (both models) and wait for both sequential tests to finish. Do not switch away from Friday while the run is active.
5. Review the reported TTFT, generation tokens/sec, load time, sampled PSS and English/Hindi/Hinglish responses.
6. Let the phone cool, then run the benchmark again. Compare repeat runs rather than relying on a single result.
7. Use the one-off text prompt field to ask each model the same additional question if desired.\n8. Check that the existing flashlight and Clock timer commands still behave as before.

CI proves compilation, the requested ARM target flags and core unit tests only. It cannot prove real-device speed, thermal stability, memory headroom or language quality. Do not select a model until the owner reviews the Redmi results.
