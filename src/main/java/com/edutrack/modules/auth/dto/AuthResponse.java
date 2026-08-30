package com.edutrack.modules.auth.dto;
import java.time.LocalDateTime;

// DTO de respuesta con accessToken y datos del usuario
import com.edutrack.modules.usuario.entity.Rol;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@AllArgsConstructor
public class AuthResponse {
    private String token;
    private UserInfo user;

    @Data
    @Builder
    @AllArgsConstructor
    public static class UserInfo {
        private Long id;
        private String nombre;
        private String email;
        private Rol rol;
        private String carrera;
        private String ciclo;
        private String ruc;
        private String sector;
        private String fotoPerfil; 
        private LocalDateTime creadoEn;
    }
}