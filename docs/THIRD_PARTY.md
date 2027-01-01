# Third-Party Components and Licenses

This file records the third-party components, build tools and optional user-imported model assets used by the current implementation. Speech output uses Android's platform TextToSpeech API and device-provided voice data. M3 Round 1 adds sherpa-onnx for manual offline speech recognition.

## Application and test dependencies

| Component | Version / declaration | License | Current use |
| --- | --- | --- | --- |
| AndroidX Activity Compose | 1.13.1 | Apache-2.0 | Compose activity integration |
| AndroidX Compose BOM | 2026.04.01 | Apache-2.0 | Aligns Compose library versions |
| AndroidX Compose UI | Version supplied by Compose BOM | Apache-2.0 | UI toolkit |
| AndroidX Compose UI Graphics | Version supplied by Compose BOM | Apache-2.0 | UI graphics |
| AndroidX Compose UI Tooling | Version supplied by Compose BOM | Apache-2.0 | Debug-only UI tooling |
| AndroidX Compose UI Tooling Preview | Version supplied by Compose BOM | Apache-2.0 | Compose preview support |
| AndroidX Compose Material 3 | Version supplied by Compose BOM | Apache-2.0 | UI components |
| Kotlin | 2.5.0 | Apache-2.0 | Application and core language/toolchain |
| JUnit 4 | 4.13.2 | EPL-1.0 | Core unit tests only |
| Android platform TextToSpeech API | Android SDK platform API; device TTS engine and voice assets supplied by Android/device provider | Platform/provider terms | Initial speech output through installed offline voices; no TTS library or voice asset is bundled by Friday |
| sherpa-onnx Android runtime | `com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.4` (JitPack; [upstream Android AAR](https://github.com/k2-fsa/sherpa-onnx)) | Apache-2.0 | Offline CPU speech recognition; Android ARM64 native runtime is packaged through the AAR |\n| ONNX Runtime (bundled by sherpa-onnx AAR) | Native runtime shipped inside the sherpa-onnx v2.0.4 Android AAR | MIT | ONNX model execution backend; not declared as a separate Gradle dependency |

AndroidX and Kotlin license texts and notices are distributed by their respective upstream projects. JUnit 4.13.2 is used only as a test dependency and is licensed under EPL-1.0.

## Build tools

| Component | Version | License / source |
| --- | --- | --- |
| Gradle | 9.8.1 wrapper distribution | Apache-2.0; https://gradle.org |
| Android Gradle Plugin | 9.4.1 | Apache-2.0; https://developer.android.com/build |
| GitHub Actions checkout | v7 | MIT; https://github.com/actions/checkout |
| GitHub Actions setup-java | v6 | MIT; https://github.com/actions/setup-java |
| Gradle Actions setup-gradle | v6 | Apache-2.0; https://github.com/gradle/actions |
| GitHub Actions upload-artifact | v7 | MIT; https://github.com/actions/upload-artifact |

GitHub Actions are used by the repository's CI workflow. They are build infrastructure, not code bundled into the Android application.

## Native inference and model assets

| Component | Exact version / source | License | Use / distribution |
| --- | --- | --- | --- |
| llama.cpp | Commit `9965d267ddb48a24f3031691528c0a02b622bd99` (reported upstream version 1.3.0-dev) | MIT | Fetched by CMake at PC build/configuration time; native CPU inference library |
| ggml | Bundled at the same llama.cpp commit | MIT | Tensor and CPU backend; no separately versioned dependency |
| Android NDK | `27.2.12479018` | Android SDK/NDK license terms | PC build toolchain; not bundled as app code |
| CMake | `3.22.1` | BSD-3-Clause | PC build tool; not bundled as app code |
| Qwen3.5-0.8B Q4_K_M GGUF | LM Studio Community conversion of post-trained `Qwen/Qwen3.5-0.8B`; 528 MB; SHA-256 `f5b14da98939b60bbe1019a964eba656407e1e0b64f1fe3003ff6d650e93bfec` | Apache-2.0 | User imports the file; not bundled or downloaded by Friday |
| MiniCPM5-1B Q4_K_M GGUF (retired test candidate; legacy code path retained) | Official OpenBMB `openbmb/MiniCPM5-1B-GGUF`; 688 MB; SHA-256 `81b64d05a23b17b34c475f42b3e72fbde62d4b92cc34541f7a8031d0752deafa` | Apache-2.0 | Historical/legacy user-import option; not Friday's selected default or recommended candidate |
| Qwen3.5-2B Q4_K_M GGUF | Unsloth conversion of `Qwen/Qwen3.5-2B`; 1.28 GB; SHA-256 `aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223` | Apache-2.0 | User imports the file; not bundled or downloaded by Friday |

Model files are not stored in Git or included in the APK. The app verifies the exact SHA-256 before accepting an imported file and stores it in app-private storage. The owner selected Qwen3.5-2B as the default and Qwen3.5-0.8B as the fast alternative after Redmi testing; MiniCPM5-1B is retired from the recommended shortlist after 15/15 blank measured replies in the earlier device test. Its existing importer/selector remains in the current PR implementation and is retained here for accurate license/source inventory. The Qwen GGUF is a community conversion; its source model is the post-trained Qwen3.5-0.8B checkpoint, not Qwen3.5-0.8B-Base. The official ggml-org GGUF repository currently lists Q4_0 rather than the required Q4_K_M, so the app's Q4_K_M benchmark uses the LM Studio Community conversion. MiniCPM5 is the final post-trained checkpoint, not the Base or SFT-only checkpoint.

Prompt framing is model-specific. Qwen3.5 uses its non-thinking empty-think assistant prefix. MiniCPM5's OpenBMB tokenizer configuration sets `add_bos_token=false`, so Friday explicitly prepends `<s>`; it retains the MiniCPM5-1B no-thinking empty `<think>\\n\\n</think>\\n\\n` suffix. Friday explicitly stops on `<|im_end|>` and also honors llama.cpp's configured EOS/EOT tokens such as `</s>`. Blank decoded replies are reported as FAILED with sampled token IDs, not as zero-speed results. The three candidates are selected and benchmarked one at a time at two CPU threads.

### ARM CPU target details

The pinned llama.cpp commit `9965d267ddb48a24f3031691528c0a02b622bd99` reads `GGML_CPU_ARM_ARCH` in `ggml/src/ggml-cpu/CMakeLists.txt` and appends `-march=${GGML_CPU_ARM_ARCH}` to ARM CPU backend compile flags. Friday sets it to `armv8.2-a+dotprod+fp16`. GitHub Actions checks the generated `compile_commands.json` and fails unless the exact `-march=armv8.2-a+dotprod+fp16` flag is present. The target CPU family includes Cortex-A78 and Cortex-A55 cores; Arm documents dot-product instruction support on those core designs. Real-device runtime stability still needs confirmation on the Redmi handset.

## Offline speech-recognition model assets (M3 Round 1)

| Model | Exact user-imported files | Approximate total size | Source-model license | Use |
| --- | --- | ---: | --- | --- |
| Multilingual Whisper small (English + Hindi) | `whisper-multilingual-swift/encoder.int8.onnx`, `decoder.int8.onnx`, `tokens.txt` | ~360 MB | Apache-2.0 (OpenAI Whisper small) | User selects English (`en`) or Hindi (`hi`) at recognition time |
| Oriserve Whisper-Hindi2Hinglish-Swift | `hi-hinglish-swift/encoder.int8.onnx`, `decoder.int8.onnx`, `tokens.txt` | ~150 MB | Apache-2.0 | Explicit Hinglish recognition; language hint `hi` |

The model files are exported and quantized ONNX assets documented by [parismitaglobalsolutions/indicconformer-sherpa-onnx](https://huggingface.co/parismitaglobalsolutions/indicconformer-sherpa-onnx). The repository's own Apache-2.0 license does not replace the source-model license: each export retains its upstream model license. Model files are selected by the owner and copied to app-private storage; they are not bundled in the APK or fetched by Friday. The current importer validates the exact three filenames and non-empty file contents, but no publisher SHA-256 values have been independently pinned yet.

## Planned but not included in this module

- Wake-word, VAD, speaker-verification or STT models beyond the two manually imported Whisper candidates.
- Automatic LLM-to-TTS integration, streaming speech and barge-in.
- Room persistence.
- Any external speech or voice model asset beyond the two approved M3 Round 1 candidates.
- GPU inference backends (Vulkan/OpenCL); the first target is CPU-only.

Model weights and training-data terms are reviewed separately from source-code licenses. Model artifacts remain optional user-provided files, not redistributed application assets.
## License policy

- Prefer Apache-2.0-compatible components for application/runtime integrations. sherpa-onnx v2.0.4 and the two M3 Round 1 source-model candidates are explicitly approved.
- JUnit 4.13.2 (EPL-1.0) is approved for tests only.
- Do not add a dependency, model, dataset or bundled asset without an explicit license review and owner approval. The owner has approved the exact native toolchain and the optional user-imported model files recorded above. Qwen3.5-2B is the selected default; Qwen3.5-0.8B is the fast alternative; MiniCPM5-1B is retained only as a legacy test/import path and is not recommended.
- Keep required license and attribution notices with the distributed application when applicable.
- Recheck this inventory whenever dependency versions or bundled assets change.
