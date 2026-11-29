package com.unityportkit.analyzer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;

public class BinaryInspectorTest {
    @Test public void detectsUnitySixVersion() {
        List<String> v=BinaryInspector.findUnityVersions("Unity 6000.3.13f1".getBytes(StandardCharsets.ISO_8859_1));
        assertTrue(v.contains("6000.3.13f1"));
    }
    @Test public void detectsLegacyUnityVersion() {
        assertTrue(BinaryInspector.findUnityVersions("2022.3.62f1".getBytes(StandardCharsets.ISO_8859_1)).contains("2022.3.62f1"));
    }
    @Test public void detectsUnityFiveVersion() {
        assertTrue(BinaryInspector.findUnityVersions("5.6.7f1".getBytes(StandardCharsets.ISO_8859_1)).contains("5.6.7f1"));
    }
    @Test public void detectsPeX64() { assertEquals("x86_64 (AMD64)",BinaryInspector.detectPeArchitecture(peHeader(0x8664))); }
    @Test public void detectsPeArm64() { assertEquals("ARM64 (AArch64)",BinaryInspector.detectPeArchitecture(peHeader(0xAA64))); }
    @Test public void detectsElfArm64() {
        byte[] b=new byte[64]; b[0]=0x7f;b[1]='E';b[2]='L';b[3]='F';b[4]=2;b[5]=1;b[18]=(byte)183;
        assertEquals("ELF ARM64 (AArch64)",BinaryInspector.detectElfArchitecture(b));
    }
    @Test public void detectsMachOX64() {
        byte[] b=new byte[64];b[0]=(byte)0xCF;b[1]=(byte)0xFA;b[2]=(byte)0xED;b[3]=(byte)0xFE;b[4]=7;b[7]=1;
        assertEquals("Mach-O x86_64",BinaryInspector.detectMachOArchitecture(b));
    }
    @Test public void detectsIl2CppMetadataVersion() {
        byte[] b={(byte)0xAF,0x1B,(byte)0xB1,(byte)0xFA,29,0,0,0};
        assertEquals("29",BinaryInspector.detectIl2CppMetadataVersion(b));
    }
    @Test public void detectsUnityFsContainer() {
        assertEquals("UnityFS",BinaryInspector.detectUnityArchive("UnityFS\u00001.x\u0000".getBytes(StandardCharsets.US_ASCII)));
    }
    private static byte[] peHeader(int m) {
        byte[] b=new byte[512];b[0]='M';b[1]='Z';b[0x3C]=(byte)0x80;b[0x80]='P';b[0x81]='E';b[0x84]=(byte)m;b[0x85]=(byte)(m>>>8);return b;
    }
}
