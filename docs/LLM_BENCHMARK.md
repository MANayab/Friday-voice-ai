# M1 Module 3 — On-device model benchmark

## Scope

This module provides CPU-only llama.cpp inference and an in-app benchmark for three optional, owner-imported Q4_K_M GGUF chat models. The owner selects exactly one model; Friday runs one warm-up and five measured prompts at exactly 2 CPU threads. It does not automatically compare all candidates or select a winner.

## Exact model files

| Candidate | Exact file | File-page size | License | SHA-256 |
| --- | --- | ---: | --- | --- |
| Qwen3.5-0.8B | `Qwen3.5-0.8B-Q4_K_M.gguf` from LM Studio Community's conversion of post-trained `Qwen/Qwen3.5-0.8B` | 528 MB | Apache-2.0 | `f5b14da98939b60bbe1019a964eba656407e1e0b64f1fe3003ff6d650e93bfec` |
| MiniCPM5-1B | `MiniCPM5-1B-Q4_K_M.gguf` from official OpenBMB GGUF files | 688 MB | Apache-2.0 | `81b64d05a23b17b34c475f42b3e72fbde62d4b92cc34541f7a8031d0752deafa` |
| Qwen3.5-2B | `Qwen3.5-2B-Q4_K_M.gguf` from Unsloth's GGUF conversion of `Qwen/Qwen3.5-2B` | 1.28 GB | Apache-2.0 | `aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223` |

The Hugging Face file pages display rounded sizes; exact byte counts are not exposed there. Friday's import diagnostic reports the exact copied byte count and actual SHA-256. SHA-256 verification remains mandatory.

Sources and direct file downloads:

- Qwen3.5-0.8B base model: https://huggingface.co/Qwen/Qwen3.5-0.8B
- Qwen3.5-0.8B Q4_K_M file: https://huggingface.co/lmstudio-community/Qwen3.5-0.8B-GGUF/resolve/main/Qwen3.5-0.8B-Q4_K_M.gguf
- MiniCPM5-1B final post-trained model: https://huggingface.co/openbmb/MiniCPM5-1B
- Official OpenBMB MiniCPM5-1B GGUF repository: https://huggingface.co/openbmb/MiniCPM5-1B-GGUF
- MiniCPM5-1B Q4_K_M file: https://huggingface.co/openbmb/MiniCPM5-1B-GGUF/resolve/main/MiniCPM5-1B-Q4_K_M.gguf
- Independent technical reproduction of the MiniCPM5-1B GGUF BOS/template failure: https://gianlucamazza.github.io/xllama/phase16-model-scouting.html
- Qwen3.5-2B base model: https://huggingface.co/Qwen/Qwen3.5-2B
- Unsloth Qwen3.5-2B GGUF repository and Q4_K_M file page: https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/blob/main/Qwen3.5-2B-Q4_K_M.gguf
- Qwen3.5-2B direct download: https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf

The Qwen files are community GGUF conversions of the corresponding post-trained Qwen checkpoints, not Base checkpoints. MiniCPM5 uses OpenBMB's final post-trained model, not its Base or SFT-only checkpoint. The Qwen3.5-2B file page declares Apache-2.0, shows 1.28 GB and exposes SHA-256 `aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223`.

## Chat-template, BOS and stop-token audit

### MiniCPM5-1B

The Redmi test exposed blank replies in all 15 measured runs on the previous build. Source inspection found that Friday had incorrectly treated MiniCPM5 as if it shared Qwen's prompt format.

- OpenBMB's published tokenizer configuration sets `add_bos_token=false`. llama.cpp's `llama_tokenize(..., add_special=true, ...)` only inserts BOS when the vocabulary metadata enables it, so Friday's previous prompt had no BOS.
- Friday's previous prompt began with `<|im_start|>user` and did not explicitly add `<s>`. OpenBMB's tokenizer configuration sets `add_bos_token=false`; an independent inspection of the exact vendor GGUF also reports `tokenizer.ggml.add_bos_token=false`. llama.cpp therefore does not insert BOS automatically.
- The MiniCPM5-1B no-thinking template uses the empty `<think>\\n\\n</think>\\n\\n` assistant suffix. Friday's previous prompt already included that portion, so it was not the blank-output cause. An independent technical reproduction of this GGUF reports an immediate `<|im_end|>` when the leading BOS is omitted, and coherent output when `<s>` and the empty no-think block are both present.
- OpenBMB's llama.cpp/Ollama deployment guide documents the ChatML message boundary `<|im_end|>` and configures `<|im_end|>` plus `</s>` as stop strings. Friday now supplies `<|im_end|>` explicitly and also retains llama.cpp's configured EOS/EOT check for `</s>`.

The corrected MiniCPM5 prompt prepends explicit `<s>` while retaining the empty no-thinking block. Sampled token IDs are returned to Kotlin; a blank decoded reply is marked FAILED and is never assigned a tokens/sec score.

