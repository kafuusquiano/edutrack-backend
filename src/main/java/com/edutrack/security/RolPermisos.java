package com.edutrack.security;

import com.edutrack.modules.usuario.entity.Rol;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.edutrack.security.Permiso.*;

// Único lugar donde se decide qué puede hacer cada rol
public final class RolPermisos {

    private static final Set<Permiso> COORDINACION = EnumSet.of(
            SOLICITUD_VER_TODAS, SOLICITUD_CAMBIAR_ESTADO, CONVENIO_GESTIONAR,
            EMPRESA_GESTIONAR, USUARIO_LISTAR, REPORTE_VER, AUDITORIA_VER, AVISO_ENVIAR, HORAS_REVISAR);

    private static final Map<Rol, Set<Permiso>> PERMISOS = Map.of(
            Rol.ESTUDIANTE, EnumSet.of(
                    SOLICITUD_CREAR, HORAS_REGISTRAR, DOCUMENTO_SUBIR, EVALUACION_CREAR, CV_GESTIONAR),
            Rol.EMPRESA, EnumSet.of(
                    SOLICITUD_CAMBIAR_ESTADO, EVALUACION_CREAR, EMPRESA_PROPIA, TALENTO_VER, AVISO_ENVIAR, HORAS_REVISAR),
            // Solo actúa sobre las prácticas asignadas (lo verifica ControlAcceso)
            Rol.SUPERVISOR_EMPRESA, EnumSet.of(
                    SOLICITUD_CAMBIAR_ESTADO, EVALUACION_CREAR, AVISO_ENVIAR, HORAS_REVISAR),
            Rol.COORDINADOR, COORDINACION,
            Rol.ADMIN_INSTITUCION, union(COORDINACION, EnumSet.of(USUARIO_GESTIONAR, INSTITUCION_CONFIGURAR)),
            // Solo administra instituciones: no ve prácticas, estudiantes ni empresas (ver FiltroPlataforma)
            Rol.PLATAFORMA, EnumSet.of(PLATAFORMA_GESTIONAR)
    );

    private RolPermisos() {}

    private static Set<Permiso> union(Set<Permiso> a, Set<Permiso> b) {
        EnumSet<Permiso> r = EnumSet.copyOf(a);
        r.addAll(b);
        return r;
    }

    public static Set<Permiso> de(Rol rol) {
        return rol == null ? Set.of() : PERMISOS.getOrDefault(rol, Set.of());
    }
}
