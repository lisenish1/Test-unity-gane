package com.unityportkit.analyzer;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import androidx.documentfile.provider.DocumentFile;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UnityGameAnalyzer {
    private static final int MAX_FILES = 12000;
    private static final int MAX_DEPTH = 18;
    private static final Pattern UNITY_VERSION =
        Pattern.compile("20[0-9]{2}\\.[0-9]+\\.[0-9]+[abfp][0-9]+");

    private static final class Node {
        final DocumentFile file;
        final int depth;
        Node(DocumentFile f, int d) { file = f; depth = d; }
    }

    private UnityGameAnalyzer() {}

    public static AnalysisReport analyze(Context context, Uri treeUri) throws Exception {
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null || !root.exists() || !root.isDirectory()) {
            throw new IllegalArgumentException("Select the root folder of a Windows Unity Player build.");
        }

        AnalysisReport r = new AnalysisReport();
        if (root.getName() != null) r.gameName = root.getName();
        ContentResolver resolver = context.getContentResolver();
        ArrayDeque<Node> todo = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        todo.add(new Node(root, 0));
        StringBuilder graphics = new StringBuilder();
        String version = null;

        while (!todo.isEmpty() && r.scannedFiles < MAX_FILES) {
            Node node = todo.removeFirst();
            DocumentFile f = node.file;
            Uri uri = f.getUri();
            if (uri != null && !visited.add(uri.toString())) continue;
            String name = f.getName() == null ? "" : f.getName();
            String n = name.toLowerCase(Locale.ROOT);

            if (f.isDirectory()) {
                if (n.endsWith("_data") || n.equals("data")) {
                    r.hasDataFolder = true;
                    add(r.evidence, "Data folder: " + name);
                }
                if (n.equals("plugins")) r.hasPlugins = true;
                if (n.equals("aa") || n.contains("addressables")) r.hasAddressables = true;
                if (n.contains("wwise")) r.hasWwise = true;
                if (n.contains("fmod")) r.hasFmod = true;
                if (node.depth < MAX_DEPTH) {
                    try {
                        for (DocumentFile child : f.listFiles()) {
                            if (child != null) todo.addLast(new Node(child, node.depth + 1));
                        }
                    } catch (SecurityException ex) {
                        r.warnings.add("Some subfolders were not accessible.");
                    }
                }
                continue;
            }

            r.scannedFiles++;
            if (n.equals("unityplayer.dll")) r.hasUnityPlayer = true;
            if (n.equals("gameassembly.dll")) r.hasGameAssembly = true;
            if (n.equals("global-metadata.dat")) r.hasGlobalMetadata = true;
            if (n.equals("assembly-csharp.dll") || n.equals("unityengine.coremodule.dll")) r.hasManagedAssemblies = true;
            if (n.equals("unity.inputsystem.dll")) r.hasNewInputSystem = true;
            if (n.equals("unityengine.inputlegacymodule.dll")) r.hasLegacyInput = true;
            if (n.equals("catalog.json") || (n.startsWith("catalog_") && n.endsWith(".json"))) r.hasAddressables = true;
            if (n.endsWith(".bundle") || n.endsWith(".assetbundle") || n.contains("assetbundle")) r.hasAssetBundles = true;
            if (n.contains("wwise") || n.endsWith(".bnk")) r.hasWwise = true;
            if (n.contains("fmod") || n.endsWith(".bank")) r.hasFmod = true;
            if ((n.endsWith(".dll") || n.endsWith(".so") || n.endsWith(".dylib")) && n.contains("plugin")) r.hasPlugins = true;
            if (n.endsWith(".exe")) add(r.evidence, "Executable: " + name);

            if (n.equals("globalgamemanagers") || n.equals("globalgamemanagers.assets")) {
                String data = readPrefix(resolver, uri, 512 * 1024);
                if (data != null) {
                    Matcher m = UNITY_VERSION.matcher(data);
                    if (m.find()) version = m.group();
                }
            }
            if (n.equals("boot.config")) {
                String data = readPrefix(resolver, uri, 64 * 1024);
                if (data != null) {
                    String s = data.toLowerCase(Locale.ROOT);
                    if (s.contains("force-d3d11")) append(graphics, "force-d3d11");
                    if (s.contains("force-d3d12")) append(graphics, "force-d3d12");
                    if (s.contains("force-vulkan")) append(graphics, "force-vulkan");
                }
            }
        }

        if (version != null) r.unityVersion = version;
        if (r.hasGameAssembly) r.scriptingBackend = "IL2CPP (GameAssembly.dll)";
        else if (r.hasManagedAssemblies) r.scriptingBackend = "Mono (managed DLLs)";
        if (r.hasUnityPlayer && r.hasDataFolder) r.platformEvidence = "Likely Windows Player";
        else if (r.hasUnityPlayer) r.platformEvidence = "UnityPlayer.dll found; Data folder missing";
        r.graphicsHints = graphics.length() == 0 ? "No explicit graphics flags found" : graphics.toString();

        if (!r.hasUnityPlayer) r.warnings.add("UnityPlayer.dll not found; check that the selected folder is the Player root.");
        if (!r.hasDataFolder) r.warnings.add("No *_Data folder found.");
        if (!r.hasGameAssembly && !r.hasManagedAssemblies) r.warnings.add("Mono/IL2CPP backend could not be inferred.");
        if (r.scannedFiles >= MAX_FILES) r.warnings.add("Scan limit reached; report may be incomplete.");
        add(r.evidence, "Files scanned: " + r.scannedFiles);
        return r;
    }

    private static String readPrefix(ContentResolver resolver, Uri uri, int limit) {
        try (InputStream in = resolver.openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) return null;
            byte[] b = new byte[8192];
            int total = 0, count;
            while ((count = in.read(b)) > 0 && total < limit) {
                int len = Math.min(count, limit - total);
                out.write(b, 0, len);
                total += len;
            }
            return new String(out.toByteArray(), StandardCharsets.ISO_8859_1);
        } catch (Exception ex) {
            return null;
        }
    }

    private static void add(java.util.List<String> list, String value) {
        if (!list.contains(value)) list.add(value);
    }

    private static void append(StringBuilder b, String s) {
        if (b.length() > 0) b.append(", ");
        b.append(s);
    }
}
