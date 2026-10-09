package com.edutrack.modules.plataforma.controller;
// Panel de plataforma (solo PLATAFORMA_GESTIONAR): instituciones clientes y sus administradores
import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.plataforma.dto.InstitucionPlataformaDTO;
import com.edutrack.modules.plataforma.dto.InstitucionRequest;
import com.edutrack.modules.plataforma.service.PlataformaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/plataforma")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('PLATAFORMA_GESTIONAR')")
public class PlataformaController {

    private final PlataformaService plataformaService;

    @GetMapping("/resumen")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resumen() {
        return ResponseEntity.ok(ApiResponse.ok(plataformaService.resumen()));
    }

    @GetMapping("/instituciones")
    public ResponseEntity<ApiResponse<List<InstitucionPlataformaDTO>>> listar() {
        return ResponseEntity.ok(ApiResponse.ok(plataformaService.listar()));
    }

    @PostMapping("/instituciones")
    public ResponseEntity<ApiResponse<InstitucionPlataformaDTO>> crear(@Valid @RequestBody InstitucionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Institución creada: se invitó a su administrador", plataformaService.crear(req)));
    }

    @PutMapping("/instituciones/{id}")
    public ResponseEntity<ApiResponse<InstitucionPlataformaDTO>> actualizar(@PathVariable Long id,
                                                                            @Valid @RequestBody InstitucionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Institución actualizada", plataformaService.actualizar(id, req)));
    }

    @PatchMapping("/instituciones/{id}/estado")
    public ResponseEntity<ApiResponse<InstitucionPlataformaDTO>> cambiarEstado(@PathVariable Long id,
                                                                               @RequestBody Map<String, Boolean> body) {
        boolean activa = Boolean.TRUE.equals(body.get("activa"));
        return ResponseEntity.ok(ApiResponse.ok(activa ? "Institución reactivada" : "Institución suspendida",
                plataformaService.cambiarEstado(id, activa)));
    }

    @PostMapping("/instituciones/{id}/administradores")
    public ResponseEntity<ApiResponse<InstitucionPlataformaDTO>> invitarAdministrador(@PathVariable Long id,
                                                                                      @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Invitación enviada",
                plataformaService.invitarAdministrador(id, body.get("nombre"), body.get("email"))));
    }

    @PostMapping("/administradores/{usuarioId}/reenviar")
    public ResponseEntity<ApiResponse<Void>> reenviar(@PathVariable Long usuarioId) {
        plataformaService.reenviarInvitacion(usuarioId);
        return ResponseEntity.ok(ApiResponse.ok("Invitación reenviada", null));
    }
}
