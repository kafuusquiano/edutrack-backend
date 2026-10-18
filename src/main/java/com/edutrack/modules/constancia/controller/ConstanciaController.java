package com.edutrack.modules.constancia.controller;
// Constancia de prácticas: datos y PDF (con sesión) y verificación pública por código (sin sesión)
import com.edutrack.shared.response.ApiResponse;
import com.edutrack.shared.util.IpCliente;
import com.edutrack.modules.constancia.dto.ConstanciaDTO;
import com.edutrack.modules.constancia.service.ConstanciaService;
import com.edutrack.security.LimitadorIntentos;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ConstanciaController {

    private final ConstanciaService constanciaService;
    private final LimitadorIntentos limitador;

    @GetMapping("/constancias/solicitud/{solicitudId}")
    public ResponseEntity<ApiResponse<ConstanciaDTO>> obtener(@PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(constanciaService.obtener(solicitudId)));
    }

    @GetMapping("/constancias/solicitud/{solicitudId}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long solicitudId) {
        return constanciaService.pdf(solicitudId).respuesta();
    }

    @PatchMapping("/constancias/solicitud/{solicitudId}/anular")
    public ResponseEntity<ApiResponse<ConstanciaDTO>> anular(@PathVariable Long solicitudId,
                                                             @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Constancia anulada", constanciaService.anular(solicitudId, body.get("motivo"))));
    }

    // Pública: la consulta quien recibe la constancia (empleador, otra universidad). Limitada contra barridos.
    @GetMapping("/public/constancias/{codigo}")
    public ResponseEntity<ApiResponse<ConstanciaDTO>> verificar(@PathVariable String codigo, HttpServletRequest request) {
        limitador.verificar("verificar-constancia:" + IpCliente.de(request), 30, Duration.ofMinutes(10),
                "Demasiadas consultas. Inténtalo de nuevo en unos minutos.");
        return ResponseEntity.ok(ApiResponse.ok(constanciaService.verificar(codigo)));
    }
}
