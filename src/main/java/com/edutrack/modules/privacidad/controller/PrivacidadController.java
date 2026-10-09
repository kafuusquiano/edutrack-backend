package com.edutrack.modules.privacidad.controller;
// Derechos ARCO del titular: descargar sus datos y eliminar su cuenta
import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.privacidad.service.PrivacidadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/privacidad")
@RequiredArgsConstructor
public class PrivacidadController {

    private final PrivacidadService privacidadService;
    private final ObjectMapper      objectMapper;

    @GetMapping("/mis-datos")
    public ResponseEntity<byte[]> misDatos() {
        byte[] json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(privacidadService.exportar());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("mis-datos-edutrack-" + LocalDate.now() + ".json", StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(json);
    }

    @PostMapping("/eliminar-cuenta/codigo")
    public ResponseEntity<ApiResponse<Void>> solicitarEliminacion() {
        privacidadService.solicitarEliminacion();
        return ResponseEntity.ok(ApiResponse.ok("Te enviamos un código para confirmar la eliminación", null));
    }

    @PostMapping("/eliminar-cuenta")
    public ResponseEntity<ApiResponse<Void>> eliminarCuenta(@RequestBody Map<String, String> body) {
        privacidadService.eliminarCuenta(body.get("codigo"));
        return ResponseEntity.ok(ApiResponse.ok("Tu cuenta fue eliminada", null));
    }
}
