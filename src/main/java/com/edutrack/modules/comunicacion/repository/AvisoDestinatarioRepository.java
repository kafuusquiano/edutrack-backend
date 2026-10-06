package com.edutrack.modules.comunicacion.repository;

import com.edutrack.modules.comunicacion.entity.AvisoDestinatario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AvisoDestinatarioRepository extends JpaRepository<AvisoDestinatario, Long> {

    List<AvisoDestinatario> findByUsuarioIdOrderByAvisoCreadoEnDesc(Long usuarioId);

    List<AvisoDestinatario> findByAvisoFechaLimiteAndCompletadoEnIsNullAndAvisoRequiereAccionTrue(java.time.LocalDate fecha);

    Optional<AvisoDestinatario> findByAvisoIdAndUsuarioId(Long avisoId, Long usuarioId);

    List<AvisoDestinatario> findByAvisoIdOrderByUsuarioNombre(Long avisoId);

    boolean existsByAvisoIdAndUsuarioId(Long avisoId, Long usuarioId);

    long countByUsuarioIdAndLeidoEnIsNull(Long usuarioId);

    /** [avisoId, total, leídos, completados] de varios avisos en una sola consulta. */
    @Query("""
            select d.aviso.id, count(d), count(d.leidoEn), count(d.completadoEn)
            from AvisoDestinatario d where d.aviso.id in :avisoIds group by d.aviso.id""")
    List<Object[]> estadisticas(Collection<Long> avisoIds);
}
