package com.edutrack.modules.solicitud.spi;

/** Lo que el módulo solicitud necesita del CV (lo implementa curriculum: CurriculumApi). */
public interface ConsultaCurriculum {

    /** El estudiante tiene un CV subido */
    boolean existsByUsuarioId(Long usuarioId);
}
