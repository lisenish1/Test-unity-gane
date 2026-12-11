#!/usr/bin/env python3
from pathlib import Path
import shutil
import sys

root = Path(sys.argv[1]).resolve()
overlay = Path(__file__).resolve().parent


def read(rel):
    p = root / rel
    if not p.is_file():
        raise SystemExit(f"overlay: required source file is missing: {p}")
    return p, p.read_text(encoding="utf-8")


def replace_once(rel, old, new):
    p, text = read(rel)
    count = text.count(old)
    if count != 1:
        raise SystemExit(f"overlay: expected one match in {rel}, found {count}: {old[:100]!r}")
    p.write_text(text.replace(old, new, 1), encoding="utf-8")


def copy(src, dst):
    target = root / dst
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(overlay / src, target)


# 0. Include the on-device entry point in the APK's tools.zip (the upstream archive only includes scripts/*.py and dm tools).
replace_once(
    "android/app/build.gradle",
    "            include 'scripts/*.py', 'dm/tools/*.py', 'dm/games/*.py', 'dm/gfx/nvn/*.h'\n",
    "            include 'scripts/*.py', 'dm/tools/*.py', 'dm/games/*.py', 'dm/gfx/nvn/*.h'\n"
    "            include 'peanuts/scripts/experimental_profile.py'\n"
"            include 'dm/host/*.c', 'dm/gfx/*.c', 'dm/gfx/nvn/*.c'\n"
)

# 1. Install the generator and its :pack-process service into the checked-out tree.
copy("experimental_profile.py", "peanuts/scripts/experimental_profile.py")
copy("ExperimentalProfileService.java", "android/app/src/ondevice/java/dev/nxnative/android/ExperimentalProfileService.java")

# 2. Make provisional profiles visible to every app process.
replace_once(
    "android/app/src/main/java/dev/nxnative/android/NxApp.java",
    "        super.onCreate();\n",
    "        super.onCreate();\n"
    "        Profile.setDynamicRoot(new java.io.File(getFilesDir(), \"experimental-profiles\"));\n"
)

# 3. Merge device-local profile index rows with the APK's and build-kit profiles.
replace_once(
    "android/app/src/main/java/dev/nxnative/android/Profile.java",
    "    private static List<Profile> all;\n\n"
    "    /** The games this APK runs, in build.gradle's order (the first is the default) */\n"
    "    static synchronized List<Profile> all() {\n"
    "        if (all == null) all = kitAdded(parse(kitIndex(BuildConfig.NX_PROFILES)), BuildConfig.NX_PROFILES);   // PEANUTS: a remote APK's build kit index: a fix release's rows of this APK's games, and data-only games it adds\n"
    "        return all;\n"
    "    }\n",
    "    private static List<Profile> all;\n"
    "    private static File dynamicRoot;   // test builds only: provisional profiles created on the device\n\n"
    "    static synchronized void setDynamicRoot(File root) {\n"
    "        dynamicRoot = root;\n"
    "        all = null;\n"
    "    }\n\n"
    "    /** The APK's profiles, build-kit additions and device-local experimental profiles. */\n"
    "    static synchronized List<Profile> all() {\n"
    "        if (all == null) {\n"
    "            List<Profile> merged = new ArrayList<>(kitAdded(parse(kitIndex(BuildConfig.NX_PROFILES)), BuildConfig.NX_PROFILES));\n"
    "            File root = dynamicRoot;\n"
    "            File[] dirs = root == null ? null : root.listFiles(File::isDirectory);\n"
    "            if (dirs != null) for (File dir : dirs) {\n"
    "                File index = new File(dir, \"profile.index.tsv\");\n"
    "                if (!index.isFile()) continue;\n"
    "                try {\n"
    "                    String table = new String(Files.readAllBytes(index.toPath()), StandardCharsets.UTF_8);\n"
    "                    for (Profile p : parse(table)) {\n"
    "                        boolean exists = false;\n"
    "                        for (Profile have : merged) if (have.titleId.equals(p.titleId)) { exists = true; break; }\n"
    "                        if (!exists) merged.add(p);\n"
    "                    }\n"
    "                } catch (IOException | RuntimeException e) {\n"
    "                    android.util.Log.w(\"nxnative\", \"experimental profile index \" + index + \": \" + e);\n"
    "                }\n"
    "            }\n"
    "            all = Collections.unmodifiableList(merged);\n"
    "        }\n"
    "        return all;\n"
    "    }\n"
)

