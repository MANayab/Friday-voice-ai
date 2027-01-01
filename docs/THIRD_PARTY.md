# Third-Party Components and Licenses

This file records third-party components currently declared by the repository. It is not a statement that planned voice or model components have already been integrated.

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

## Not yet included

The following are planned or under consideration, but are not currently declared as project dependencies or bundled assets:
- llama.cpp and any downloadable language model.
- sherpa-onnx and any wake-word, VAD, speaker-verification or STT model.
- Room persistence.
- Any external speech, voice or model asset.

Before adding any of these, record the exact upstream project, artifact/model version, license identifier, license URL, attribution or notice requirements, and whether the license permits the intended distribution and use. Review model weights and training-data terms separately from source-code licenses.

## License policy

- Prefer Apache-2.0-compatible components for application/runtime integrations.
- JUnit 4.13.2 (EPL-1.0) is approved for tests only.
- Do not add a dependency, model, dataset or bundled asset without an explicit license review and owner approval.
- Keep required license and attribution notices with the distributed application when applicable.
- Recheck this inventory whenever dependency versions or bundled assets change.
