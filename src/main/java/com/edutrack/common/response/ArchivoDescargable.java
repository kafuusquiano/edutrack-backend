package com.edutrack.common.response;
// Archivo servido por el backend (documentos y CV privados): se muestra en el navegador, nunca se expone su URL
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

public record ArchivoDescargable(String nombre, byte[] bytes, String mime) {

    public ResponseEntity<byte[]> respuesta() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mime))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(nombre, StandardCharsets.UTF_8).build().toString())
                // Datos personales: que ni el navegador ni intermediarios guarden copia
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(bytes);
    }
}