# 4. Let the generic host use the runtime profile generated beside the provisional game.tsv.
replace_once(
    "android/app/src/main/java/dev/peanuts/build/GenericProfile.java",
    "        File override = packDir == null ? null : new File(packDir, \"profile.bin\");\n"
    "        boolean kept = plays(c, titleId, packDir);\n"
    "        File[] kit = kept ? null : kitPlay(c, titleId, dir);   // PEANUTS: a game a build kit added (Kits.overlay), before its pack keeps the kit's: the APK has no play files of it\n"
    "        File profile;\n",
    "        File override = packDir == null ? null : new File(packDir, \"profile.bin\");\n"
    "        boolean kept = plays(c, titleId, packDir);\n"
    "        File[] kit = kept ? null : kitPlay(c, titleId, dir);   // PEANUTS: a game a build kit added (Kits.overlay), before its pack keeps the kit's: the APK has no play files of it\n"
    "        File experimentalDir = new File(new File(c.getFilesDir(), \"experimental-profiles\"), titleId);\n"
    "        File experimentalProfile = new File(experimentalDir, \"profile.bin\");\n"
    "        File profile;\n"
)
replace_once(
    "android/app/src/main/java/dev/peanuts/build/GenericProfile.java",
    "        } else if (kit != null) {\n"
    "            profile = kit[0];\n"
    "        } else {\n"
    "            profile = asset(c, new File(dir, titleId + \".profile.bin\"), installed, true);\n"
    "        }\n"
    "        File seed = kept ? Kits.kept(packDir, Kits.SEED) : kit != null ? kit[1] : asset(c, new File(dir, titleId + \".seed\"), installed, false);\n"
    "        // The game's programs (vertex and pixel shader pairs): their shader parts are compiled before the game starts (vka_pso.c pp_prepare).\n"
    "        File pairs = pairs(c, new File(dir, titleId + \".pairs\"), installed, titleId, packDir);\n"
    "        File programs = kept ? Kits.kept(packDir, Kits.PROGRAMS) : kit != null ? kit[2] : asset(c, new File(dir, titleId + \".programs\"), installed, false);\n"
    "        // and the programs recorded in real play (pso_manifest.tsv's R rows), 64-byte records of the host's program list\n"
    "        File manifest = manifest(c, new File(dir, titleId + \".manifest\"), installed, titleId);\n",
    "        } else if (kit != null) {\n"
    "            profile = kit[0];\n"
    "        } else if (experimentalProfile.isFile()) {\n"
    "            profile = experimentalProfile;\n"
    "        } else {\n"
    "            profile = asset(c, new File(dir, titleId + \".profile.bin\"), installed, true);\n"
    "        }\n"
    "        File seed = kept ? Kits.kept(packDir, Kits.SEED) : kit != null ? kit[1] : experimentalProfile.isFile() ? new File(experimentalDir, \"seed.bin\") : asset(c, new File(dir, titleId + \".seed\"), installed, false);\n"
    "        // The game's programs (vertex and pixel shader pairs): their shader parts are compiled before the game starts (vka_pso.c pp_prepare).\n"
    "        File pairs = experimentalProfile.isFile() ? new File(experimentalDir, \"pairs.bin\") : pairs(c, new File(dir, titleId + \".pairs\"), installed, titleId, packDir);\n"
    "        File programs = kept ? Kits.kept(packDir, Kits.PROGRAMS) : kit != null ? kit[2] : experimentalProfile.isFile() ? new File(experimentalDir, \"programs.bin\") : asset(c, new File(dir, titleId + \".programs\"), installed, false);\n"
    "        // and the programs recorded in real play (pso_manifest.tsv's R rows), 64-byte records of the host's program list\n"
    "        File manifest = experimentalProfile.isFile() ? new File(experimentalDir, \"manifest.bin\") : manifest(c, new File(dir, titleId + \".manifest\"), installed, titleId);\n"
)

