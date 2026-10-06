package com.edutrack.modules.reporte.service;
// Indicadores para la coordinación: estudiantes en riesgo (con motivo), resumen por carrera y por empresa
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.evaluacion.repository.EvaluacionRepository;
import com.edutrack.modules.horas.entity.EstadoHoras;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.seguimiento.entity.PlanPractica;
import com.edutrack.modules.seguimiento.repository.InformeSemanalRepository;
import com.edutrack.modules.seguimiento.repository.PlanPracticaRepository;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnaliticaPracticas {

    /** Por debajo de este porcentaje de las horas esperadas a la fecha, la práctica está atrasada. */
    private static final double UMBRAL_ATRASO = 0.7;
    private static final int DIAS_GRACIA = 14;

    private final SolicitudRepository      solicitudRepository;
    private final RegistroHorasRepository  horasRepository;
    private final EvaluacionRepository     evaluacionRepository;
    private final PlanPracticaRepository   planRepository;
    private final InformeSemanalRepository informeRepository;
    private final UsuarioRepository        usuarioRepository;
    private final InstitucionService       institucionService;

    /**
     * Prácticas aprobadas o en curso con algún problema, cada una con sus motivos. Nivel ALTO con 2 o más motivos.
     * Campos id/nombre/email/horasAcumuladas/horasRequeridas se mantienen por compatibilidad con el frontend.
     */
    public List<Map<String, Object>> enRiesgo() {
        LocalDate hoy = LocalDate.now();
        Map<Long, Integer> sinRevisar = new HashMap<>();
        for (RegistroHoras r : horasRepository.findByEstadoAndCreadoEnBefore(EstadoHoras.PENDIENTE, LocalDateTime.now().minusDays(7))) {
            sinRevisar.merge(r.getSolicitud().getId(), r.getHoras(), Integer::sum);
        }
        List<Map<String, Object>> resultado = new ArrayList<>();
        for (Solicitud s : solicitudRepository.findAll()) {
            if (s.getEstado() != EstadoSolicitud.EN_CURSO && s.getEstado() != EstadoSolicitud.APROBADA) continue;
            int requeridas = institucionService.getHorasRequeridas(s.getInstitucionId());
            int aprobadas = horasRepository.sumHorasAprobadas(s.getId());
            List<String> motivos = new ArrayList<>();

            long totalDias = Math.max(1, ChronoUnit.DAYS.between(s.getFechaInicio(), s.getFechaFin()));
            long transcurridos = ChronoUnit.DAYS.between(s.getFechaInicio(), hoy.isAfter(s.getFechaFin()) ? s.getFechaFin() : hoy);
            if (transcurridos >= DIAS_GRACIA) {
                long esperadas = Math.round((double) requeridas * transcurridos / totalDias);
                if (aprobadas < esperadas * UMBRAL_ATRASO) {
                    motivos.add("Horas atrasadas: " + aprobadas + " aprobadas de unas " + esperadas + " esperadas a la fecha");
                }
            }
            if (!s.getFechaFin().isAfter(hoy.plusDays(14)) && aprobadas < requeridas) {
                motivos.add("Termina el " + s.getFechaFin() + " y le faltan " + (requeridas - aprobadas) + " horas");
            }
            if (sinRevisar.containsKey(s.getId())) {
                motivos.add(sinRevisar.get(s.getId()) + " horas sin revisar desde hace más de una semana");
            }
            if (s.getEstado() == EstadoSolicitud.EN_CURSO && transcurridos >= 21) {
                boolean planAprobado = planRepository.findBySolicitudId(s.getId())
                        .map(p -> p.getEstado() == PlanPractica.Estado.APROBADO).orElse(false);
                if (!planAprobado) motivos.add("Sin plan de prácticas aprobado");
                long semanas = transcurridos / 7;
                long informes = informeRepository.countBySolicitudId(s.getId());
                if (semanas >= 3 && informes < semanas - 2) motivos.add("Faltan informes semanales (" + informes + " de " + semanas + ")");
            }
            if (motivos.isEmpty()) continue;

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("id", s.getEstudiante().getId());
            fila.put("solicitudId", s.getId());
            fila.put("nombre", s.getEstudiante().getNombre());
            fila.put("email", s.getEstudiante().getEmail());
            fila.put("carrera", s.getEstudiante().getCarrera());
            fila.put("empresa", s.getEmpresa().getNombre());
            fila.put("fechaFin", s.getFechaFin());
            fila.put("horasAcumuladas", aprobadas);
            fila.put("horasRequeridas", requeridas);
            fila.put("motivos", motivos);
            fila.put("nivel", motivos.size() >= 2 ? "ALTO" : "MEDIO");
            resultado.add(fila);
        }
        resultado.sort(Comparator.comparing((Map<String, Object> m) -> ((List<?>) m.get("motivos")).size()).reversed());
        return resultado;
    }

    /** Por carrera: estudiantes, prácticas y desempeño. */
    public List<Map<String, Object>> porCarrera() {
        Map<String, List<Usuario>> estudiantes = usuarioRepository.findByRolAndActivoTrueOrderByNombre(Rol.ESTUDIANTE).stream()
                .collect(Collectors.groupingBy(u -> Optional.ofNullable(u.getCarrera()).orElse("Sin carrera")));
        Map<String, List<Solicitud>> practicas = solicitudRepository.findAll().stream()
                .collect(Collectors.groupingBy(s -> Optional.ofNullable(s.getEstudiante().getCarrera()).orElse("Sin carrera")));
        Set<String> carreras = new TreeSet<>(estudiantes.keySet());
        carreras.addAll(practicas.keySet());

        List<Map<String, Object>> filas = new ArrayList<>();
        for (String carrera : carreras) {
            List<Solicitud> lista = practicas.getOrDefault(carrera, List.of());
            List<Solicitud> finalizadas = lista.stream().filter(s -> s.getEstado() == EstadoSolicitud.FINALIZADA).toList();
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("carrera", carrera);
            f.put("estudiantes", estudiantes.getOrDefault(carrera, List.of()).size());
            f.put("practicas", lista.size());
            f.put("enCurso", lista.stream().filter(s -> s.getEstado() == EstadoSolicitud.EN_CURSO).count());
            f.put("finalizadas", finalizadas.size());
            f.put("horasPromedioFinalizadas", promedio(finalizadas.stream().map(s -> (double) horasRepository.sumHorasAprobadas(s.getId())).toList()));
            f.put("evaluacionPromedio", promedio(evaluaciones(lista, TipoEvaluacion.EMPRESA_A_ESTUDIANTE).stream()
                    .map(Evaluacion::getPuntajePromedio).toList()));
            filas.add(f);
        }
        return filas;
    }

    /** Por empresa: practicantes, evaluaciones en ambos sentidos y NPS de los estudiantes. */
    public List<Map<String, Object>> porEmpresa() {
        Map<Long, List<Solicitud>> porEmpresa = solicitudRepository.findAll().stream()
                .collect(Collectors.groupingBy(s -> s.getEmpresa().getId()));
        List<Map<String, Object>> filas = new ArrayList<>();
        for (List<Solicitud> lista : porEmpresa.values()) {
            List<Evaluacion> deEstudiantes = evaluaciones(lista, TipoEvaluacion.ESTUDIANTE_A_EMPRESA);
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("empresa", lista.get(0).getEmpresa().getNombre());
            f.put("sector", lista.get(0).getEmpresa().getSector());
            f.put("practicantes", lista.size());
            f.put("enCurso", lista.stream().filter(s -> s.getEstado() == EstadoSolicitud.EN_CURSO).count());
            f.put("finalizadas", lista.stream().filter(s -> s.getEstado() == EstadoSolicitud.FINALIZADA).count());
            f.put("evaluacionAPracticantes", promedio(evaluaciones(lista, TipoEvaluacion.EMPRESA_A_ESTUDIANTE).stream()
                    .map(Evaluacion::getPuntajePromedio).toList()));
            f.put("satisfaccionEstudiantes", promedio(deEstudiantes.stream().map(Evaluacion::getPuntajePromedio).toList()));
            List<Integer> recomendaciones = deEstudiantes.stream().map(Evaluacion::getRecomendaria).filter(Objects::nonNull).toList();
            f.put("respuestasEncuesta", recomendaciones.size());
            f.put("nps", nps(recomendaciones));
            filas.add(f);
        }
        filas.sort(Comparator.comparing((Map<String, Object> m) -> (Integer) m.get("practicantes")).reversed());
        return filas;
    }

    private List<Evaluacion> evaluaciones(List<Solicitud> practicas, TipoEvaluacion tipo) {
        return practicas.stream().map(s -> evaluacionRepository.findBySolicitudIdAndTipo(s.getId(), tipo))
                .flatMap(Optional::stream).toList();
    }

    /** NPS: % de promotores (9-10) menos % de detractores (0-6). null sin respuestas. */
    static Integer nps(List<Integer> notas) {
        if (notas.isEmpty()) return null;
        long promotores = notas.stream().filter(n -> n >= 9).count();
        long detractores = notas.stream().filter(n -> n <= 6).count();
        return (int) Math.round(100.0 * (promotores - detractores) / notas.size());
    }

    private static Double promedio(List<Double> valores) {
        return valores.isEmpty() ? null
                : Math.round(valores.stream().mapToDouble(Double::doubleValue).average().orElse(0) * 100) / 100.0;
    }
}
