# Android Studio Setup

This guide describes the current Windows development setup for Friday.

## Verified project baseline

- Android Studio: 2026.2.3 Patch 1
- Operating system: Windows 11
- Project folder used on the owner's PC: C:\Users\MA NAYAB\AndroidStudioProjects\Friday-voice-ai
- Gradle JDK: Android Studio Embedded JDK
- Android SDK compile/target platform: API 36

The project was opened in Android Studio and a Gradle sync completed successfully during M1 Round 3. A later local sync also completed successfully after the documentation PR.

## Open the existing project

1. Start Android Studio.
2. From the Welcome screen, choose **Open**. If another project is already open, choose **File → Open**.
3. Browse to the existing Friday-voice-ai folder.
4. Select the folder and confirm **Open**.
5. Wait for Android Studio to finish loading the project.

Do not clone a second copy if the existing folder is already open and working.

## Set the Gradle JDK

1. Open **File → Settings**.
2. Go to **Build, Execution, Deployment → Build Tools → Gradle**.
3. Find **Gradle JDK**.
4. Select **Embedded JDK**.
5. Click **Apply**, then **OK**.

The project is configured for Java 17. Do not change the Gradle wrapper, Android Gradle Plugin, Kotlin version or JDK target just to clear a warning. Report the exact error first.

## Install the pinned NDK and CMake versions

The native inference module pins Android NDK `27.2.12479018` and CMake `3.22.1`.

1. With the project open, choose **Tools → SDK Manager**.
2. Open the **SDK Tools** tab.
3. Tick **NDK (Side by side)**. If the SDK Manager shows a version selector or **Show Package Details**, enable it and select **27.2.12479018**.
4. Tick **CMake** and select **3.22.1** in the version list.
5. Click **Apply** or **OK**.
6. Review the component list and click **OK** to install. Accept the Android SDK license prompts.
7. Wait for installation to finish, then close SDK Manager.

Do not install a newer NDK/CMake version instead of the pinned versions unless the owner approves a version change.

## Sync the project

1. Ensure the PC has an internet connection for the first CMake configuration. CMake fetches the pinned llama.cpp source from GitHub during PC build configuration.
2. Choose **File → Sync Project with Gradle Files**.
3. Wait for Gradle and CMake configuration to finish.
4. Confirm the Build output reports **BUILD SUCCESSFUL**. The first sync/configuration may take longer while the native source is fetched.

If sync fails, share the complete first error message and the relevant Build output. Do not change dependency or plugin versions as a guess.

## Run the debug app

1. Connect an Android phone with USB debugging enabled, or start an Android emulator with a compatible API level.
2. Allow the phone's USB debugging prompt if it appears.
3. In Android Studio, select the **app** run configuration.
4. Select the connected device.
5. Click **Run** (the green triangle).
6. Wait for installation and launch.

The current app includes typed command tests and an optional local model benchmark. It is not yet the finished voice assistant. Screen-off use is limited because many actions need the phone to be unlocked. Native inference is CPU-only in this module.

## Update the local project after a PR is merged

Only after the owner has merged the approved PR:

1. In Android Studio, open the **Git** menu or the branch widget.
2. Ensure the current branch is main.
3. Use **Git → Pull** (or **Update Project**, depending on the Android Studio UI).
4. Confirm the pull completes without conflicts.
5. Choose **File → Sync Project with Gradle Files**.
6. Wait for **BUILD SUCCESSFUL**.

Do not commit or push local changes unless the owner explicitly asks. Do not put API keys, signing keys, local.properties, or other machine-specific files in Git.

## Troubleshooting

- **Gradle sync fails:** copy the first meaningful error and the surrounding Build output. Avoid changing versions without review.
- **No device appears:** check the USB cable, enable Developer options and USB debugging, then accept the phone's authorization prompt.
- **App does not install:** share the exact Run output and device Android version.
- **HyperOS stops background work:** this is a later service milestone; do not treat the current skeleton as having background voice support.
