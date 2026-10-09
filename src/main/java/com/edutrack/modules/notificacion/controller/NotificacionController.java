package com.edutrack.modules.notificacion.controller;
// Bandeja de notificaciones del usuario actual (la lógica vive en NotificacionService)
import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.notificacion.dto.NotificacionDTO;
import com.edutrack.modules.notificacion.service.NotificacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {

    private final NotificacionService notificacionService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<NotificacionDTO>>> getMias(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.ok(notificacionService.mias(userDetails.getUsername())));
    }

    @GetMapping("/no-leidas")
    public ResponseEntity<ApiResponse<Long>> contarNoLeidas(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.ok(notificacionService.noLeidas(userDetails.getUsername())));
    }

    @PatchMapping("/{id}/leer")
    public ResponseEntity<ApiResponse<Void>> marcarLeida(@PathVariable Long id,
                                                         @AuthenticationPrincipal UserDetails userDetails) {
        notificacionService.marcarLeida(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.ok("Notificación marcada como leída", null));
    }

    @PatchMapping("/leer-todas")
    public ResponseEntity<ApiResponse<Void>> marcarTodasLeidas(@AuthenticationPrincipal UserDetails userDetails) {
        notificacionService.marcarTodasLeidas(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.ok("Todas marcadas como leídas", null));
    }
}
