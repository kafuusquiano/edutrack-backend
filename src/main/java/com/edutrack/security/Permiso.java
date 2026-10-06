package com.edutrack.security;

// Acciones del sistema. @PreAuthorize valida permisos, no roles: un rol nuevo solo se mapea en RolPermisos.
public enum Permiso {
    SOLICITUD_VER_TODAS,
    SOLICITUD_CREAR,
    SOLICITUD_CAMBIAR_ESTADO,
    HORAS_REGISTRAR,
    DOCUMENTO_SUBIR,
    EVALUACION_CREAR,
    CONVENIO_GESTIONAR,
    EMPRESA_GESTIONAR,
    EMPRESA_PROPIA,
    USUARIO_LISTAR,
    REPORTE_VER,
    AUDITORIA_VER,
    USUARIO_GESTIONAR,        // invitar coordinadores/administradores y activar o desactivar cuentas
    INSTITUCION_CONFIGURAR,   // nombre y horas requeridas de la institución
    CV_GESTIONAR,             // el estudiante sube, reemplaza, elimina y hace visible su CV
    TALENTO_VER,              // la empresa explora el directorio de talento
    AVISO_ENVIAR,             // enviar avisos a estudiantes (coordinación, empresa, supervisor)
    HORAS_REVISAR,            // aprobar o rechazar horas (empresa, supervisor asignado, coordinación)
    PLATAFORMA_GESTIONAR      // alta y suspensión de instituciones (solo el dueño del servicio)
}
