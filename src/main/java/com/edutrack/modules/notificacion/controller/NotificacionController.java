package com.edutrack.modules.notificacion.controller;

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
    public ResponseEntity<ApiResponse<List<Notificacion>>> getMias(
            @AuthenticationPrincipal UserDetails userDetails) {
        List<Notificacion> lista = notificacionRepository
                .findByUsuarioEmailOrderByCreadoEnDesc(userDetails.getUsername());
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
    public ResponseEntity<ApiResponse<Void>> marcarLeida(@PathVariable Long id) {
        notificacionRepository.findById(id).ifPresent(n -> {
            n.setLeida(true);
            notificacionRepository.save(n);
        });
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