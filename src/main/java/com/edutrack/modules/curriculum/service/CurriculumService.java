package com.edutrack.modules.curriculum.service;
// CV del estudiante: subir, reemplazar, eliminar, visibilidad para empresas y acceso controlado
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.common.response.ArchivoDescargable;
import com.edutrack.common.service.AlmacenamientoArchivos;
import com.edutrack.common.service.AlmacenamientoArchivos.TipoArchivo;
import com.edutrack.modules.curriculum.dto.CurriculumDTO;
import com.edutrack.modules.curriculum.dto.TalentoDTO;
import com.edutrack.modules.curriculum.entity.Curriculum;
import com.edutrack.modules.curriculum.repository.CurriculumRepository;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class CurriculumService {

    private static final long MAX_BYTES = 5 * 1024 * 1024; // 5 MB

    private final CurriculumRepository   curriculumRepository;
    private final SolicitudRepository    solicitudRepository;
    private final UsuarioRepository      usuarioRepository;
    private final NotificacionRepository notificacionRepository;
    private final NotificacionService    notificacionService;
    private final AlmacenamientoArchivos almacenamiento;
    private final ControlAcceso          controlAcceso;

    /** CV del estudiante actual, o null si aún no subió uno. */
    public CurriculumDTO miCv() {
        return curriculumRepository.findByUsuarioId(controlAcceso.actual().getId())
                .map(CurriculumDTO::de).orElse(null);
    }

    /** Sube o reemplaza el CV (solo PDF, máx. 5 MB). Mismo publicId: Cloudinary sobrescribe el anterior. */
    public CurriculumDTO subir(MultipartFile archivo) {
        Usuario estudiante = estudianteActual();
        String publicId = "edutrack/inst-" + estudiante.getInstitucionId() + "/cv/usuario_" + estudiante.getId();
        var guardado = almacenamiento.subirPrivado(archivo, publicId, Set.of(TipoArchivo.PDF), MAX_BYTES);

        Curriculum cv = curriculumRepository.findByUsuarioId(estudiante.getId())
                .orElseGet(() -> Curriculum.builder().usuario(estudiante).build());
        cv.setPublicId(guardado.publicId());
        cv.setFormato(guardado.formato());
        cv.setNombreArchivo(archivo.getOriginalFilename() != null ? archivo.getOriginalFilename() : "CV.pdf");
        cv.setTamanoBytes(archivo.getSize());
        cv.setSubidoEn(LocalDateTime.now());
        return CurriculumDTO.de(curriculumRepository.save(cv));
    }

    public void eliminar() {
        Curriculum cv = cvDe(estudianteActual().getId());
        almacenamiento.eliminarPrivado(cv.getPublicId());
        curriculumRepository.delete(cv);
    }

    /** Visible para las empresas de la institución (directorio de talento). Registra el consentimiento. */
    public CurriculumDTO cambiarVisibilidad(boolean visible) {
        Curriculum cv = cvDe(estudianteActual().getId());
        cv.setVisibleEmpresas(visible);
        cv.setConsentimientoEn(visible ? LocalDateTime.now() : null);
        return CurriculumDTO.de(curriculumRepository.save(cv));
    }

    /**
     * Archivo del CV de un estudiante. Pueden verlo:
     *  - el propio estudiante y la coordinación de su institución;
     *  - la empresa a la que postuló (o el supervisor asignado a su práctica);
     *  - cualquier empresa de la institución si el estudiante lo hizo visible.
     */
    public ArchivoDescargable descargar(Long estudianteId) {
        Curriculum cv = cvDe(estudianteId);
        Usuario u = controlAcceso.actual();
        boolean permitido = switch (u.getRol()) {
            case ESTUDIANTE -> u.getId().equals(estudianteId);
            case COORDINADOR, ADMIN_INSTITUCION -> true;
            case EMPRESA -> Boolean.TRUE.equals(cv.getVisibleEmpresas())
                    || (u.getEmpresa() != null
                        && solicitudRepository.existsByEstudianteIdAndEmpresaId(estudianteId, u.getEmpresa().getId()));
            case SUPERVISOR_EMPRESA -> Boolean.TRUE.equals(cv.getVisibleEmpresas())
                    || solicitudRepository.existsByEstudianteIdAndSupervisorId(estudianteId, u.getId());
            case PLATAFORMA -> false;
        };
        if (!permitido) throw new UnauthorizedException("No tienes acceso a este CV");

        if (u.getRol() == Rol.EMPRESA || u.getRol() == Rol.SUPERVISOR_EMPRESA) {
            avisarVisita(estudianteId, u);
        }
        var contenido = almacenamiento.descargarPrivado(cv.getPublicId(), cv.getFormato());
        return new ArchivoDescargable(cv.getNombreArchivo(), contenido.bytes(), contenido.mime());
    }

    /** Directorio de talento: estudiantes de la institución que hicieron visible su CV. */
    public List<TalentoDTO> talento() {
        return curriculumRepository.findByVisibleEmpresasTrueOrderBySubidoEnDesc().stream()
                .filter(cv -> Boolean.TRUE.equals(cv.getUsuario().getActivo()))
                .map(TalentoDTO::de).toList();
    }

    public boolean tieneCv(Long estudianteId) {
        return curriculumRepository.existsByUsuarioId(estudianteId);
    }

    // ─── Internos ────────────────────────────────────────────────────────────

    private Usuario estudianteActual() {
        Usuario u = controlAcceso.actual();
        if (u.getRol() != Rol.ESTUDIANTE) throw new UnauthorizedException("Solo los estudiantes tienen CV");
        return u;
    }

    private Curriculum cvDe(Long estudianteId) {
        return curriculumRepository.findByUsuarioId(estudianteId)
                .orElseThrow(() -> new ResourceNotFoundException("El estudiante no ha subido su CV"));
    }

    /** Avisa al estudiante que una empresa vio su CV (como mucho una vez cada 24 h por empresa). */
    private void avisarVisita(Long estudianteId, Usuario visitante) {
        String empresa = visitante.getEmpresa() != null ? visitante.getEmpresa().getNombre() : visitante.getNombre();
        String mensaje = empresa + " vio tu CV";
        if (!notificacionRepository.existsByUsuarioIdAndMensajeAndCreadoEnAfter(
                estudianteId, mensaje, LocalDateTime.now().minusHours(24))) {
            notificacionService.guardar(estudianteId, "Vieron tu CV", mensaje, "INFO");
        }
    }
}
