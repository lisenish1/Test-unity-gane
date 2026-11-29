# Unity Port Kit for Android

**Current version: 0.4.0** — improved Windows Unity Player analyzer.

The Android app reads a selected Windows Player folder through Android's Storage Access Framework. It does not modify or execute game files.

## Improvements in 0.4.0
- Unity version matching supports Unity 6 versions such as `6000.3.13f1`, older `20xx.x.x` releases and Unity 5 versions.
- Version candidates include the metadata source path; `globalgamemanagers` is preferred, with `UnityPlayer.dll`, `data.unity3d` and `boot.config` as additional sources.
- Detects PE architecture of Windows EXE/DLL files (x86, x86-64, ARM32, ARM64, ARM64EC).
- Detects ELF architecture for `.so` files and Mach-O architecture for `.dylib`.
- Reports architecture of the main EXE, `UnityPlayer.dll` and `GameAssembly.dll` separately.
- Validates IL2CPP metadata magic and reports its metadata format version separately from Unity Editor version.
- Records relative paths for key files, `*_Data`, `il2cpp_data`, plugin directories and data containers.
- Detects UnityFS-style containers and reports `data.unity3d` separately from standalone AssetBundles.
- Reports file/directory/entry counts, known bytes, scan duration, read errors and traversal limits.
- Exports richer JSON with a capped native-binary inventory and file-extension summary.
- Adds JVM unit tests for version parsing, PE/ELF/Mach-O architecture, IL2CPP metadata and UnityFS signature.

## How to test
1. Select the root folder of a Windows Unity Player, not only its `*_Data` folder.
2. A typical Windows Player contains the game's `.exe`, `UnityPlayer.dll` and `<Game>_Data`. An IL2CPP build commonly also contains `GameAssembly.dll` and `il2cpp_data/Metadata/global-metadata.dat`; exact output varies by Unity version and build settings.
3. Run Analyze and export JSON.
4. Check `scanStatus`, file/directory counts, root entries, detected paths and warnings before interpreting negative detections.

A low file count is only a prompt to verify the selected folder; it is not proof that scanning failed. Some builds put much of their content in a small number of large data containers.

## Current limits
This is still an **analyzer, not a Windows-to-Android converter**. It does not rebuild a Unity Player, recompile Windows IL2CPP binaries for ARM64, translate Direct3D shaders to Vulkan SPIR-V, replace platform-specific plugins, package a playable Android game, or inject mouse events into other apps. Findings are heuristic evidence, not a compatibility guarantee.

The IL2CPP metadata format version is not the same as the Unity Editor version. Unity Editor version is only reported when a recognizable version string is found in one of the inspected files.

## Build
Requirements: JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Gradle 8.10.2.
```bash
gradle --no-daemon testDebugUnitTest assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions runs JVM tests, builds a debug APK and uploads it as an artifact on each push to `main`.

## File handling
- The scanner is read-only: no patching, unpacking or execution of selected game files.
- Do not upload copyrighted game files to a public repository. Share only generated reports after checking them for private local paths.
