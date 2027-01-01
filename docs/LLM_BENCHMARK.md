# M1 Module 3 — On-device model benchmark

## Scope

This module provides CPU-only llama.cpp inference and an in-app benchmark for owner-imported Q4_K_M GGUF chat models. Following Redmi device evaluation, Qwen3.5-2B Q4_K_M is the default model; Qwen3.5-0.8B Q4_K_M remains the selectable fast alternative. MiniCPM5-1B is retired from the recommended candidate shortlist after its earlier blank-output test. Its existing importer/selector remains in this PR unchanged; removing that legacy UI path is outside this documentation-and-default-only update. Friday benchmarks one selected model with one warm-up and five measured prompts at exactly 2 CPU threads.

## Exact model files

| Candidate | Exact file | File-page size | License | SHA-256 |
| --- | --- | ---: | --- | --- |
| Qwen3.5-0.8B | `Qwen3.5-0.8B-Q4_K_M.gguf` from LM Studio Community's conversion of post-trained `Qwen/Qwen3.5-0.8B` | 528 MB | Apache-2.0 | `f5b14da98939b60bbe1019a964eba656407e1e0b64f1fe3003ff6d650e93bfec` |
| MiniCPM5-1B (retired test candidate; legacy importer remains) | `MiniCPM5-1B-Q4_K_M.gguf` from official OpenBMB GGUF files | 688 MB | Apache-2.0 | `81b64d05a23b17b34c475f42b3e72fbde62d4b92cc34541f7a8031d0752deafa` |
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

## Redmi Note 14 5G results and model decision

The owner supplied the following on-device results. These are measurements from the Redmi Note 14 5G, not GitHub Actions performance claims.

| Model | Threads | Successful measured runs | Median TTFT | Median generation speed | Memory / PSS | Owner quality notes |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| Qwen3.5-0.8B Q4_K_M | 2 | Earlier test report; exact run count not retained here | 488 ms | 15.2 tokens/sec | Not reported | Hindi quality poor; English/Hinglish quality was not recorded. Kept as the selectable fast alternative. |
| MiniCPM5-1B Q4_K_M | 2 | 0/15 nonblank replies in the earlier device test | Not meaningful | Not meaningful | Not reported | Blank output in all 15 measured runs before the explicit-BOS prompt correction. Retired from the recommended shortlist; no post-fix Redmi result is claimed. |
| Qwen3.5-2B Q4_K_M | 2 | 5/5; 0 failed | 1,187.70 ms | 6.69 tokens/sec | Baseline 94.12 MB; sampled peak 2,651.40 MB; sampled delta 2,557.28 MB | Supplied English, Hindi and Hinglish samples were coherent/readable. Displayed samples were truncated by the 64-token output cap, so this is a limited sample review, not a comprehensive language-quality evaluation. |

Qwen3.5-2B additional measurements: model load plus context setup 5,570.92 ms; prompt/output tokens 133/315; sampled peak Android thermal status NONE. Its TTFT samples were 880.98, 1,007.26, 1,201.98, 1,187.70 and 1,304.40 ms. Generation samples were 6.61, 6.74, 6.72, 6.57 and 6.69 tokens/sec.

### Owner decision

- **Default: Qwen3.5-2B Q4_K_M at 2 CPU threads.**
- **Fast alternative: Qwen3.5-0.8B Q4_K_M.** Its measured 15.2 tokens/sec and 488 ms TTFT are faster, but the owner reported poor Hindi quality.
- **Retired from the recommended shortlist: MiniCPM5-1B Q4_K_M.** Its earlier 15/15 blank measured replies made it unsuitable for selection. The missing-BOS defect was subsequently corrected in the prompt formatter, but no post-fix Redmi result was supplied; retirement does not assert that the fix failed.
- This is the owner's device-based product decision, not an automated benchmark winner calculation.

### Latency and memory risks

Qwen3.5-2B's 1,187.70 ms median TTFT is below the product's aspirational two-second first-spoken-word target only as a model benchmark measurement. It includes prompt tokenization and prompt evaluation, excludes future STT/TTS, wake-word, routing and audio-startup overhead, and therefore does not establish end-to-end spoken-response latency. Generation at 6.69 tokens/sec is materially slower than the 0.8B alternative; longer answers will take proportionally longer, and the 5.57-second load/context setup is a cold-load cost when a model must be loaded.

The sampled 2,651.40 MB process PSS (2,557.28 MB above the 94.12 MB baseline) is a substantial memory-pressure risk on an 8 GB handset. PSS is sampled rather than continuously monitored, so it may miss a higher transient peak. Other apps, Android/HyperOS services and model/context allocations also need memory headroom. Possible consequences include system memory pressure, background-app eviction or process termination; the supplied report does not prove that any of those occurred. Repeat testing under ordinary multitasking and after longer sessions is still needed. Thermal status NONE is only the reported sample, not proof of sustained thermal stability.

The Qwen3.5-2B default is an owner-selected quality/size trade-off, not a claim that it is the fastest or lowest-memory option. Keep the 0.8B fast alternative available and monitor memory/latency in real use.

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

CI verifies compilation, unit tests and emitted ARM compiler flags. It cannot prove handset runtime feature availability, real-device speed, thermal stability, memory headroom or language quality. The owner has reviewed the Redmi results and selected Qwen3.5-2B as the default, with Qwen3.5-0.8B retained as the fast alternative. The final PR CI run must still pass before PR #6 is marked ready for review.