The missing-BOS defect is confirmed by the published tokenizer configuration and Friday's previous prompt implementation. The new Redmi run is still required to verify that the fix restores nonblank MiniCPM5 output on the target handset.

### Qwen3.5

Qwen3.5-0.8B and Qwen3.5-2B retain the non-thinking Qwen prompt branch with its explicit empty think block. Friday passes `<|im_end|>` as an explicit stop marker and also honors llama.cpp's configured EOG tokens.

## Native build

- llama.cpp commit: `9965d267ddb48a24f3031691528c0a02b622bd99`
- llama.cpp / bundled ggml license: MIT
- Android NDK: `27.2.12479018`
- CMake: `3.22.1`
- ABI: `arm64-v8a`
- CPU backend only; no GPU acceleration is assumed.
- Native code is compiled with `-O3 -DNDEBUG` even for the Android debug APK. Kotlin/UI remain a normal debuggable Android build.
- ARM CPU target: `GGML_CPU_ARM_ARCH=armv8.2-a+dotprod+fp16`, emitted as `-march=armv8.2-a+dotprod+fp16`. CI fails if this exact option is missing from native compile commands.
- CMake fetches the pinned source on the development PC/CI build. This does not add INTERNET permission to Friday and is not an app runtime download.

## Import and privacy

1. Download the selected exact GGUF file to the phone or transfer it to the phone.
2. Open Friday and tap the matching Import button.
3. Select the GGUF file using Android's system file picker.
4. Friday copies it into private app storage and verifies the exact SHA-256 before accepting it.
5. The model is not bundled in the APK, committed to Git, or downloaded by Friday. No shared-storage permission or Android INTERNET permission is requested.

The three candidate files total about 2.5 GB if all are imported. Importing creates a private copy, so keep additional free space for the selected file while the original Downloads copy still exists. You may delete an original Downloads copy after Friday confirms its import.

## Fixed benchmark settings

- Select exactly one imported candidate in the app.
- CPU only; exactly 2 inference threads.
- Context size: 1,024 tokens.
- Greedy sampling.
- One warm-up prompt, excluded from the five measured runs.
- Five measured runs, rotating English/Hindi/Hinglish prompts.
- Maximum generated output: 64 tokens per measured run.
- Report median TTFT and median generation tokens/sec from successful measured runs, plus raw samples.
- Blank replies are FAILED, include sampled token IDs and are excluded from speed medians. If every measured reply is blank, the report shows FAILED and no 0.00 tokens/sec statistic.
- The selected model is loaded alone; other model files are not loaded into memory.
- The app displays progress, elapsed time and a Cancel button. Cancellation is checked during native token generation.
- The screen stays awake and orientation is locked during model import and benchmark. The app handles configuration changes without activity recreation.
- A Copy report button copies the complete report to the Android clipboard.

The report includes load/context setup time, TTFT, generation tokens/sec for successful replies, prompt/output token counts, sampled output token IDs, sampled process PSS, sampled Android thermal status and response snippets. A separate one-off typed prompt/reply control can test any imported candidate; it uses 2 threads and the same model-specific prompt and stop-token settings.

TTFT includes prompt tokenization and prompt evaluation. Generation tokens/sec excludes the first-token TTFT interval. PSS is sampled after model load and after prompts; it is not a continuous peak-memory measurement. Android thermal status is sampled as a severity category, not a temperature reading.

## Redmi Note 14 5G test procedure

1. Open PR #6 on GitHub, select **Checks**, open the latest green Android CI run, and download the **Friday-debug-apk** artifact.
2. Extract the ZIP on your PC, transfer `app-debug.apk` to the Redmi using normal USB File Transfer, and install it from the phone's Files app. No USB debugging or ADB is needed.
3. Download only the candidate you want to test from its direct link above. Keep the original file in Downloads until Friday confirms the import.
4. Open Friday, tap the matching Import button, choose the exact GGUF filename in Android's file picker, and wait for the SHA-256 verification message.
5. Select that same model in the single-model benchmark selector and tap **Run selected model benchmark (2 threads)**.
6. Keep the phone unplugged, close heavy apps and let the phone cool before testing. Friday keeps the screen awake and locks orientation while it runs.
7. Watch progress and elapsed time. **Cancel benchmark** requests cancellation at the next native token boundary.
8. When the run finishes, tap **Copy report** and paste the report into the project chat.
9. Review response quality as well as TTFT, generation speed, PSS and thermal status. Repeat only after allowing the phone to cool.
10. The separate **Try a text prompt** controls can test one imported model without running the five-prompt benchmark.

CI verifies compilation, unit tests and emitted ARM compiler flags. It cannot prove handset runtime feature availability, real-device speed, thermal stability, memory headroom or language quality. Do not select a model until the owner reviews the Redmi results.
