package com.unityportkit.analyzer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure-Java parsers for Unity version strings and common native binary headers. */
public final class BinaryInspector {
    private static final Pattern UNITY_VERSION = Pattern.compile(
            "(?<![0-9])(?:20[0-9]{2}|[5-9][0-9]{3}|5)\\.[0-9]{1,2}\\.[0-9]+[abfp][0-9]+(?:c[0-9]+)?(?![0-9])");
    private BinaryInspector() { }

    public static List<String> findUnityVersions(byte[] bytes) {
        Set<String> found = new LinkedHashSet<>();
        if (bytes == null || bytes.length == 0) return new ArrayList<>();
        scanText(new String(bytes, StandardCharsets.ISO_8859_1), found);
        scanText(new String(bytes, StandardCharsets.UTF_16LE), found);
        return new ArrayList<>(found);
    }
    private static void scanText(String value, Set<String> found) {
        Matcher m = UNITY_VERSION.matcher(value);
        while (m.find() && found.size() < 16) found.add(m.group());
    }
    public static String detectElfArchitecture(byte[] b) {
        if (b == null || b.length < 20 || (b[0]&255)!=0x7f || b[1]!='E' || b[2]!='L' || b[3]!='F') return "Не ELF / неизвестно";
        int enc=b[5]&255; boolean le=enc==1; if(!le&&enc!=2)return "ELF с неизвестным endianness";
        int machine=le?((b[18]&255)|((b[19]&255)<<8)):(((b[18]&255)<<8)|(b[19]&255));
        switch(machine){case 3:return "ELF x86";case 40:return "ELF ARM 32-bit";case 62:return "ELF x86_64";case 183:return "ELF ARM64 (AArch64)";case 243:return "ELF RISC-V";default:return String.format(java.util.Locale.ROOT,"ELF machine %d",machine);}
    }
    public static String detectMachOArchitecture(byte[] b) {
        if(b==null||b.length<8)return "Не Mach-O / неизвестно";
        int magic=(b[0]&255)|((b[1]&255)<<8)|((b[2]&255)<<16)|((b[3]&255)<<24);
        boolean le=magic==0xFEEDFACF||magic==0xFEEDFACE; boolean be=magic==0xCFFAEDFE||magic==0xCEFAEDFE;
        if(!le&&!be)return "Не Mach-O / неизвестно";
        long cpu=le?readU32(b,4):(((b[4]&255L)<<24)|((b[5]&255L)<<16)|((b[6]&255L)<<8)|(b[7]&255L));
        switch((int)cpu){case 7:return "Mach-O x86";case 0x01000007:return "Mach-O x86_64";case 12:return "Mach-O ARM32";case 0x0100000C:return "Mach-O ARM64";default:return String.format(java.util.Locale.ROOT,"Mach-O CPU 0x%08X",cpu);}
    }
    public static String detectPeArchitecture(byte[] b) {
        if(b==null||b.length<64||b[0]!='M'||b[1]!='Z')return "Не PE / неизвестно";
        long p=readU32(b,0x3C); if(p+6>b.length)return "PE-заголовок вне прочитанного диапазона";
        int o=(int)p; if(b[o]!='P'||b[o+1]!='E'||b[o+2]!=0||b[o+3]!=0)return "MZ найден, PE-заголовок не подтверждён";
        int m=(b[o+4]&255)|((b[o+5]&255)<<8);
        switch(m){case 0x014c:return "x86 (i386)";case 0x8664:return "x86_64 (AMD64)";case 0x01c0:case 0x01c2:case 0x01c4:return "ARM 32-bit";case 0xAA64:return "ARM64 (AArch64)";case 0xA641:return "ARM64EC";default:return String.format(java.util.Locale.ROOT,"PE machine 0x%04X",m);}
    }
    /** IL2CPP metadata format version; this is not the Unity Editor version. */
    public static String detectIl2CppMetadataVersion(byte[] b) {
        if(b==null||b.length<8)return "Не удалось прочитать заголовок";
        if(readU32(b,0)!=0xFAB11BAFL)return "Файл найден, magic не подтверждён";
        long v=readU32(b,4); if(v<16||v>100)return "Magic подтверждён; версия вне ожидаемого диапазона: "+v;
        return Long.toString(v);
    }
    public static String detectUnityArchive(byte[] b) {
        if(b==null||b.length<7)return "";
        String p=new String(b,0,Math.min(b.length,32),StandardCharsets.US_ASCII);
        for(String s:new String[]{"UnityFS","UnityRaw","UnityWeb","UnityArchive"})if(p.startsWith(s))return s;
        return "";
    }
    private static int readU16(byte[] b,int o){return (b[o]&255)|((b[o+1]&255)<<8);}
    private static long readU32(byte[] b,int o){return (b[o]&255L)|((b[o+1]&255L)<<8)|((b[o+2]&255L)<<16)|((b[o+3]&255L)<<24);}
}
