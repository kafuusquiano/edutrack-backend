package com.edutrack.modules.usuario.entity;
// Roles: qué puede hacer cada uno se define en security/RolPermisos

public enum Rol {
    ESTUDIANTE,
    EMPRESA,              // administrador de la empresa: gestiona sus practicantes y supervisores
    SUPERVISOR_EMPRESA,   // jefe de área: solo las prácticas que tiene asignadas
    COORDINADOR,
    ADMIN_INSTITUCION,    // coordinador + gestión de cuentas y configuración de su institución
    PLATAFORMA;           // dueño del servicio: administra instituciones, sin acceso a sus datos personales

    /** Coordinador o administrador de institución: ven y gestionan todas las prácticas de su institución. */
    public boolean esCoordinacion() {
        return this == COORDINADOR || this == ADMIN_INSTITUCION;
    }
}
