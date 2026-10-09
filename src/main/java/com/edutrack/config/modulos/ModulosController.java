package com.edutrack.config.modulos;

import com.edutrack.shared.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Qué módulos opcionales están activos: el frontend oculta del menú y de las rutas los apagados. */
@RestController
@RequiredArgsConstructor
public class ModulosController {

    private final ModulosOpcionales modulos;

    @GetMapping("/api/public/modulos")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> modulos() {
        return ResponseEntity.ok(ApiResponse.ok(modulos.estado()));
    }
}
