package com.edutrack.modules.solicitud.service;

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import com.edutrack.modules.horas.repository.RegistroHorasRepository; // ← AÑADIR
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.dto.SolicitudDTO;
import com.edutrack.modules.solicitud.dto.SolicitudRequestDTO;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SolicitudService {

    private final SolicitudRepository solicitudRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final ConvenioRepository convenioRepository;
    private final NotificacionService notificacionService;
    private final RegistroHorasRepository registroHorasRepository; // ← AÑADIR

    public List<SolicitudDTO> getAll() {
        return solicitudRepository.findAll().stream().map(this::toDTO).collect(Collectors.toList());
    }

    public List<SolicitudDTO> getMisSolicitudes(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return solicitudRepository.findByEstudianteId(u.getId())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    public List<SolicitudDTO> getByEmpresa(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        var empresa = empresaRepository.findByUsuarioId(u.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada"));
        return solicitudRepository.findByEmpresaId(empresa.getId())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    public SolicitudDTO create(SolicitudRequestDTO dto, String email) {
        Usuario estudiante = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        var convenio = convenioRepository.findById(dto.getConvenioId())
                .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
        Solicitud solicitud = Solicitud.builder()
                .estudiante(estudiante)
                .empresa(convenio.getEmpresa())
                .convenio(convenio)
                .fechaInicio(dto.getFechaInicio())
                .fechaFin(dto.getFechaFin())
                .descripcion(dto.getDescripcion())
                .estado(EstadoSolicitud.PENDIENTE)
                .evaluada(false)
                .build();
        return toDTO(solicitudRepository.save(solicitud));
    }

  public SolicitudDTO updateEstado(Long id, Map<String, String> body, String email) {
    Solicitud solicitud = solicitudRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));

    EstadoSolicitud nuevoEstado = EstadoSolicitud.valueOf(body.get("estado"));

    // Validación: solo se puede FINALIZAR si completó 480 horas
    if (nuevoEstado == EstadoSolicitud.FINALIZADA) {
        int horasRegistradas = registroHorasRepository
                .sumHorasBySolicitudId(solicitud.getId());

        if (horasRegistradas < 480) {
            throw new BadRequestException(
                    "No se puede finalizar la práctica: el estudiante tiene "
                    + horasRegistradas + " de 480 horas requeridas.");
        }
    }

    solicitud.setEstado(nuevoEstado);
    Solicitud saved = solicitudRepository.save(solicitud);
    notificacionService.notificarCambioEstado(saved);
    return toDTO(saved);
}

    private SolicitudDTO toDTO(Solicitud s) {
        return SolicitudDTO.builder()
                .id(s.getId())
                .estado(s.getEstado())
                .fechaInicio(s.getFechaInicio())
                .fechaFin(s.getFechaFin())
                .descripcion(s.getDescripcion())
                .evaluada(s.getEvaluada())
                .estudiante(s.getEstudiante() == null ? null : SolicitudDTO.EstudianteInfo.builder()
                        .id(s.getEstudiante().getId())
                        .nombre(s.getEstudiante().getNombre())
                        .email(s.getEstudiante().getEmail())
                        .carrera(s.getEstudiante().getCarrera())
                        .build())
                .empresa(s.getEmpresa() == null ? null : SolicitudDTO.EmpresaInfo.builder()
                        .id(s.getEmpresa().getId())
                        .nombre(s.getEmpresa().getNombre())
                        .build())
                .build();
    }
}