package com.unityportkit.analyzer;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import androidx.documentfile.provider.DocumentFile;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Read-only inspection of a Windows Unity Player directory through Android SAF. */
public final class UnityGameAnalyzer {
    private static final int MAX_ENTRIES=30000, MAX_DEPTH=32, MAX_NATIVE_RECORDS=400;
    private static final int MAX_HEADER_BYTES=64*1024, MAX_VERSION_BYTES=4*1024*1024;
    private UnityGameAnalyzer(){}

    private static final class Node {
        final DocumentFile file; final int depth; final String path;
        Node(DocumentFile f,int d,String p){file=f;depth=d;path=p;}
    }

    public static AnalysisReport analyze(Context context, Uri treeUri) throws Exception {
        long started=System.currentTimeMillis();
        DocumentFile root=DocumentFile.fromTreeUri(context,treeUri);
        if(root==null||!root.exists()||!root.isDirectory())
            throw new IllegalArgumentException("Не удалось открыть папку. Выбери корневую папку Windows Unity Player.");

        ContentResolver resolver=context.getContentResolver();
        AnalysisReport r=new AnalysisReport();
        String rootName=safeName(root);
        if(!rootName.trim().isEmpty())r.gameName=rootName;
        ArrayDeque<Node> queue=new ArrayDeque<>();
        Set<String> seen=new HashSet<>(), unreadable=new HashSet<>();
        Map<String,String> versions=new LinkedHashMap<>();
        Map<String,Integer> peArch=new LinkedHashMap<>(), extensions=new LinkedHashMap<>();
        StringBuilder graphics=new StringBuilder();
        queue.add(new Node(root,0,""));

        while(!queue.isEmpty()&&r.visitedEntries<MAX_ENTRIES){
            Node node=queue.removeFirst();
            DocumentFile f=node.file;
            Uri uri=f.getUri();
            if(uri!=null&&!seen.add(uri.toString()))continue;
            r.visitedEntries++;
            String name=safeName(f), lower=name.toLowerCase(Locale.ROOT);
            String path=node.path.isEmpty()?name:node.path;
            String pathLower=path.toLowerCase(Locale.ROOT);

            if(!f.canRead()){
                if(f.isDirectory()){
                    r.failedDirectories++; r.directoryListingHadErrors=true;
                    add(r.warnings,"Нет доступа к каталогу: "+path);
                }else markUnreadable(r,unreadable,path);
            }

            if(f.isDirectory()){
                r.scannedDirectories++;
                if(node.depth==1)addLimited(r.topLevelEntries,name+"/",150);
                inspectDirectory(r,name,path);
                if(node.depth>=MAX_DEPTH){r.depthLimitReached=true;continue;}
                try{
                    DocumentFile[] children=f.listFiles();
                    if(children==null){
                        r.failedDirectories++;r.directoryListingHadErrors=true;
                        add(r.warnings,"Не удалось получить список каталога: "+path);
                    }else{
                        for(DocumentFile child:children){
                            if(child==null)continue;
                            if(r.visitedEntries+queue.size()>=MAX_ENTRIES){r.entryLimitReached=true;break;}
                            String childName=safeName(child);
                            queue.addLast(new Node(child,node.depth+1,path.isEmpty()?childName:path+"/"+childName));
                        }
                    }
                }catch(Exception e){
                    r.failedDirectories++;r.directoryListingHadErrors=true;
                    add(r.warnings,"Ошибка чтения каталога "+path+": "+e.getClass().getSimpleName());
                }
                continue;
            }

            r.scannedFiles++;
            if(node.depth==1)addLimited(r.topLevelEntries,name,150);
            long size=safeLength(f);
            if(size>0)r.knownBytesTotal+=size;
            String ext=extension(lower);
            if(!ext.isEmpty())inc(extensions,ext);

            if(lower.endsWith(".exe")){
                add(r.evidence,"EXE: "+path);
                if(!r.hasMainExecutable&&!lower.contains("crashhandler")){
                    r.hasMainExecutable=true;r.mainExecutablePath=path;
                }
            }
            if(lower.equals("unityplayer.dll")){r.hasUnityPlayer=true;r.unityPlayerPath=path;}
            if(lower.equals("gameassembly.dll")){r.hasGameAssembly=true;r.gameAssemblyPath=path;}
            if(lower.equals("global-metadata.dat")){
                r.hasGlobalMetadata=true;r.globalMetadataPath=path;
                byte[] meta=readPrefix(resolver,uri,64);
                if(meta==null)markUnreadable(r,unreadable,path);
                else r.il2cppMetadataFormatVersion=BinaryInspector.detectIl2CppMetadataVersion(meta);
            }

            if(lower.equals("assembly-csharp.dll")||lower.equals("unityengine.coremodule.dll")
                    ||(pathLower.contains("/managed/")&&lower.endsWith(".dll")))r.hasManagedAssemblies=true;
            if(lower.equals("unity.inputsystem.dll")||lower.contains("inputsystem"))r.hasNewInputSystem=true;
            if(lower.equals("unityengine.inputlegacymodule.dll")||lower.contains("inputlegacy"))r.hasLegacyInput=true;
            if(lower.equals("catalog.json")||(lower.startsWith("catalog_")&&lower.endsWith(".json")))r.hasAddressables=true;
            if(lower.endsWith(".bundle")||lower.endsWith(".assetbundle")||lower.endsWith(".ab")||lower.contains("assetbundle"))r.hasAssetBundles=true;
            if(lower.equals("data.unity3d")||lower.endsWith(".unity3d")){
                r.hasCompressedPlayerData=true;addLimited(r.dataContainers,path,100);
            }
            if(lower.contains("wwise")||lower.contains("aksoundengine")||lower.endsWith(".bnk"))r.hasWwise=true;
            if(lower.contains("fmod")||lower.endsWith(".bank"))r.hasFmod=true;
            if(lower.endsWith(".dll")&&(pathLower.contains("/plugins/")||pathLower.startsWith("plugins/")))r.hasPlugins=true;

            if(isBinary(lower)){
                r.nativeBinaryFilesTotal++;
                String arch="Не определена";
                if(lower.endsWith(".exe")||lower.endsWith(".dll")){
                    byte[] header=readPrefix(resolver,uri,MAX_HEADER_BYTES);
                    if(header==null)markUnreadable(r,unreadable,path);
                    else{
                        arch=BinaryInspector.detectPeArchitecture(header);
                        if(!arch.startsWith("Не PE")&&!arch.startsWith("MZ найден")){
                            r.peFilesTotal++;inc(peArch,arch);
                            if("x86_64 (AMD64)".equals(arch))r.hasWindowsX64Pe=true;
                            if(lower.equals("gameassembly.dll"))r.gameAssemblyArchitecture=arch;
                            if(lower.equals("unityplayer.dll"))r.unityPlayerArchitecture=arch;
                            if(lower.endsWith(".exe")&&!lower.contains("crashhandler")&&r.executableArchitecture.equals("Не определена"))r.executableArchitecture=arch;
                        }
                    }
                }else if(lower.endsWith(".so")){
                    byte[] header=readPrefix(resolver,uri,64);
                    if(header==null)markUnreadable(r,unreadable,path);
                    else arch=BinaryInspector.detectElfArchitecture(header);
                }else if(lower.endsWith(".dylib")){
                    byte[] header=readPrefix(resolver,uri,64);
                    if(header==null)markUnreadable(r,unreadable,path);
                    else arch=BinaryInspector.detectMachOArchitecture(header);
                }
                if(r.nativeBinaries.size()<MAX_NATIVE_RECORDS)
                    r.nativeBinaries.add(new AnalysisReport.NativeBinary(name,path,arch,classify(lower),size));
                else r.nativeListTruncated=true;
            }

            // Unity version may be present in serialized metadata or PE version resources.
            if(isVersionSource(lower)){
                byte[] bytes=readPrefix(resolver,uri,MAX_VERSION_BYTES);
                if(lower.equals("unityplayer.dll")){
                    byte[] tail=readTail(resolver,uri,size,1024*1024);
                    if(tail!=null)bytes=concat(bytes,tail);
                }
                if(bytes==null)markUnreadable(r,unreadable,path);
                else for(String candidate:BinaryInspector.findUnityVersions(bytes))
                    if(!versions.containsKey(candidate))versions.put(candidate,path);
            }

            if(lower.equals("boot.config")){
                byte[] bytes=readPrefix(resolver,uri,64*1024);
                if(bytes==null)markUnreadable(r,unreadable,path);
                else{
                    String text=new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
                    if(text.contains("force-d3d11"))hint(graphics,"force-d3d11");
                    if(text.contains("force-d3d12"))hint(graphics,"force-d3d12");
                    if(text.contains("force-vulkan"))hint(graphics,"force-vulkan");
                    if(text.contains("force-glcore"))hint(graphics,"force-glcore");
                    if(text.contains("force-gfx-metal"))hint(graphics,"force-gfx-metal");
                }
            }

            if(isUnityContainer(lower)){
                String signature=BinaryInspector.detectUnityArchive(readPrefix(resolver,uri,64));
                if(!signature.isEmpty()){
                    addLimited(r.dataContainers,path+" ["+signature+"]",100);
                    if(pathLower.contains("addressables")||pathLower.contains("/aa/"))r.hasAddressables=true;
                    if(!lower.equals("data.unity3d"))r.hasAssetBundles=true;
                }
            }
        }

        if(!queue.isEmpty())r.entryLimitReached=true;
        if(!versions.isEmpty()){
            List<Map.Entry<String,String>> ordered=new ArrayList<>(versions.entrySet());
            Collections.sort(ordered,Comparator.comparingInt(e->versionPriority(e.getValue())));
            for(Map.Entry<String,String> e:ordered)r.unityVersionCandidates.add(e.getKey());
            r.unityVersion=r.unityVersionCandidates.get(0);
            r.unityVersionSource=versions.get(r.unityVersion);
        }
        for(Map.Entry<String,Integer> e:peArch.entrySet())r.peArchitectureCounts.add(e.getKey()+": "+e.getValue());
        List<Map.Entry<String,Integer>> extSorted=new ArrayList<>(extensions.entrySet());
        Collections.sort(extSorted,(a,b)->Integer.compare(b.getValue(),a.getValue()));
        for(Map.Entry<String,Integer> e:extSorted)r.fileExtensionCounts.add("."+e.getKey()+": "+e.getValue());

        if(r.hasGameAssembly)r.scriptingBackend="IL2CPP (GameAssembly.dll)";
        else if(r.hasManagedAssemblies)r.scriptingBackend="Mono (управляемые DLL)";
        else r.scriptingBackend="Не определён по найденным признакам";
        if(r.hasUnityPlayer&&r.hasDataFolder){
            r.platformEvidence="Windows Unity Player: UnityPlayer.dll + *_Data";
            if(r.hasMainExecutable&&!r.executableArchitecture.equals("Не определена"))r.platformEvidence+="; EXE: "+r.executableArchitecture;
        }else if(r.hasUnityPlayer)r.platformEvidence="UnityPlayer.dll найден; проверь полноту корневой папки";
        r.graphicsHints=graphics.length()==0?"Явный graphics flag в boot.config не найден":graphics.toString();
        r.dataContainerSummary=r.dataContainers.isEmpty()?"Отдельный data.unity3d / UnityFS контейнер не обнаружен":String.join("; ",r.dataContainers);

        if(!r.hasUnityPlayer)add(r.warnings,"Не найден UnityPlayer.dll: возможно, выбрана не корневая папка Player.");
        if(!r.hasDataFolder)add(r.warnings,"Не найдена папка *_Data; структура Windows Player может быть неполной.");
        if(!r.hasGameAssembly&&!r.hasManagedAssemblies)add(r.warnings,"Не удалось надёжно определить Mono или IL2CPP.");
        if(r.hasGameAssembly&&!r.hasGlobalMetadata)add(r.warnings,"GameAssembly.dll найден, но global-metadata.dat не обнаружен.");
        if(r.unityVersionCandidates.isEmpty())add(r.warnings,"Версия Unity не извлечена из проверенных файлов. Это не означает, что версия отсутствует.");
        if(!r.hasNewInputSystem&&!r.hasLegacyInput)add(r.warnings,"Маркеры Input System не найдены; в IL2CPP-сборках это не доказывает отсутствие соответствующей системы ввода.");
        if(r.scannedFiles<40)add(r.warnings,"Просканировано мало файлов. Это может быть компактная сборка, но проверь, что выбрана вся папка игры и присутствуют крупные data-файлы.");
        if(r.depthLimitReached)add(r.warnings,"Достигнут лимит глубины каталогов; часть дерева могла быть пропущена.");
        if(r.entryLimitReached)add(r.warnings,"Достигнут лимит количества элементов; анализ неполный.");
        if(r.directoryListingHadErrors)add(r.warnings,"Были ошибки чтения каталогов. Проверь разрешение Android на выбранную папку.");
        if(r.unreadableFiles>0)add(r.warnings,"Некоторые важные файлы не удалось прочитать: "+r.unreadableFiles+".");
        if(r.nativeListTruncated)add(r.warnings,"Список нативных файлов сокращён до "+MAX_NATIVE_RECORDS+" записей; общий счётчик сохранён.");

        if(r.hasGameAssembly){
            add(r.compatibilityNotes,"Обнаружен IL2CPP. GameAssembly.dll содержит нативный код Windows и не является переносимой ARM64-библиотекой Android.");
            if(r.gameAssemblyArchitecture.contains("x86_64"))add(r.compatibilityNotes,"GameAssembly.dll собран под x86_64; для Android ARM64 потребуется отдельная ARM64-сборка игрового кода и совместимого Unity Player.");
            if(r.hasGlobalMetadata)add(r.compatibilityNotes,"global-metadata.dat найден. Версия его формата — отдельная характеристика, не равная версии Unity Editor.");
        }
        if(r.unityPlayerArchitecture.contains("x86_64"))add(r.compatibilityNotes,"UnityPlayer.dll — Windows x86_64. Для Android нужен Android Unity Player соответствующей версии.");
        if(r.hasCompressedPlayerData)add(r.compatibilityNotes,"Найден контейнер data.unity3d. Его следует анализировать отдельно от отдельных AssetBundles.");

        r.scanDurationMs=System.currentTimeMillis()-started;
        r.scanStatus=r.entryLimitReached||r.depthLimitReached||r.directoryListingHadErrors||r.unreadableFiles>0
                ?"Частичный: дерево прочитано не полностью":"Обход завершён без известных ошибок доступа";
        add(r.evidence,"Просканировано файлов: "+r.scannedFiles);
        add(r.evidence,"Просканировано каталогов: "+r.scannedDirectories);
        add(r.evidence,"Всего обработано элементов: "+r.visitedEntries);
        add(r.evidence,"Известный объём файлов: "+formatBytes(r.knownBytesTotal));
        return r;
    }

