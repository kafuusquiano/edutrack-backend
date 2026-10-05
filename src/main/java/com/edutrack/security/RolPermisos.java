package com.edutrack.security;

import com.edutrack.modules.usuario.entity.Rol;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.edutrack.security.Permiso.*;

// Único lugar donde se decide qué puede hacer cada rol
public final class RolPermisos {

    private static final Map<Rol, Set<Permiso>> PERMISOS = Map.of(
            Rol.ESTUDIANTE, EnumSet.of(
                    SOLICITUD_CREAR, HORAS_REGISTRAR, DOCUMENTO_SUBIR, EVALUACION_CREAR),
            Rol.EMPRESA, EnumSet.of(
                    SOLICITUD_CAMBIAR_ESTADO, EVALUACION_CREAR, EMPRESA_PROPIA),
            Rol.COORDINADOR, EnumSet.of(
                    SOLICITUD_VER_TODAS, SOLICITUD_CAMBIAR_ESTADO, CONVENIO_GESTIONAR,
                    EMPRESA_GESTIONAR, USUARIO_LISTAR, REPORTE_VER, AUDITORIA_VER)
    );

    private RolPermisos() {}

    public static Set<Permiso> de(Rol rol) {
        return rol == null ? Set.of() : PERMISOS.getOrDefault(rol, Set.of());
    }
}