# 5. Expose the new tool from Home and receive its completion.
replace_once(
    "android/app/src/main/java/dev/nxnative/android/MainActivity.java",
    "import android.content.Intent;\n",
    "import android.content.Intent;\n"
    "import android.content.BroadcastReceiver;\n"
    "import android.content.Context;\n"
    "import android.content.IntentFilter;\n"
)
replace_once(
    "android/app/src/main/java/dev/nxnative/android/MainActivity.java",
    "    private static final int PICK_GAME = 1, PICK_PACK = 2, PICK_DLL = 3, PICK_DRIVER = 4, PICK_NUP = 5, PICK_NUP_HERE = 6;\n",
    "    private static final int PICK_GAME = 1, PICK_PACK = 2, PICK_DLL = 3, PICK_DRIVER = 4, PICK_NUP = 5, PICK_NUP_HERE = 6, PICK_EXPERIMENTAL = 7;\n"
)
replace_once(
    "android/app/src/main/java/dev/nxnative/android/MainActivity.java",
    "    private File pendingPackPick;   // the pack folder the user just picked (remembered in Prefs once it is accepted)\n",
    "    private File pendingPackPick;   // the pack folder the user just picked (remembered in Prefs once it is accepted)\n"
    "    private boolean experimentalReceiverRegistered;\n"
    "    private final BroadcastReceiver experimentalReceiver = new BroadcastReceiver() {\n"
    "        @Override public void onReceive(Context context, Intent intent) {\n"
    "            if (!ExperimentalProfileService.ACTION_DONE.equals(intent.getAction()) || isFinishing()) return;\n"
    "            Profile.setDynamicRoot(new File(getFilesDir(), \"experimental-profiles\"));\n"
    "            if (intent.getBooleanExtra(\"ok\", false)) {\n"
    "                String path = intent.getStringExtra(ExperimentalProfileService.EXTRA_DUMP);\n"
    "                if (path != null && !path.isEmpty()) {\n"
    "                    dev.peanuts.ui.Toasts.makeText(MainActivity.this, \"Experimental profile created. Adding the game…\", Toast.LENGTH_LONG).show();\n"
    "                    addAll(List.of(new File(path)), true);\n"
    "                } else error(\"The experimental profile was created, but the selected dump path was lost. Add the dump again.\");\n"
    "            } else {\n"
    "                String message = intent.getStringExtra(\"message\");\n"
    "                error(message == null || message.isEmpty() ? \"The experimental profile could not be created.\" : message);\n"
    "            }\n"
    "        }\n"
    "    };\n"
)
replace_once(
    "android/app/src/main/java/dev/nxnative/android/MainActivity.java",
    "        super.onCreate(saved);\n",
    "        super.onCreate(saved);\n"
    "        IntentFilter experimentalFilter = new IntentFilter(ExperimentalProfileService.ACTION_DONE);\n"
    "        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(experimentalReceiver, experimentalFilter, Context.RECEIVER_NOT_EXPORTED);\n"
    "        else registerReceiver(experimentalReceiver, experimentalFilter);\n"
    "        experimentalReceiverRegistered = true;\n"
)
replace_once(
    "android/app/src/main/java/dev/nxnative/android/MainActivity.java",
    "    @Override protected void onPause() {\n",
    "    @Override protected void onDestroy() {\n"
    "        if (experimentalReceiverRegistered) {\n"
    "            try { unregisterReceiver(experimentalReceiver); } catch (IllegalArgumentException ignored) { }\n"
    "            experimentalReceiverRegistered = false;\n"
    "        }\n"
    "        super.onDestroy();\n"
    "    }\n\n"
    "    @Override protected void onPause() {\n"
)
replace_once(
    "android/app/src/main/java/dev/nxnative/android/MainActivity.java",
    "        if (request == PICK_GAME) gamePicked(dir);\n"
    "        else if (request == PICK_PACK && pendingGame != null) { pendingPackPick = dir; addWithPack(pendingGame, pendingId, dir); }\n",
    "        if (request == PICK_GAME) gamePicked(dir);\n"
    "        else if (request == PICK_EXPERIMENTAL) experimentalPicked(dir);\n"
    "        else if (request == PICK_PACK && pendingGame != null) { pendingPackPick = dir; addWithPack(pendingGame, pendingId, dir); }\n"
)
# Insert the two UI handlers immediately before ordinary Add game handling.
replace_once(
    "android/app/src/main/java/dev/nxnative/android/MainActivity.java",
    "    /**\n"
    "     * A picked game: one .nup, one dump folder (base/exefs/main.npdm or exefs/main.npdm), or a folder that holds games",
    "    public void pickExperimentalProfile() {\n"
    "        if (!BuildConfig.NX_GENERIC_HOST) { error(\"This experimental feature requires the generic-host test APK.\"); return; }\n"
    "        if (Ondevice.busy(this)) { error(\"Finish the current Prepare job before creating an experimental profile.\"); return; }\n"
    "        new dev.peanuts.ui.Sheet(this).setTitle(\"Try an unsupported game\")\n"
    "                .setMessage(\"Choose an extracted Switch game folder containing base/exefs/main.npdm and base/romfs. The test app will inspect its code modules and create a provisional profile. This first version accepts NVN games only; a successful scan does not guarantee that the game will build or run.\")\n"
    "                .setPositiveButton(\"Choose game folder\", (d, w) -> pickFolder(PICK_EXPERIMENTAL, \"Pick the extracted game folder\"))\n"
    "                .setNegativeButton(\"Cancel\", null).show();\n"
    "    }\n\n"
    "    private void experimentalPicked(File game) {\n"
    "        if (Nup.isNup(game) || !game.isDirectory() || Pack.npdmOf(game) == null || !Pack.isDump(game)) {\n"
    "            error(\"Choose a complete extracted game folder, not an NSP, XCI or .nup file. It must contain main.npdm and RomFS files.\");\n"
    "            return;\n"
    "        }\n"
    "        if (Ondevice.busy(this)) { error(\"Finish the current Prepare job first.\"); return; }\n"
    "        final String titleId;\n"
    "        try { titleId = Pack.titleIdOf(game); } catch (IOException e) { error(e.getMessage()); return; }\n"
    "        Profile.setDynamicRoot(new File(getFilesDir(), \"experimental-profiles\"));\n"
    "        if (Profile.of(titleId) != null) { addAll(List.of(game), true); return; }\n"
    "        Intent start = new Intent(this, ExperimentalProfileService.class)\n"
    "                .setAction(ExperimentalProfileService.ACTION_CREATE)\n"
    "                .putExtra(ExperimentalProfileService.EXTRA_DUMP, game.getPath())\n"
    "                .putExtra(ExperimentalProfileService.EXTRA_TITLE_ID, titleId)\n"
    "                .putExtra(ExperimentalProfileService.EXTRA_NAME, game.getName());\n"
    "        try {\n"
    "            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(start); else startService(start);\n"
    "            dev.peanuts.ui.Toasts.makeText(this, \"Creating experimental profile for \" + game.getName() + \"…\", Toast.LENGTH_LONG).show();\n"
    "        } catch (RuntimeException e) { error(\"Could not start the experimental profile service: \" + e.getMessage()); }\n"
    "    }\n\n"
    "    /**\n"
    "     * A picked game: one .nup, one dump folder (base/exefs/main.npdm or exefs/main.npdm), or a folder that holds games"
)

