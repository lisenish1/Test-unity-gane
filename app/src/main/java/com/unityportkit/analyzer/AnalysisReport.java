package com.unityportkit.analyzer;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public final class AnalysisReport {
    public String gameName="Неизвестная игра", unityVersion="Не определена", unityVersionSource="";
    public String scriptingBackend="Не определён", platformEvidence="Не подтверждена", graphicsHints="Не определены";
    public String executableArchitecture="Не определена", gameAssemblyArchitecture="Не определена", unityPlayerArchitecture="Не определена";
    public String il2cppMetadataFormatVersion="Не определена", dataContainerSummary="Не обнаружен", scanStatus="Не выполнен";
    public int scannedFiles,scannedDirectories,visitedEntries,unreadableFiles,failedDirectories,nativeBinaryFilesTotal,peFilesTotal;
    public long knownBytesTotal,scanDurationMs;
    public boolean hasUnityPlayer,hasGameAssembly,hasManagedAssemblies,hasGlobalMetadata,hasDataFolder,hasIl2CppDataFolder;
    public boolean hasAddressables,hasAssetBundles,hasCompressedPlayerData,hasWwise,hasFmod,hasPlugins,hasNewInputSystem,hasLegacyInput;
    public boolean hasBackupFolder,hasMainExecutable,hasWindowsX64Pe,entryLimitReached,depthLimitReached,nativeListTruncated,directoryListingHadErrors;
    public String mainExecutablePath="",unityPlayerPath="",gameAssemblyPath="",globalMetadataPath="",il2cppDataPath="",dataFolderPath="";
    public final List<String> unityVersionCandidates=new ArrayList<>(),peArchitectureCounts=new ArrayList<>(),fileExtensionCounts=new ArrayList<>();
    public final List<String> nativePluginDirectories=new ArrayList<>(),dataContainers=new ArrayList<>(),topLevelEntries=new ArrayList<>();
    public final List<String> evidence=new ArrayList<>(),warnings=new ArrayList<>(),compatibilityNotes=new ArrayList<>();
    public final List<NativeBinary> nativeBinaries=new ArrayList<>();

    public static final class NativeBinary {
        public final String name,path,architecture,kind;
        public final long sizeBytes;
        public NativeBinary(String name,String path,String architecture,String kind,long sizeBytes){
            this.name=name;this.path=path;this.architecture=architecture;this.kind=kind;this.sizeBytes=sizeBytes;
        }
        JSONObject toJson(){
            JSONObject j=new JSONObject();
            try{j.put("name",name);j.put("path",path);j.put("architecture",architecture);j.put("kind",kind);j.put("sizeBytes",sizeBytes);}catch(Exception ignored){}
            return j;
        }
    }

    public JSONObject toJson(){
        JSONObject j=new JSONObject();
        try{
            j.put("tool","Unity Port Kit");j.put("version","0.5.0");j.put("toolVersion","0.5.0");
            j.put("gameName",gameName);j.put("unityVersion",unityVersion);j.put("unityVersionSource",unityVersionSource);
            j.put("unityVersionCandidates",new JSONArray(unityVersionCandidates));
            j.put("scriptingBackend",scriptingBackend);j.put("platformEvidence",platformEvidence);j.put("graphicsHints",graphicsHints);
            j.put("executableArchitecture",executableArchitecture);j.put("gameAssemblyArchitecture",gameAssemblyArchitecture);
            j.put("unityPlayerArchitecture",unityPlayerArchitecture);j.put("il2cppMetadataFormatVersion",il2cppMetadataFormatVersion);
            j.put("dataContainerSummary",dataContainerSummary);j.put("scanStatus",scanStatus);
            j.put("scannedFiles",scannedFiles);j.put("scannedDirectories",scannedDirectories);j.put("visitedEntries",visitedEntries);
            j.put("unreadableFiles",unreadableFiles);j.put("failedDirectories",failedDirectories);
            j.put("nativeBinaryFilesTotal",nativeBinaryFilesTotal);j.put("peFilesTotal",peFilesTotal);
            j.put("knownBytesTotal",knownBytesTotal);j.put("scanDurationMs",scanDurationMs);
            j.put("hasUnityPlayer",hasUnityPlayer);j.put("hasGameAssembly",hasGameAssembly);j.put("hasManagedAssemblies",hasManagedAssemblies);
            j.put("hasGlobalMetadata",hasGlobalMetadata);j.put("hasDataFolder",hasDataFolder);j.put("hasIl2CppDataFolder",hasIl2CppDataFolder);
            j.put("hasAddressables",hasAddressables);j.put("hasAssetBundles",hasAssetBundles);j.put("hasCompressedPlayerData",hasCompressedPlayerData);
            j.put("hasWwise",hasWwise);j.put("hasFmod",hasFmod);j.put("hasPlugins",hasPlugins);
            j.put("hasNewInputSystem",hasNewInputSystem);j.put("hasLegacyInput",hasLegacyInput);j.put("hasBackupFolder",hasBackupFolder);
            j.put("hasMainExecutable",hasMainExecutable);j.put("hasWindowsX64Pe",hasWindowsX64Pe);
            j.put("entryLimitReached",entryLimitReached);j.put("depthLimitReached",depthLimitReached);
            j.put("nativeListTruncated",nativeListTruncated);j.put("directoryListingHadErrors",directoryListingHadErrors);
            j.put("mainExecutablePath",mainExecutablePath);j.put("unityPlayerPath",unityPlayerPath);j.put("gameAssemblyPath",gameAssemblyPath);
            j.put("globalMetadataPath",globalMetadataPath);j.put("il2cppDataPath",il2cppDataPath);j.put("dataFolderPath",dataFolderPath);
            j.put("peArchitectureCounts",new JSONArray(peArchitectureCounts));j.put("fileExtensionCounts",new JSONArray(fileExtensionCounts));
            j.put("nativePluginDirectories",new JSONArray(nativePluginDirectories));j.put("dataContainers",new JSONArray(dataContainers));
            j.put("topLevelEntries",new JSONArray(topLevelEntries));j.put("evidence",new JSONArray(evidence));
            j.put("warnings",new JSONArray(warnings));j.put("compatibilityNotes",new JSONArray(compatibilityNotes));
            JSONArray binaries=new JSONArray();for(NativeBinary b:nativeBinaries)binaries.put(b.toJson());j.put("nativeBinaries",binaries);
        }catch(Exception ignored){}
        return j;
    }
}
