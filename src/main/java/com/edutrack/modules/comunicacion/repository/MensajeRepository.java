package com.edutrack.modules.comunicacion.repository;

import com.edutrack.modules.comunicacion.entity.Mensaje;
import com.edutrack.modules.comunicacion.entity.TipoMensaje;
import com.edutrack.modules.documento.entity.TipoDocumento;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface MensajeRepository extends JpaRepository<Mensaje, Long> {

    List<Mensaje> findByAutorIdOrderByIdAsc(Long autorId);

    /** Página de mensajes anteriores a un id (el chat carga hacia atrás), del más nuevo al más viejo. */
    List<Mensaje> findByConversacionIdAndIdLessThanOrderByIdDesc(Long conversacionId, Long antesDe, Pageable pagina);

    List<Mensaje> findByConversacionIdAndIdGreaterThanOrderByIdAsc(Long conversacionId, Long despuesDe);

    /** Último mensaje de cada conversación (para la lista de chats). */
    @Query("""
            select m from Mensaje m where m.id in (
              select max(m2.id) from Mensaje m2 where m2.conversacion.id in :conversacionIds group by m2.conversacion.id)""")
    List<Mensaje> ultimos(Collection<Long> conversacionIds);

    /** [conversacionId, no leídos] para un usuario: mensajes de otros posteriores a lo que leyó. */
    @Query("""
            select m.conversacion.id, count(m) from Mensaje m
            left join ConversacionLectura l on l.conversacion = m.conversacion and l.usuario.id = :usuarioId
            where m.conversacion.id in :conversacionIds
              and (m.autor is null or m.autor.id <> :usuarioId)
              and m.id > coalesce(l.ultimoLeidoId, 0)
            group by m.conversacion.id""")
    List<Object[]> noLeidos(Collection<Long> conversacionIds, Long usuarioId);

    /** Solicitudes de documento de la conversación todavía sin entregar. */
    List<Mensaje> findByConversacionSolicitudIdAndTipoAndDocumentoIsNullAndEliminadoEnIsNull(
            Long solicitudId, TipoMensaje tipo);

    boolean existsByConversacionIdAndTipoAndTipoDocumentoAndDocumentoIsNullAndEliminadoEnIsNull(
            Long conversacionId, TipoMensaje tipo, TipoDocumento tipoDocumento);

    /** Mensajes de otros no leídos ni avisados por correo, en una ventana de tiempo (resumen por correo). */
    @Query("""
            select count(m), max(m.id) from Mensaje m
            where m.conversacion.id = :conversacionId and m.id > :desdeId
              and (m.autor is null or m.autor.id <> :usuarioId) and m.eliminadoEn is null
              and m.creadoEn < :hasta""")
    List<Object[]> pendientesDeCorreo(Long conversacionId, Long usuarioId, Long desdeId, LocalDateTime hasta);
}