# 6. Make the :pack preparation worker search device-local provisional profile tables.
replace_once(
    "android/app/src/ondevice/java/dev/nxnative/android/PackService.java",
    "        try {\n"
    "            // A job of a game this app version does not include",
    "        try {\n"
    "            Profile.setDynamicRoot(new File(getFilesDir(), \"experimental-profiles\"));\n"
    "            // A job of a game this app version does not include"
)
replace_once(
    "android/app/src/ondevice/java/dev/nxnative/android/PackService.java",
    "        PackEngine.setenv(\"DM_GAME\", j.titleId());\n",
    "        PackEngine.setenv(\"DM_GAME\", j.titleId());\n"
    "        PackEngine.setenv(\"DM_GAMES_DIR\", new File(getFilesDir(), \"experimental-profiles\").getPath());\n"
    "        PackEngine.setenv(\"DM_GAMES_FIRST\", \"1\");\n"
)

# 7. Register the profile-generation service in the same isolated :pack process.
replace_once(
    "android/app/src/ondevice/AndroidManifest.xml",
    "        <service\n"
    "            android:name=\".PackService\"\n"
    "            android:exported=\"false\"\n"
    "            android:process=\":pack\"\n"
    "            android:foregroundServiceType=\"dataSync\" />\n",
    "        <service\n"
    "            android:name=\".PackService\"\n"
    "            android:exported=\"false\"\n"
    "            android:process=\":pack\"\n"
    "            android:foregroundServiceType=\"dataSync\" />\n"
    "        <service\n"
    "            android:name=\".ExperimentalProfileService\"\n"
    "            android:exported=\"false\"\n"
    "            android:process=\":pack\"\n"
    "            android:foregroundServiceType=\"dataSync\" />\n"
)


