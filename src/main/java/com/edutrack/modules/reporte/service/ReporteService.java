package com.edutrack.modules.reporte.service;
// Lógica de agregación de datos y exportación Excel (Apache POI)
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.reporte.dto.ReporteDTO;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReporteService {

    private final SolicitudRepository solicitudRepository;
    private final ConvenioRepository convenioRepository;
    private final RegistroHorasRepository horasRepository;

    public ReporteDTO getKPIs() {
        List<Solicitud> todas = solicitudRepository.findAll();
        return ReporteDTO.builder()
                .total((long) todas.size())
                .pendientes(solicitudRepository.countByEstado(EstadoSolicitud.PENDIENTE))
                .aprobadas(solicitudRepository.countByEstado(EstadoSolicitud.APROBADA))
                .enCurso(solicitudRepository.countByEstado(EstadoSolicitud.EN_CURSO))
                .finalizadas(solicitudRepository.countByEstado(EstadoSolicitud.FINALIZADA))
                .rechazadas(solicitudRepository.countByEstado(EstadoSolicitud.RECHAZADA))
                .convenios((long) convenioRepository.findAll().size())
                .porVencer((long) convenioRepository.findConveniosPorVencer(
                        LocalDate.now(), LocalDate.now().plusDays(30)).size())
                .build();
    }

    public List<Map<String, Object>> getEstudiantesRiesgo() {
        return solicitudRepository.findByEstado(EstadoSolicitud.EN_CURSO).stream()
                .map(s -> {
                    Integer horas = horasRepository.sumHorasBySolicitudId(s.getId());
                    int requeridas = 480;
                    return Map.<String, Object>of(
                            "id",               s.getEstudiante().getId(),
                            "nombre",           s.getEstudiante().getNombre(),
                            "email",            s.getEstudiante().getEmail(),
                            "horasAcumuladas",  horas,
                            "horasRequeridas",  requeridas
                    );
                })
                .filter(m -> (Integer) m.get("horasAcumuladas") < 240)
                .collect(Collectors.toList());
    }
}