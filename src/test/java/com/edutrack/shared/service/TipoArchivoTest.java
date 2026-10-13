package com.edutrack.shared.service;
// Detección del formato real por contenido: videos de avisos (MP4, MOV, WebM) y que las imágenes HEIC/AVIF o un
// Matroska no pasen por video
import com.edutrack.shared.service.AlmacenamientoArchivos.TipoArchivo;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class TipoArchivoTest {

    private static byte[] ftyp(String marca) {
        byte[] b = new byte[32];
        b[3] = 0x20;
        System.arraycopy("ftyp".getBytes(StandardCharsets.ISO_8859_1), 0, b, 4, 4);
        System.arraycopy(marca.getBytes(StandardCharsets.ISO_8859_1), 0, b, 8, 4);
        return b;
    }

    private static byte[] ebml(String tipo) {
        byte[] b = new byte[64];
        b[0] = 0x1A; b[1] = 0x45; b[2] = (byte) 0xDF; b[3] = (byte) 0xA3;
        System.arraycopy(tipo.getBytes(StandardCharsets.ISO_8859_1), 0, b, 20, tipo.length());
        return b;
    }

    @Test
    void reconoceVideos() {
        assertEquals(TipoArchivo.MP4, TipoArchivo.detectar(ftyp("isom")));
        assertEquals(TipoArchivo.MP4, TipoArchivo.detectar(ftyp("mp42")));
        assertEquals(TipoArchivo.MOV, TipoArchivo.detectar(ftyp("qt  ")));
        assertEquals(TipoArchivo.WEBM, TipoArchivo.detectar(ebml("webm")));
        assertTrue(TipoArchivo.MP4.esVideo());
        assertFalse(TipoArchivo.PDF.esVideo());
    }

    @Test
    void rechazaLoQueNoEsVideoPermitido() {
        assertNull(TipoArchivo.detectar(ftyp("heic")));
        assertNull(TipoArchivo.detectar(ftyp("avif")));
        assertNull(TipoArchivo.detectar(ebml("matroska")));
    }

    @Test
    void sigueReconociendoDocumentosEImagenes() {
        assertEquals(TipoArchivo.PDF, TipoArchivo.detectar("%PDF-1.7 resto".getBytes(StandardCharsets.ISO_8859_1)));
        assertEquals(TipoArchivo.PNG, TipoArchivo.detectar(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0, 0, 0, 0, 0, 0, 0, 0}));
        assertEquals(TipoArchivo.JPG, TipoArchivo.detectar(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 0, 0, 0, 0, 0, 0, 0, 0}));
        assertEquals(TipoArchivo.MP4, TipoArchivo.deExtension("mp4"));
    }
}
