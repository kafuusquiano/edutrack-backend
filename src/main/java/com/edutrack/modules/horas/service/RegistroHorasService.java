package com.edutrack.modules.horas.service;
// Lógica: acumula horas y dispara alerta al llegar al mínimo
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class RegistroHorasService {

    private final RegistroHorasRepository horasRepository;
    private final SolicitudRepository     solicitudRepository;
    private final NotificacionService     notificacionService;
    private final InstitucionService      institucionService;

    public List<RegistroHoras> getBySolicitud(Long solicitudId) {
        return horasRepository.findBySolicitudId(solicitudId);
    }

    public Map<String, Integer> getTotalHoras(Long solicitudId) {
        Integer total = horasRepository.sumHorasBySolicitudId(solicitudId);
        return Map.of("total", total);
    }

    public RegistroHoras registrar(RegistroHorasDTO dto) {
        Solicitud solicitud = solicitudRepository.findById(dto.getSolicitudId())
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));

        if (solicitud.getEstado() != EstadoSolicitud.EN_CURSO &&
            solicitud.getEstado() != EstadoSolicitud.APROBADA) {
            throw new BadRequestException("Solo puedes registrar horas en una práctica activa");
        }

        if (dto.getHoras() < 1 || dto.getHoras() > 24) {
            throw new BadRequestException("Las horas deben estar entre 1 y 24");
        }

        RegistroHoras registro = RegistroHoras.builder()
                .solicitud(solicitud)
                .fecha(dto.getFecha())
                .horas(dto.getHoras())
                .descripcion(dto.getDescripcion())
                .build();

        RegistroHoras saved = horasRepository.save(registro);

        // Verificar si alcanzó el mínimo de horas de su institución
        int horasMinimas = institucionService.getHorasRequeridas(solicitud.getInstitucionId());
        Integer totalAcumulado = horasRepository.sumHorasBySolicitudId(dto.getSolicitudId());
        if (totalAcumulado >= horasMinimas
                && solicitud.getEstado() != EstadoSolicitud.FINALIZADA) {

            // ── Finalizar la práctica automáticamente ──
            solicitud.setEstado(EstadoSolicitud.FINALIZADA);
            solicitudRepository.save(solicitud);

            log.info("Solicitud {} finalizada automáticamente: {} completó las {} horas mínimas",
                    solicitud.getId(),
                    solicitud.getEstudiante().getNombre(),
                    horasMinimas);

            notificacionService.notificarHorasCompletas(
                    solicitud.getEstudiante().getEmail(),
                    solicitud.getEstudiante().getNombre(),
                    solicitud.getEstudiante().getId()
            );
        }

        return saved;
    }

    public void eliminar(Long id) {
        if (!horasRepository.existsById(id)) {
            throw new ResourceNotFoundException("Registro no encontrado");
        }
        horasRepository.deleteById(id);
    }
}