# 8. Put the experimental entry point into the same bottom dock as Find/Sort/View/Build all.
# The button is shown only in a non-release generic-host test APK.
replace_once(
    "android/app/src/main/java/dev/peanuts/ui/Library.java",
    "        final View find, sort, view, buildAll;\n",
    "        final View find, sort, view, experimental, buildAll;\n"
)
replace_once(
    "android/app/src/main/java/dev/peanuts/ui/Library.java",
    "            buildAll = headerAction(a, R.drawable.ic_build, \"Build all\", \"Build all that need it\", null, v -> act(a, Library::buildAllAsk));\n",
    "            experimental = headerAction(a, R.drawable.ic_build, \"Any game\", \"Create an experimental profile from an extracted NVN dump\", null, v -> {\n"
    "                if (a instanceof dev.nxnative.android.MainActivity) ((dev.nxnative.android.MainActivity) a).pickExperimentalProfile();\n"
    "            });\n"
    "            buildAll = headerAction(a, R.drawable.ic_build, \"Build all\", \"Build all that need it\", null, v -> act(a, Library::buildAllAsk));\n"
)
replace_once(
    "android/app/src/main/java/dev/peanuts/ui/Library.java",
    "            for (View t : new View[] {find, sort, view, buildAll}) {\n",
    "            for (View t : new View[] {find, sort, view, experimental, buildAll}) {\n"
)
replace_once(
    "android/app/src/main/java/dev/peanuts/ui/Library.java",
    "            buildAll.setVisibility(canBuildAll ? View.VISIBLE : View.GONE);\n",
    "            experimental.setVisibility(dev.nxnative.android.BuildConfig.NX_GENERIC_HOST && !dev.nxnative.android.BuildConfig.NX_RELEASE ? View.VISIBLE : View.GONE);\n"
    "            buildAll.setVisibility(canBuildAll ? View.VISIBLE : View.GONE);\n"
)
replace_once(
    "android/app/src/main/java/dev/peanuts/ui/Library.java",
    "        headerTools.buildAll.setVisibility(View.GONE);\n",
    "        headerTools.experimental.setVisibility(View.GONE);\n"
    "        headerTools.buildAll.setVisibility(View.GONE);\n"
)
replace_once(
    "android/app/src/main/java/dev/peanuts/ui/Library.java",
    "            d.buttons(dockTools.find, dockTools.sort, dockTools.view, dockTools.buildAll);\n",
    "            d.buttons(dockTools.find, dockTools.sort, dockTools.view, dockTools.experimental, dockTools.buildAll);\n"
)

print("Experimental profile overlay applied.")
