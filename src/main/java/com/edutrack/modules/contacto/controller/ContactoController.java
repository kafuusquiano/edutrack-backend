package com.edutrack.modules.contacto.controller;
// Endpoint público del formulario de contacto de la landing
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.contacto.dto.ContactoRequestDTO;
import com.edutrack.modules.contacto.service.ContactoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/contacto")
@RequiredArgsConstructor
public class ContactoController {

    private final ContactoService contactoService;

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> enviar(@Valid @RequestBody ContactoRequestDTO dto,
                                                    HttpServletRequest request) {
        contactoService.recibir(dto, ipCliente(request));
        return ResponseEntity.ok(ApiResponse.ok("Mensaje recibido", null));
    }

    // Detrás del proxy de Railway la IP real llega en X-Forwarded-For
    private String ipCliente(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        return (reenviada != null && !reenviada.isBlank()) ? reenviada.split(",")[0].trim() : request.getRemoteAddr();
    }
}
