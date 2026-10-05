package com.edutrack.modules.auth.dto;

import com.edutrack.modules.usuario.entity.Rol;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private String   token;
    private UserInfo user;

    // Flags especiales
    private Boolean requiere2FA;
    private String  emailPendiente2FA;
    private Boolean perfilIncompleto;   // usuario Google sin rol
    private Boolean esNuevo;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfo {
        private Long          id;
        private String        nombre;
        private String        email;
        private Rol           rol;
        private String        carrera;
        private String        ciclo;
        private String        ruc;
        private String        sector;
        private String        fotoPerfil;
        private LocalDateTime creadoEn;
        private Boolean       dosFactores;
        private Boolean       emailVerificado;
        private Long          institucionId;
        private String        institucionNombre;
        private Integer       horasRequeridas;
    }
}