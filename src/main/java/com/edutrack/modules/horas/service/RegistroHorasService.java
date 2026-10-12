package com.edutrack.modules.horas.service;
// Registro de horas del estudiante y su validación por la empresa, el supervisor o la coordinación
import com.edutrack.shared.exception.BadRequestException;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.shared.exception.UnauthorizedException;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.dto.RegistroHorasResponseDTO;
import com.edutrack.modules.horas.dto.RevisionHorasDTO;
import com.edutrack.modules.horas.entity.EstadoHoras;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RegistroHorasService {

    /** Máximo de horas por día sumando todos los registros (una jornada de prácticas razonable). */
    public static final int MAX_HORAS_DIA = 12;
    private static final Set<EstadoSolicitud> ACTIVAS = EnumSet.of(EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO);

    private final RegistroHorasRepository horasRepository;
    private final SolicitudApi     solicitudApi;
    private final UsuarioApi       usuarioApi;
    private final NotificacionService     notificacionService;
    private final InstitucionService      institucionService;
    private final ControlAcceso           controlAcceso;

    // ─── Consulta ────────────────────────────────────────────────────────────

    public List<RegistroHorasResponseDTO> getBySolicitud(Long solicitudId) {
        controlAcceso.verificarLectura(getSolicitud(solicitudId));
        return horasRepository.findBySolicitudIdOrderByFechaDescIdDesc(solicitudId).stream()
                .map(RegistroHorasResponseDTO::de).toList();
    }

    /** total = aprobadas (las que cuentan); además el desglose y las horas que exige la institución. */
    public Map<String, Integer> getTotalHoras(Long solicitudId) {
        Solicitud s = getSolicitud(solicitudId);
        controlAcceso.verificarLectura(s);
        Map<EstadoHoras, Integer> porEstado = new EnumMap<>(EstadoHoras.class);
        for (Object[] fila : horasRepository.sumPorEstado(solicitudId)) {
            porEstado.put((EstadoHoras) fila[0], ((Number) fila[1]).intValue());
        }
        int aprobadas = porEstado.getOrDefault(EstadoHoras.APROBADO, 0);
        return Map.of(
                "total",      aprobadas,
                "aprobadas",  aprobadas,
                "pendientes", porEstado.getOrDefault(EstadoHoras.PENDIENTE, 0),
                "rechazadas", porEstado.getOrDefault(EstadoHoras.RECHAZADO, 0),
                "requeridas", institucionService.getHorasRequeridas(s.getInstitucionId()));
    }

    /** Bandeja de quien revisa: horas pendientes de sus prácticas (empresa, supervisor o coordinación). */
    public List<RegistroHorasResponseDTO> pendientesDeRevision() {
        List<Long> ids = practicasQueReviso(controlAcceso.actual()).stream().map(Solicitud::getId).toList();
        if (ids.isEmpty()) return List.of();
        return horasRepository.findBySolicitudIdInAndEstadoOrderByFechaAsc(ids, EstadoHoras.PENDIENTE).stream()
                .map(RegistroHorasResponseDTO::conEstudiante).toList();
    }

    // ─── Estudiante ──────────────────────────────────────────────────────────

    @Transactional
    public RegistroHorasResponseDTO registrar(RegistroHorasDTO dto) {
        Solicitud solicitud = getSolicitud(dto.getSolicitudId());
        controlAcceso.verificarEstudianteDe(solicitud);
        validar(solicitud, dto, 0L);

        RegistroHoras saved = horasRepository.save(RegistroHoras.builder()
                .solicitud(solicitud)
                .fecha(dto.getFecha())
                .horas(dto.getHoras())
                .descripcion(limpiar(dto.getDescripcion()))
                .estado(EstadoHoras.PENDIENTE)
                .build());
        avisarRevisores(solicitud);
        return RegistroHorasResponseDTO.de(saved);
    }

    /** Corregir un registro pendiente o rechazado: vuelve a quedar pendiente de revisión. */
    @Transactional
    public RegistroHorasResponseDTO editar(Long id, RegistroHorasDTO dto) {
        RegistroHoras registro = getRegistro(id);
        controlAcceso.verificarEstudianteDe(registro.getSolicitud());
        if (registro.getEstado() == EstadoHoras.APROBADO) {
            throw new BadRequestException("Las horas ya aprobadas no se pueden modificar");
        }
        dto.setSolicitudId(registro.getSolicitud().getId());
        validar(registro.getSolicitud(), dto, registro.getId());

        registro.setFecha(dto.getFecha());
        registro.setHoras(dto.getHoras());
        registro.setDescripcion(limpiar(dto.getDescripcion()));
        registro.setEstado(EstadoHoras.PENDIENTE);
        registro.setRevisadoPor(null);
        registro.setRevisadoEn(null);
        registro.setComentarioRevision(null);
        avisarRevisores(registro.getSolicitud());
        return RegistroHorasResponseDTO.de(horasRepository.save(registro));
    }

    public void eliminar(Long id) {
        RegistroHoras registro = getRegistro(id);
        controlAcceso.verificarEstudianteDe(registro.getSolicitud());
        if (registro.getEstado() == EstadoHoras.APROBADO) {
            throw new BadRequestException("Las horas ya aprobadas no se pueden eliminar");
        }
        horasRepository.delete(registro);
    }

    // ─── Revisión ────────────────────────────────────────────────────────────

    /**
     * Aprueba o rechaza uno o varios registros. Pueden revisar: la empresa de la práctica,
     * el supervisor asignado y la coordinación (respaldo si la empresa no responde).
     */
    @Transactional
    public List<RegistroHorasResponseDTO> revisar(RevisionHorasDTO dto) {
        if (dto.getEstado() == EstadoHoras.PENDIENTE) throw new BadRequestException("Elige aprobar o rechazar");
        String comentario = limpiar(dto.getComentario());
        if (dto.getEstado() == EstadoHoras.RECHAZADO && comentario == null) {
            throw new BadRequestException("Indica el motivo del rechazo para que el estudiante pueda corregirlo");
        }
        Usuario yo = controlAcceso.actual();
        List<RegistroHoras> registros = horasRepository.findAllById(new LinkedHashSet<>(dto.getIds()));
        if (registros.size() != new HashSet<>(dto.getIds()).size()) {
            throw new ResourceNotFoundException("Alguno de los registros no existe");
        }
        for (RegistroHoras r : registros) {
            if (!puedeRevisar(yo, r.getSolicitud())) throw new UnauthorizedException("No puedes revisar las horas de esta práctica");
            if (r.getEstado() != EstadoHoras.PENDIENTE) {
                throw new BadRequestException("El registro del " + r.getFecha() + " ya fue revisado");
            }
        }

        LocalDateTime ahora = LocalDateTime.now();
        registros.forEach(r -> {
            r.setEstado(dto.getEstado());
            r.setRevisadoPor(yo);
            r.setRevisadoEn(ahora);
            r.setComentarioRevision(comentario);
        });
        horasRepository.saveAll(registros);

        // Una notificación por práctica, no una por registro
        registros.stream().collect(Collectors.groupingBy(RegistroHoras::getSolicitud, LinkedHashMap::new, Collectors.toList()))
                .forEach((solicitud, lista) -> notificarRevision(solicitud, lista, dto.getEstado(), comentario));
        return registros.stream().map(RegistroHorasResponseDTO::de).toList();
    }

    // ─── Reglas ──────────────────────────────────────────────────────────────

    private void validar(Solicitud solicitud, RegistroHorasDTO dto, Long excluirId) {
        if (!ACTIVAS.contains(solicitud.getEstado())) {
            throw new BadRequestException("Solo puedes registrar horas en una práctica activa");
        }
        LocalDate fecha = dto.getFecha();
        if (fecha.isAfter(LocalDate.now())) throw new BadRequestException("No puedes registrar horas de días que aún no pasan");
        if (fecha.isBefore(solicitud.getFechaInicio())) {
            throw new BadRequestException("La fecha es anterior al inicio de la práctica (" + solicitud.getFechaInicio() + ")");
        }
        if (fecha.isAfter(solicitud.getFechaFin())) {
            throw new BadRequestException("La fecha es posterior al fin de la práctica (" + solicitud.getFechaFin() + ")");
        }
        if (dto.getHoras() < 1 || dto.getHoras() > MAX_HORAS_DIA) {
            throw new BadRequestException("Las horas deben estar entre 1 y " + MAX_HORAS_DIA);
        }
        int delDia = horasRepository.sumDelDia(solicitud.getId(), fecha, excluirId);
        if (delDia + dto.getHoras() > MAX_HORAS_DIA) {
            throw new BadRequestException("Ese día ya tiene " + delDia + " horas registradas: el máximo es "
                    + MAX_HORAS_DIA + " por día");
        }
        if (dto.getDescripcion() != null && dto.getDescripcion().length() > 255) {
            throw new BadRequestException("La descripción no puede superar 255 caracteres");
        }
    }

    private boolean puedeRevisar(Usuario u, Solicitud s) {
        if (u.getRol() == null) return false;
        return switch (u.getRol()) {
            case COORDINADOR, ADMIN_INSTITUCION -> true;
            case EMPRESA -> u.getEmpresa() != null && u.getEmpresa().getId().equals(s.getEmpresa().getId());
            case SUPERVISOR_EMPRESA -> s.getSupervisor() != null && s.getSupervisor().getId().equals(u.getId());
            case ESTUDIANTE, PLATAFORMA -> false;
        };
    }

    private List<Solicitud> practicasQueReviso(Usuario u) {
        return switch (u.getRol()) {
            case COORDINADOR, ADMIN_INSTITUCION -> solicitudApi.findAll();
            case EMPRESA -> u.getEmpresa() == null ? List.of() : solicitudApi.findByEmpresaId(u.getEmpresa().getId());
            case SUPERVISOR_EMPRESA -> solicitudApi.findBySupervisorId(u.getId());
            case ESTUDIANTE, PLATAFORMA -> throw new UnauthorizedException("Solo la empresa, el supervisor o la coordinación revisan horas");
        };
    }

    /** Quienes revisan en primer lugar: el supervisor asignado o, si no hay, los administradores de la empresa. */
    public List<Usuario> revisoresDe(Solicitud s) {
        if (s.getSupervisor() != null && Boolean.TRUE.equals(s.getSupervisor().getActivo())) return List.of(s.getSupervisor());
        return usuarioApi.findByEmpresaIdAndRol(s.getEmpresa().getId(), Rol.EMPRESA).stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).toList();
    }

    // Avisa una sola vez mientras la notificación anterior siga sin leer (no una por cada registro)
    private void avisarRevisores(Solicitud s) {
        String enlace = "horas?solicitud=" + s.getId();
        for (Usuario revisor : revisoresDe(s)) {
            notificacionService.guardarSiNoPendiente(revisor.getId(), "Horas por revisar",
                    s.getEstudiante().getNombre() + " registró horas de práctica que esperan tu aprobación", "INFO", enlace);
        }
    }

    private void notificarRevision(Solicitud s, List<RegistroHoras> lista, EstadoHoras estado, String comentario) {
        int horas = lista.stream().mapToInt(RegistroHoras::getHoras).sum();
        String enlace = "horas?solicitud=" + s.getId();
        if (estado == EstadoHoras.APROBADO) {
            notificacionService.guardar(s.getEstudiante().getId(), "Horas aprobadas",
                    "Se aprobaron " + horas + " horas de tu práctica en " + s.getEmpresa().getNombre(), "EXITO", enlace);
            avisarSiCompleta(s);
        } else {
            notificacionService.guardar(s.getEstudiante().getId(), "Horas rechazadas",
                    "Se rechazaron " + horas + " horas: " + comentario, "ALERTA", enlace);
        }
    }

    /** Al completar las horas aprobadas: la empresa ya puede finalizar la práctica (ya no se finaliza sola). */
    private void avisarSiCompleta(Solicitud s) {
        int requeridas = institucionService.getHorasRequeridas(s.getInstitucionId());
        int aprobadas = horasRepository.sumHorasAprobadas(s.getId());
        if (aprobadas < requeridas || s.getEstado() != EstadoSolicitud.EN_CURSO) return;
        log.info("Práctica {}: horas requeridas completas ({} de {})", s.getId(), aprobadas, requeridas);
        notificacionService.notificarHorasCompletas(s.getEstudiante().getEmail(), s.getEstudiante().getNombre(), s.getEstudiante().getId());
        notificacionService.notificarPracticaLista(s, aprobadas, requeridas, encargadosDe(s),
                usuarioApi.findByInstitucionIdAndRolInAndActivoTrue(s.getInstitucionId(), List.of(Rol.COORDINADOR, Rol.ADMIN_INSTITUCION)));
    }

    /** Quienes pueden finalizar la práctica: el supervisor asignado y los administradores de la empresa (activos). */
    public List<Usuario> encargadosDe(Solicitud s) {
        List<Usuario> lista = new java.util.ArrayList<>(usuarioApi.findByEmpresaIdAndRol(s.getEmpresa().getId(), Rol.EMPRESA).stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).toList());
        if (s.getSupervisor() != null && Boolean.TRUE.equals(s.getSupervisor().getActivo())) lista.add(0, s.getSupervisor());
        return lista;
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private Solicitud getSolicitud(Long solicitudId) {
        return solicitudApi.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
    }

    private RegistroHoras getRegistro(Long id) {
        return horasRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Registro no encontrado"));
    }
}
