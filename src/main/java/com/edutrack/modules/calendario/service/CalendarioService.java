package com.edutrack.modules.calendario.service;
// Calendario por rol: fechas límite de avisos, inicio y fin de prácticas, informes, convenios y ofertas
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.modules.comunicacion.repository.AvisoDestinatarioRepository;
import com.edutrack.modules.comunicacion.repository.AvisoRepository;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.oferta.entity.OfertaPractica;
import com.edutrack.modules.oferta.repository.OfertaPracticaRepository;
import com.edutrack.modules.seguimiento.repository.InformeSemanalRepository;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CalendarioService {

    private static final int MAX_DIAS = 120;
    private static final Set<EstadoSolicitud> VIGENTES =
            EnumSet.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO);

    public record Evento(LocalDate fecha, String tipo, String titulo, String detalle, String enlace) {}

    private final SolicitudRepository         solicitudRepository;
    private final AvisoDestinatarioRepository destinatarioRepository;
    private final AvisoRepository             avisoRepository;
    private final ConvenioRepository          convenioRepository;
    private final OfertaPracticaRepository    ofertaRepository;
    private final InformeSemanalRepository    informeRepository;
    private final ControlAcceso               controlAcceso;

    public List<Evento> eventos(LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde)) throw new BadRequestException("Rango de fechas no válido");
        if (ChronoUnit.DAYS.between(desde, hasta) > MAX_DIAS) throw new BadRequestException("Consulta como máximo " + MAX_DIAS + " días");
        Usuario yo = controlAcceso.actual();
        List<Evento> eventos = new ArrayList<>();
        switch (yo.getRol()) {
            case ESTUDIANTE -> deEstudiante(yo, eventos);
            case EMPRESA, SUPERVISOR_EMPRESA -> deEmpresa(yo, eventos);
            case COORDINADOR, ADMIN_INSTITUCION -> deCoordinacion(yo, eventos);
            case PLATAFORMA -> { }
        }
        return eventos.stream()
                .filter(e -> !e.fecha().isBefore(desde) && !e.fecha().isAfter(hasta))
                .sorted(Comparator.comparing(Evento::fecha).thenComparing(Evento::tipo))
                .toList();
    }

    private void deEstudiante(Usuario yo, List<Evento> eventos) {
        for (Solicitud s : solicitudRepository.findByEstudianteId(yo.getId())) {
            if (!VIGENTES.contains(s.getEstado())) continue;
            practica(s, s.getEmpresa().getNombre(), eventos);
            if (s.getEstado() == EstadoSolicitud.EN_CURSO) informesPendientes(s, eventos);
        }
        destinatarioRepository.findByUsuarioIdOrderByAvisoCreadoEnDesc(yo.getId()).stream()
                .filter(d -> d.getAviso().getFechaLimite() != null && d.getCompletadoEn() == null)
                .forEach(d -> eventos.add(new Evento(d.getAviso().getFechaLimite(), "AVISO", d.getAviso().getTitulo(),
                        "Fecha límite · " + d.getAviso().getAutor().getNombre(), "avisos?aviso=" + d.getAviso().getId())));
        ofertaRepository.findByEstadoAndCierrePostulacionGreaterThanEqualOrderByCreadoEnDesc(OfertaPractica.Estado.ABIERTA, LocalDate.now())
                .stream().filter(o -> o.getCarreras() == null || (yo.getCarrera() != null
                        && Arrays.stream(o.getCarreras().split("\\|")).anyMatch(c -> c.equalsIgnoreCase(yo.getCarrera()))))
                .forEach(o -> eventos.add(new Evento(o.getCierrePostulacion(), "OFERTA", "Cierra la oferta: " + o.getTitulo(),
                        o.getEmpresa().getNombre(), "ofertas?oferta=" + o.getId())));
    }

    private void deEmpresa(Usuario yo, List<Evento> eventos) {
        List<Solicitud> practicas = yo.getRol() == Rol.SUPERVISOR_EMPRESA
                ? solicitudRepository.findBySupervisorId(yo.getId())
                : yo.getEmpresa() == null ? List.of() : solicitudRepository.findByEmpresaId(yo.getEmpresa().getId());
        practicas.stream().filter(s -> VIGENTES.contains(s.getEstado()) && s.getEstado() != EstadoSolicitud.PENDIENTE)
                .forEach(s -> practica(s, s.getEstudiante().getNombre(), eventos));
        if (yo.getRol() == Rol.EMPRESA && yo.getEmpresa() != null) {
            convenioRepository.findByEmpresaId(yo.getEmpresa().getId()).stream().filter(c -> Boolean.TRUE.equals(c.getActivo()))
                    .forEach(c -> eventos.add(new Evento(c.getFechaFin(), "CONVENIO", "Vence el convenio con la institución",
                            c.getDescripcion(), null)));
            ofertaRepository.findByEmpresaIdOrderByCreadoEnDesc(yo.getEmpresa().getId()).stream()
                    .filter(o -> o.getEstado() == OfertaPractica.Estado.ABIERTA)
                    .forEach(o -> eventos.add(new Evento(o.getCierrePostulacion(), "OFERTA", "Cierra tu oferta: " + o.getTitulo(),
                            null, "ofertas?oferta=" + o.getId())));
        }
    }

    private void deCoordinacion(Usuario yo, List<Evento> eventos) {
        solicitudRepository.findAll().stream()
                .filter(s -> s.getEstado() == EstadoSolicitud.EN_CURSO || s.getEstado() == EstadoSolicitud.APROBADA)
                .forEach(s -> eventos.add(new Evento(s.getFechaFin(), "PRACTICA_FIN", "Termina la práctica de " + s.getEstudiante().getNombre(),
                        s.getEmpresa().getNombre(), "practicas?solicitud=" + s.getId())));
        convenioRepository.findAll().stream().filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .forEach(c -> eventos.add(new Evento(c.getFechaFin(), "CONVENIO", "Vence el convenio con " + c.getEmpresa().getNombre(),
                        c.getDescripcion(), null)));
        avisoRepository.findByAutorIdOrderByCreadoEnDesc(yo.getId()).stream().filter(a -> a.getFechaLimite() != null)
                .forEach(a -> eventos.add(new Evento(a.getFechaLimite(), "AVISO", a.getTitulo(), "Fecha límite de tu aviso · "
                        + a.getAlcanceDetalle(), "avisos")));
    }

    private void practica(Solicitud s, String con, List<Evento> eventos) {
        eventos.add(new Evento(s.getFechaInicio(), "PRACTICA_INICIO", "Inicio de la práctica", con, "practicas?solicitud=" + s.getId()));
        eventos.add(new Evento(s.getFechaFin(), "PRACTICA_FIN", "Fin de la práctica", con, "practicas?solicitud=" + s.getId()));
    }

    /** Los viernes de las semanas ya transcurridas sin informe, y el de esta semana. */
    private void informesPendientes(Solicitud s, List<Evento> eventos) {
        LocalDate lunes = s.getFechaInicio().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate limite = s.getFechaFin().isBefore(LocalDate.now().plusDays(7)) ? s.getFechaFin() : LocalDate.now().plusDays(7);
        Set<LocalDate> informadas = new HashSet<>();
        informeRepository.findBySolicitudIdOrderBySemanaInicioDesc(s.getId()).forEach(i -> informadas.add(i.getSemanaInicio()));
        for (LocalDate semana = lunes; !semana.isAfter(limite); semana = semana.plusWeeks(1)) {
            if (!informadas.contains(semana)) {
                eventos.add(new Evento(semana.plusDays(4), "INFORME", "Informe semanal pendiente",
                        "Semana del " + semana, "practicas?solicitud=" + s.getId() + "&pestana=bitacora"));
            }
        }
    }
}
