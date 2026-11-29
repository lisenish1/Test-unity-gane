# Unity Port Kit for Android

**Current version: 0.6.0**

Unity Port Kit combines a read-only Windows Unity Player analyzer, a configurable Android touch-control studio, and an offline statistics tool for the VK mini-game "Любовь".

## Main features

### Windows Unity Player analyzer
- Unity Editor version matching for Unity 6 (6000.x.x), Unity 2020+ (20xx.x.x) and Unity 5.
- Heuristic Mono / IL2CPP identification and IL2CPP metadata marker checks.
- PE architecture detection for Windows EXE/DLL files (x86, x86-64, ARM32, ARM64, ARM64EC).
- ELF architecture detection for .so files and Mach-O architecture detection for .dylib.
- Reports architecture of the main EXE, UnityPlayer.dll and GameAssembly.dll separately.
- Scans relative paths for *_Data, il2cpp_data, plugin directories and data containers.
- Reports file and directory counts, known file sizes, scan duration, unreadable files, and traversal limits.
- Exports a detailed JSON report. The scanner does not modify, unpack, or execute selected game files.

### Control Studio
- Visual 16:9 layout editor with movable on-screen controls.
- Add buttons, swipe pads and joystick-style drag pads.
- Edit labels and sizes; position and size values are stored relative to the screen.
- Save a local profile, export it to JSON, and import it later.
- Start a floating control panel over another Android app.
- Button controls dispatch a tap; swipe / joystick-style controls dispatch a short touch-drag gesture.
- Android Accessibility is used only for gesture dispatch. The configured service does not retrieve window content and does not inspect text or screenshots.

### VK mini-game "Любовь" analyzer
- Adds a separate native Android tab without changing the Unity analyzer or Control Studio.
- Imports a full-screen portrait screenshot and reads the 9 x 4 grid of numbers 1–36.
- Classifies blue cells, green-filled cells, green outlines, white cells, and cells obscured by other graphics.
- Stores imported board snapshots locally and summarizes which numbers were most often marked with each color.
- Lets the user manually record the number that actually appeared in a completed round.
- Shows overall frequency plus frequency in the latest 10 and 50 recorded results.
- Supports undo, clearing the results history, and JSON export.
- Works offline. Imported images are processed on-device and are not uploaded.

The statistics describe recorded history, not guaranteed future outcomes. If one of 36 numbers is selected uniformly and independently, each number has a theoretical probability of 2.78% in any one round. Previous results do not change that probability.

## Android setup for floating controls

1. Open Control Studio and arrange the controls in the preview.
2. Save the layout.
3. Grant Display over other apps permission.
4. Open Android Accessibility settings and enable Unity Port Kit.
5. Return to the app and start the floating panel.
6. Switch to the Android game or app you want to control. Use Stop in Unity Port Kit to close the panel.

Android requires the overlay and accessibility permissions to be enabled explicitly by the user. The Accessibility service is declared with canRetrieveWindowContent=false; it sends gestures and does not read on-screen content.

The floating controls are touch-based: they send taps and short swipes. They are not hardware mouse or keyboard events, and a swipe pad does not guarantee continuous analog movement in every game. Some games may reject injected accessibility gestures or use custom input handling.

## Important compatibility limits

This project is not a universal Windows-to-Android converter. A Windows Unity Player contains platform-specific executables and libraries. A playable Android port generally requires an Android Unity Player, ARM64 versions of native plugins, graphics/API adaptation, replacement of Windows-specific APIs, and game-specific testing. IL2CPP Windows binaries cannot simply be copied into an Android APK.

The analyzer identifies evidence; it cannot guarantee that a game can be ported. The Control Studio adds touch gestures to an Android app that already runs on the device; it does not transform a Windows game into an Android build.

Unity Editor version detection is best-effort. IL2CPP metadata format version is a separate value and must not be interpreted as the Unity Editor version.

## Build

Requirements: JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Gradle 8.10.2.

Run: gradle --no-daemon testDebugUnitTest assembleDebug

APK: app/build/outputs/apk/debug/app-debug.apk.

GitHub Actions runs JVM unit tests, builds the debug APK and uploads it as an artifact on pushes to main.

## File handling

- Game folders are opened read-only through Android's Storage Access Framework.
- The scanner does not patch, unpack or execute game files.
- Control profiles and Love mini-game history are stored locally unless explicitly exported.
- Do not upload copyrighted game files or reports containing private local paths to a public repository.

## Download

Stable project release: https://github.com/lisenish1/Test-unity-gane/releases/tag/v0.6.0
