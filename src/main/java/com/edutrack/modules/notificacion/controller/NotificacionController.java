package com.edutrack.modules.notificacion.controller;

import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.notificacion.dto.NotificacionDTO;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.notificacion.entity.Notificacion;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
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

    private final NotificacionRepository notificacionRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<List<NotificacionDTO>>> getMias(
            @AuthenticationPrincipal UserDetails userDetails) {
        List<NotificacionDTO> lista = notificacionRepository
                .findByUsuarioEmailOrderByCreadoEnDesc(userDetails.getUsername())
                .stream().map(NotificacionDTO::de).toList();
        return ResponseEntity.ok(ApiResponse.ok(lista));
    }

    @GetMapping("/no-leidas")
    public ResponseEntity<ApiResponse<Long>> contarNoLeidas(
            @AuthenticationPrincipal UserDetails userDetails) {
        long count = notificacionRepository
                .countByUsuarioEmailAndLeidaFalse(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(count));
    }

    @PatchMapping("/{id}/leer")
    public ResponseEntity<ApiResponse<Void>> marcarLeida(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Notificacion n = notificacionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada"));
        if (!n.getUsuario().getEmail().equals(userDetails.getUsername())) {
            throw new UnauthorizedException("Solo puedes marcar tus propias notificaciones");
        }
        n.setLeida(true);
        notificacionRepository.save(n);
        return ResponseEntity.ok(ApiResponse.ok("Notificación marcada como leída", null));
    }

    @PatchMapping("/leer-todas")
    public ResponseEntity<ApiResponse<Void>> marcarTodasLeidas(
            @AuthenticationPrincipal UserDetails userDetails) {
        List<Notificacion> noLeidas = notificacionRepository
                .findByUsuarioEmailAndLeidaFalse(userDetails.getUsername());
        noLeidas.forEach(n -> n.setLeida(true));
        notificacionRepository.saveAll(noLeidas);
        return ResponseEntity.ok(ApiResponse.ok("Todas marcadas como leídas", null));
    }
}