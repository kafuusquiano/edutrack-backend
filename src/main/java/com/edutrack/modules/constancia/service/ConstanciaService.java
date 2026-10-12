package com.edutrack.modules.constancia.service;
// Constancia de prácticas: se emite al finalizar, se descarga en PDF y cualquiera puede verificarla con su código
import com.edutrack.shared.exception.BadRequestException;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.shared.exception.UnauthorizedException;
import com.edutrack.shared.response.ArchivoDescargable;
import com.edutrack.modules.constancia.dto.ConstanciaDTO;
import com.edutrack.modules.constancia.entity.Constancia;
import com.edutrack.modules.constancia.repository.ConstanciaRepository;
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.evaluacion.api.EvaluacionApi;
import com.edutrack.modules.horas.api.RegistroHorasApi;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.ControlAcceso;
import com.edutrack.modules.evaluacion.evento.EvaluacionEmpresaRegistrada;
import com.edutrack.modules.solicitud.evento.PracticaFinalizada;
import org.springframework.context.event.EventListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConstanciaService {

    // Sin caracteres que se confunden al copiarlos a mano (0/O, 1/I/L)
    private static final String ALFABETO = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final SecureRandom AZAR = new SecureRandom();

    private final ConstanciaRepository    constanciaRepository;
    private final SolicitudApi     solicitudApi;
    private final RegistroHorasApi horasApi;
    private final EvaluacionApi    evaluacionApi;
    private final InstitucionService      institucionService;
    private final NotificacionService     notificacionService;
    private final GeneradorConstanciaPdf  generadorPdf;
    private final ControlAcceso           controlAcceso;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    /** Emite la constancia de una práctica finalizada (si ya existe, la devuelve tal cual). */
    @Transactional
    public Constancia emitir(Solicitud s) {
        if (s.getEstado() != EstadoSolicitud.FINALIZADA) {
            throw new BadRequestException("La constancia se emite cuando la práctica está finalizada");
        }
        return constanciaRepository.findBySolicitudId(s.getId()).orElseGet(() -> {
            Constancia c = constanciaRepository.save(Constancia.builder()
                    .solicitud(s)
                    .codigo(codigoNuevo())
                    .estudianteNombre(s.getEstudiante().getNombre())
                    .estudianteCarrera(s.getEstudiante().getCarrera())
                    .institucionNombre(institucionService.getById(s.getInstitucionId()).getNombre())
                    .empresaNombre(s.getEmpresa().getNombre())
                    .supervisorNombre(s.getSupervisor() != null ? s.getSupervisor().getNombre() : null)
                    .fechaInicio(s.getFechaInicio())
                    .fechaFin(s.getFechaFin())
                    .horasAprobadas(horasApi.sumHorasAprobadas(s.getId()))
                    .promedioEvaluacion(promedioEmpresa(s.getId()))
                    .build());
            notificacionService.guardar(s.getEstudiante().getId(), "Tu constancia de prácticas está lista",
                    "Ya puedes descargar la constancia de tu práctica en " + s.getEmpresa().getNombre(),
                    "EXITO", "practicas?solicitud=" + s.getId() + "&pestana=constancia");
            log.info("Constancia emitida para la práctica {}", s.getId());
            return c;
        });
    }

    // Oyentes síncronos: corren en la transacción de quien publica (solicitud / evaluacion)
    @EventListener
    @Transactional
    public void alFinalizarPractica(PracticaFinalizada evento) {
        emitir(evento.solicitud());
    }

    @EventListener
    @Transactional
    public void alEvaluarLaEmpresa(EvaluacionEmpresaRegistrada evento) {
        actualizarEvaluacion(evento.solicitudId());
    }

    /** La evaluación de la empresa suele llegar después de finalizar: se incorpora a la constancia. */
    @Transactional
    public void actualizarEvaluacion(Long solicitudId) {
        constanciaRepository.findBySolicitudId(solicitudId).ifPresent(c -> {
            if (c.isAnulada()) return;
            c.setPromedioEvaluacion(promedioEmpresa(solicitudId));
            constanciaRepository.save(c);
        });
    }

    /** Constancia de una práctica (para quien puede ver la práctica). Las finalizadas antes de existir esta función se emiten aquí. */
    @Transactional
    public ConstanciaDTO obtener(Long solicitudId) {
        Constancia c = deSolicitud(solicitudId);
        return ConstanciaDTO.de(c, urlVerificacion(c));
    }

    @Transactional
    public ArchivoDescargable pdf(Long solicitudId) {
        Constancia c = deSolicitud(solicitudId);
        if (c.isAnulada()) throw new BadRequestException("Esta constancia fue anulada y ya no se puede descargar");
        byte[] bytes = generadorPdf.generar(c, urlVerificacion(c));
        String nombre = "Constancia de practicas - " + c.getEstudianteNombre() + ".pdf";
        return new ArchivoDescargable(nombre, bytes, "application/pdf");
    }

    /** Verificación pública (sin sesión): solo datos mínimos. */
    public ConstanciaDTO verificar(String codigo) {
        String normalizado = codigo == null ? "" : codigo.trim().toUpperCase(Locale.ROOT);
        return constanciaRepository.findByCodigo(normalizado).map(ConstanciaDTO::publica)
                .orElseThrow(() -> new ResourceNotFoundException("No existe una constancia con ese código"));
    }

    /** La coordinación la anula (error en los datos, fraude…): la verificación pública lo indicará. */
    @Transactional
    public ConstanciaDTO anular(Long solicitudId, String motivo) {
        Usuario yo = controlAcceso.actual();
        if (yo.getRol() == null || !yo.getRol().esCoordinacion()) {
            throw new UnauthorizedException("Solo la coordinación puede anular una constancia");
        }
        if (motivo == null || motivo.isBlank()) throw new BadRequestException("Indica el motivo de la anulación");
        Constancia c = constanciaRepository.findBySolicitudId(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("La práctica no tiene constancia"));
        if (c.isAnulada()) throw new BadRequestException("La constancia ya estaba anulada");
        c.setAnuladaEn(LocalDateTime.now());
        c.setMotivoAnulacion(motivo.strip());
        notificacionService.guardar(c.getSolicitud().getEstudiante().getId(), "Constancia anulada",
                "La coordinación anuló tu constancia de prácticas: " + motivo.strip(), "ALERTA",
                "practicas?solicitud=" + solicitudId);
        return ConstanciaDTO.de(constanciaRepository.save(c), urlVerificacion(c));
    }

    private Constancia deSolicitud(Long solicitudId) {
        Solicitud s = solicitudApi.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Práctica no encontrada"));
        controlAcceso.verificarLectura(s);
        if (s.getEstado() != EstadoSolicitud.FINALIZADA) {
            throw new ResourceNotFoundException("La constancia estará disponible cuando la práctica finalice");
        }
        return constanciaRepository.findBySolicitudId(solicitudId).orElseGet(() -> emitir(s));
    }

    private BigDecimal promedioEmpresa(Long solicitudId) {
        return evaluacionApi.findBySolicitudIdAndTipo(solicitudId, TipoEvaluacion.EMPRESA_A_ESTUDIANTE)
                .map(Evaluacion::getPuntajePromedio)
                .map(p -> BigDecimal.valueOf(p).setScale(2, RoundingMode.HALF_UP))
                .orElse(null);
    }

    private String urlVerificacion(Constancia c) {
        return frontendUrl + "/verificar/" + c.getCodigo();
    }

    private String codigoNuevo() {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12; i++) {
                if (i > 0 && i % 4 == 0) sb.append('-');
                sb.append(ALFABETO.charAt(AZAR.nextInt(ALFABETO.length())));
            }
            codigo = sb.toString();
        } while (constanciaRepository.existsByCodigo(codigo));
        return codigo;
    }
}