    private static void inspectDirectory(AnalysisReport r,String name,String path){
        String n=name.toLowerCase(Locale.ROOT),p=path.toLowerCase(Locale.ROOT);
        if(n.endsWith("_data")||n.equals("data")){r.hasDataFolder=true;r.dataFolderPath=path;add(r.evidence,"Папка данных Unity: "+path);}
        if(n.equals("il2cpp_data")||n.equals("il2cppdata")){r.hasIl2CppDataFolder=true;r.il2cppDataPath=path;}
        if(n.equals("metadata")&&p.contains("il2cpp_data"))r.hasIl2CppDataFolder=true;
        if(n.equals("plugins")){r.hasPlugins=true;addLimited(r.nativePluginDirectories,path,100);}
        else if((p.contains("/plugins/")||p.startsWith("plugins/"))&&(n.equals("x86_64")||n.equals("x86")||n.equals("arm64")||n.equals("arm64-v8a")||n.equals("armeabi-v7a")||n.equals("android"))){
            r.hasPlugins=true;addLimited(r.nativePluginDirectories,path,100);
        }
        if(n.equals("aa")||n.contains("addressables"))r.hasAddressables=true;
        if(n.contains("wwise"))r.hasWwise=true;
        if(n.contains("fmod"))r.hasFmod=true;
        if(n.equals("monobleedingedge")||n.equals("managed"))r.hasManagedAssemblies=true;
        if(n.contains("backupthisfolder_butdontshipitwithyourgame"))r.hasBackupFolder=true;
    }
    private static int versionPriority(String p){String s=p.toLowerCase(Locale.ROOT);if(s.contains("globalgamemanagers"))return 0;if(s.endsWith("unityplayer.dll"))return 1;if(s.endsWith("data.unity3d"))return 2;if(s.endsWith("boot.config"))return 3;return 4;}
    private static boolean isVersionSource(String n){return n.equals("globalgamemanagers")||n.equals("globalgamemanagers.assets")||n.startsWith("globalgamemanagers.split")||n.equals("data.unity3d")||n.equals("boot.config")||n.equals("unityplayer.dll");}
    private static boolean isBinary(String n){return n.endsWith(".dll")||n.endsWith(".exe")||n.endsWith(".so")||n.endsWith(".dylib");}
    private static boolean isUnityContainer(String n){return n.endsWith(".unity3d")||n.endsWith(".bundle")||n.endsWith(".assetbundle")||n.endsWith(".ab");}
    private static String classify(String n){if(n.equals("gameassembly.dll"))return "IL2CPP game code";if(n.equals("unityplayer.dll"))return "Unity Player";if(n.endsWith(".exe"))return "Windows executable";if(n.endsWith(".so"))return "ELF shared library";if(n.endsWith(".dylib"))return "Mach-O shared library";return "Native DLL / plugin candidate";}
    private static byte[] readPrefix(ContentResolver resolver,Uri uri,int max){
        try(InputStream in=resolver.openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream(Math.min(max,8192))){
            if(in==null)return null;byte[] b=new byte[8192];int total=0,n;
            while((n=in.read(b))!=-1&&total<max){int count=Math.min(n,max-total);out.write(b,0,count);total+=count;}
            return out.toByteArray();
        }catch(Exception ignored){return null;}
    }
    private static byte[] readTail(ContentResolver resolver,Uri uri,long length,int max){
        if(length<=max||length<=0)return null;
        try(InputStream in=resolver.openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream(max)){
            if(in==null)return null;long remaining=length-max;byte[] skip=new byte[8192];
            while(remaining>0){long n=in.skip(remaining);if(n>0)remaining-=n;else{int want=(int)Math.min(remaining,skip.length);int used=in.read(skip,0,want);if(used<0)return null;if(used>0)remaining-=used;}}
            byte[] b=new byte[8192];int total=0,n;
            while((n=in.read(b))!=-1&&total<max){int count=Math.min(n,max-total);out.write(b,0,count);total+=count;}
            return out.toByteArray();
        }catch(Exception ignored){return null;}
    }
    private static byte[] concat(byte[] a,byte[] b){if(a==null)return b;if(b==null)return a;byte[] c=new byte[a.length+b.length];System.arraycopy(a,0,c,0,a.length);System.arraycopy(b,0,c,a.length,b.length);return c;}
    private static String safeName(DocumentFile f){try{String n=f.getName();return n==null?"[без имени]":n;}catch(Exception e){return "[ошибка имени]";}}
    private static long safeLength(DocumentFile f){try{return f.length();}catch(Exception e){return -1;}}
    private static String extension(String n){int slash=n.lastIndexOf('/'),dot=n.lastIndexOf('.');return dot>slash?n.substring(dot+1):"";}
    private static void inc(Map<String,Integer> m,String k){Integer n=m.get(k);m.put(k,n==null?1:n+1);}
    private static void markUnreadable(AnalysisReport r,Set<String> seen,String path){if(seen.add(path))r.unreadableFiles++;}
    private static void addLimited(List<String> l,String v,int max){if(l.size()<max&&!l.contains(v))l.add(v);}
    private static void add(List<String> l,String v){if(!l.contains(v))l.add(v);}
    private static void hint(StringBuilder b,String s){if(b.length()>0)b.append("; ");b.append(s);}
    private static String formatBytes(long n){if(n<=0)return "неизвестно";if(n<1024)return n+" B";if(n<1048576)return String.format(Locale.ROOT,"%.1f KiB",n/1024.0);if(n<1073741824L)return String.format(Locale.ROOT,"%.1f MiB",n/1048576.0);return String.format(Locale.ROOT,"%.2f GiB",n/1073741824.0);}
}
