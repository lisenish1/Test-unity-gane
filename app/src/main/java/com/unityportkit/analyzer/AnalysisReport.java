package com.unityportkit.analyzer;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public final class AnalysisReport {
    public String gameName = "Unknown";
    public String unityVersion = "Not detected";
    public String scriptingBackend = "Unknown";
    public String platformEvidence = "Unconfirmed";
    public String graphicsHints = "Not detected";
    public int scannedFiles;
    public boolean hasUnityPlayer, hasGameAssembly, hasManagedAssemblies;
    public boolean hasGlobalMetadata, hasDataFolder, hasAddressables, hasAssetBundles;
    public boolean hasWwise, hasFmod, hasPlugins, hasNewInputSystem, hasLegacyInput;
    public final List<String> evidence = new ArrayList<>();
    public final List<String> warnings = new ArrayList<>();

    public JSONObject toJson() {
        JSONObject j = new JSONObject();
        try {
            j.put("tool", "Unity Port Kit");
            j.put("version", "0.3.0");
            j.put("gameName", gameName);
            j.put("unityVersion", unityVersion);
            j.put("backend", scriptingBackend);
            j.put("platformEvidence", platformEvidence);
            j.put("graphicsHints", graphicsHints);
            j.put("scannedFiles", scannedFiles);
            j.put("unityPlayer", hasUnityPlayer);
            j.put("gameAssembly", hasGameAssembly);
            j.put("managedAssemblies", hasManagedAssemblies);
            j.put("globalMetadata", hasGlobalMetadata);
            j.put("dataFolder", hasDataFolder);
            j.put("addressables", hasAddressables);
            j.put("assetBundles", hasAssetBundles);
            j.put("wwise", hasWwise);
            j.put("fmod", hasFmod);
            j.put("plugins", hasPlugins);
            j.put("newInputSystem", hasNewInputSystem);
            j.put("legacyInput", hasLegacyInput);
            j.put("evidence", new JSONArray(evidence));
            j.put("warnings", new JSONArray(warnings));
        } catch (Exception ignored) { }
        return j;
    }
}
