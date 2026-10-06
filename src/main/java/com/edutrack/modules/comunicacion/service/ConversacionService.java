package com.edutrack.modules.comunicacion.service;
// Chat por práctica: mensajes con adjuntos, solicitud y entrega de documentos, lecturas y "escribiendo…"
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.common.service.EmailService;
import com.edutrack.modules.comunicacion.dto.AdjuntoDTO;
import com.edutrack.modules.comunicacion.dto.ConversacionDTO;
import com.edutrack.modules.comunicacion.dto.EstadoDocumentosDTO;
import com.edutrack.modules.comunicacion.dto.MensajeDTO;
import com.edutrack.modules.comunicacion.dto.SolicitarDocumentoRequest;
import com.edutrack.modules.comunicacion.entity.*;
import com.edutrack.modules.comunicacion.realtime.EventosTiempoReal;
import com.edutrack.modules.comunicacion.repository.AdjuntoRepository;
import com.edutrack.modules.comunicacion.repository.ConversacionLecturaRepository;
import com.edutrack.modules.comunicacion.repository.ConversacionRepository;
import com.edutrack.modules.comunicacion.repository.MensajeRepository;
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.entity.TipoDocumento;
import com.edutrack.modules.documento.repository.DocumentoRepository;
import com.edutrack.modules.documento.service.DocumentoService;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.ControlAcceso;
import com.edutrack.security.LimitadorIntentos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConversacionService {

    private static final int PAGINA = 50;
    private static final int MAX_TEXTO = 4000;
    private static final Duration VENTANA_EDICION = Duration.ofMinutes(5);
    private static final int MENSAJES_POR_MINUTO = 30;

    private final ConversacionRepository        conversacionRepository;
    private final MensajeRepository             mensajeRepository;
    private final ConversacionLecturaRepository lecturaRepository;
    private final AdjuntoRepository             adjuntoRepository;
    private final AdjuntoService                adjuntoService;
    private final SolicitudRepository           solicitudRepository;
    private final DocumentoRepository           documentoRepository;
    private final DocumentoService              documentoService;
    private final NotificacionService           notificacionService;
    private final NotificacionRepository        notificacionRepository;
    private final EmailService                  emailService;
    private final ReglasConversacion            reglas;
    private final EventosTiempoReal             eventos;
    private final LimitadorIntentos             limitador;
    private final ControlAcceso                 controlAcceso;

    // ─── Lista de conversaciones ─────────────────────────────────────────────

    /**
     * Conversaciones del usuario: un canal por práctica en la que participa. Las prácticas ya cerradas
     * solo aparecen si tuvieron mensajes. Ordenadas por actividad reciente.
     */
    public List<ConversacionDTO> listar() {
        Usuario yo = controlAcceso.actual();
        List<Canal> canales = canalesVisibles(yo);
        if (canales.isEmpty()) return List.of();

        List<Long> convIds = canales.stream().map(Canal::conversacion).filter(Objects::nonNull).map(Conversacion::getId).toList();
        Map<Long, Mensaje> ultimos = convIds.isEmpty() ? Map.of()
                : mensajeRepository.ultimos(convIds).stream()
                        .collect(Collectors.toMap(m -> m.getConversacion().getId(), Function.identity()));
        Map<Long, Long> noLeidos = noLeidosPorConversacion(convIds, yo);

        return canales.stream()
                .map(c -> {
                    Long id = c.conversacion() != null ? c.conversacion().getId() : null;
                    return resumen(yo, c.solicitud(), c.canal(), c.conversacion(),
                            id != null ? ultimos.get(id) : null, id != null ? noLeidos.getOrDefault(id, 0L) : 0L).build();
                })
                .sorted(Comparator.comparing(ConversacionDTO::getUltimoMensajeEn, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ConversacionDTO::getSolicitudId, Comparator.reverseOrder()))
                .toList();
    }

    /** Total de mensajes sin leer (insignia del menú). */
    public long noLeidosTotal() {
        Usuario yo = controlAcceso.actual();
        List<Long> convIds = canalesVisibles(yo).stream().map(Canal::conversacion).filter(Objects::nonNull)
                .map(Conversacion::getId).toList();
        return noLeidosPorConversacion(convIds, yo).values().stream().mapToLong(Long::longValue).sum();
    }

    // ─── Una conversación ────────────────────────────────────────────────────

    /** Abre el chat: mensajes (de a 50, hacia atrás con antesDe), participantes y hasta dónde lo vieron los demás. */
    public ConversacionDTO abrir(Long solicitudId, CanalConversacion canal, Long antesDe) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitud(solicitudId);
        reglas.verificarAcceso(yo, s, canal);
        Conversacion conv = conversacionRepository.findBySolicitudIdAndCanal(solicitudId, canal).orElse(null);

        List<Mensaje> pagina = new ArrayList<>();
        boolean hayMas = false;
        long vistoHasta = 0;
        if (conv != null) {
            pagina.addAll(mensajeRepository.findByConversacionIdAndIdLessThanOrderByIdDesc(
                    conv.getId(), antesDe != null ? antesDe : Long.MAX_VALUE, PageRequest.of(0, PAGINA + 1)));
            hayMas = pagina.size() > PAGINA;
            if (hayMas) pagina.remove(pagina.size() - 1);
            Collections.reverse(pagina);
            vistoHasta = lecturaRepository.findByConversacionId(conv.getId()).stream()
                    .filter(l -> !l.getUsuario().getId().equals(yo.getId()))
                    .mapToLong(ConversacionLectura::getUltimoLeidoId).max().orElse(0);
        }
        Mensaje ultimo = pagina.isEmpty() ? null : pagina.get(pagina.size() - 1);
        long noLeidos = conv == null ? 0 : noLeidosPorConversacion(List.of(conv.getId()), yo).getOrDefault(conv.getId(), 0L);

        return resumen(yo, s, canal, conv, ultimo, noLeidos)
                .mensajes(aDto(pagina))
                .hayMasAnteriores(hayMas)
                .participantes(reglas.participantes(s, canal).stream()
                        .map(u -> new ConversacionDTO.Participante(u.getId(), u.getNombre(),
                                u.getRol() != null ? u.getRol().name() : null, u.getFotoPerfil()))
                        .toList())
                .puedeSolicitarDocumentos(reglas.esPersonal(yo, s, canal) && !reglas.soloLectura(s))
                .vistoHastaId(vistoHasta)
                .build();
    }

    @Transactional
    public MensajeDTO enviar(Long solicitudId, CanalConversacion canal, String texto, List<MultipartFile> archivos) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitudAbierta(yo, solicitudId, canal);
        archivos = AdjuntoService.normalizar(archivos);
        String limpio = texto == null ? "" : texto.strip();
        if (limpio.isEmpty() && archivos.isEmpty()) throw new BadRequestException("Escribe un mensaje o adjunta un archivo");
        if (limpio.length() > MAX_TEXTO) throw new BadRequestException("El mensaje no puede superar " + MAX_TEXTO + " caracteres");
        limitar(yo);

        Conversacion conv = obtenerOCrear(s, canal);
        Mensaje m = mensajeRepository.save(Mensaje.builder()
                .conversacion(conv).autor(yo).tipo(TipoMensaje.TEXTO)
                .texto(limpio.isEmpty() ? null : limpio).build());
        List<AdjuntoDTO> adjuntos = adjuntoService.guardarDeMensaje(archivos, m, yo).stream().map(AdjuntoDTO::de).toList();
        registrarActividad(conv, m, yo);

        MensajeDTO dto = MensajeDTO.de(m, adjuntos);
        publicar(s, canal, EventosTiempoReal.MENSAJE, dto);
        return dto;
    }

    /** Coordinación o la empresa piden un documento: queda como tarjeta en el chat y se avisa al estudiante. */
    @Transactional
    public MensajeDTO solicitarDocumento(Long solicitudId, CanalConversacion canal, SolicitarDocumentoRequest req) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitudAbierta(yo, solicitudId, canal);
        if (!reglas.esPersonal(yo, s, canal)) {
            throw new UnauthorizedException("Solo coordinación o la empresa pueden pedir documentos");
        }
        limitar(yo);
        Conversacion conv = obtenerOCrear(s, canal);
        TipoDocumento tipo = req.getTipoDocumento();
        if (mensajeRepository.existsByConversacionIdAndTipoAndTipoDocumentoAndDocumentoIsNullAndEliminadoEnIsNull(
                conv.getId(), TipoMensaje.SOLICITUD_DOCUMENTO, tipo)) {
            throw new BadRequestException("Ya pediste ese documento y sigue pendiente");
        }
        String nota = req.getNota() == null || req.getNota().isBlank() ? null : req.getNota().strip();
        Mensaje m = mensajeRepository.save(Mensaje.builder()
                .conversacion(conv).autor(yo).tipo(TipoMensaje.SOLICITUD_DOCUMENTO)
                .texto(nota).tipoDocumento(tipo).build());
        registrarActividad(conv, m, yo);

        Usuario estudiante = s.getEstudiante();
        notificacionService.guardar(estudiante.getId(), "Te pidieron un documento",
                nombreVisible(yo) + " te pidió: " + tipo.etiqueta, "ALERTA", enlace(s, canal));
        try {
            emailService.enviarSolicitudDocumento(estudiante.getEmail(), estudiante.getNombre(),
                    nombreVisible(yo), tipo.etiqueta, nota);
        } catch (Exception e) {
            log.warn("No se pudo encolar el correo de solicitud de documento: {}", e.getMessage());
        }

        MensajeDTO dto = MensajeDTO.de(m, List.of());
        publicar(s, canal, EventosTiempoReal.MENSAJE, dto);
        return dto;
    }

    /** El estudiante entrega el documento pedido: se guarda en los documentos de la práctica (sin copias). */
    @Transactional
    public MensajeDTO entregarDocumento(Long mensajeId, MultipartFile archivo) {
        Usuario yo = controlAcceso.actual();
        Mensaje pedido = mensaje(mensajeId);
        Conversacion conv = pedido.getConversacion();
        Solicitud s = solicitudAbierta(yo, conv.getSolicitud().getId(), conv.getCanal());
        if (!reglas.esEstudianteDe(yo, s)) throw new UnauthorizedException("Solo el estudiante de la práctica puede entregarlo");
        if (pedido.getTipo() != TipoMensaje.SOLICITUD_DOCUMENTO || pedido.getEliminadoEn() != null) {
            throw new BadRequestException("Este mensaje no pide ningún documento");
        }
        if (pedido.getDocumento() != null) throw new BadRequestException("Ya entregaste este documento");

        var subido = documentoService.subirDocumento(archivo, s.getId(), pedido.getTipoDocumento().name());
        Documento documento = documentoRepository.findById(subido.getId()).orElseThrow();
        pedido.setDocumento(documento);
        mensajeRepository.save(pedido);

        Mensaje aviso = mensajeRepository.save(Mensaje.builder()
                .conversacion(conv).autor(yo).tipo(TipoMensaje.SISTEMA)
                .texto("Entregó " + pedido.getTipoDocumento().etiqueta + ": " + documento.getNombre()).build());
        registrarActividad(conv, aviso, yo);

        if (pedido.getAutor() != null && Boolean.TRUE.equals(pedido.getAutor().getActivo())) {
            notificacionService.guardar(pedido.getAutor().getId(), "Documento entregado",
                    yo.getNombre() + " entregó " + pedido.getTipoDocumento().etiqueta, "EXITO", enlace(s, conv.getCanal()));
        }
        MensajeDTO actualizado = MensajeDTO.de(pedido, List.of());
        publicar(s, conv.getCanal(), EventosTiempoReal.MENSAJE_ACTUALIZADO, actualizado);
        publicar(s, conv.getCanal(), EventosTiempoReal.MENSAJE, MensajeDTO.de(aviso, List.of()));
        return actualizado;
    }

    /** Editar el texto propio, solo en los primeros 5 minutos. */
    @Transactional
    public MensajeDTO editar(Long mensajeId, String texto) {
        Usuario yo = controlAcceso.actual();
        Mensaje m = mensaje(mensajeId);
        verificarPropioYReciente(m, yo);
        if (m.getTipo() != TipoMensaje.TEXTO) throw new BadRequestException("Este mensaje no se puede editar");
        Solicitud s = solicitudAbierta(yo, m.getConversacion().getSolicitud().getId(), m.getConversacion().getCanal());
        String limpio = texto == null ? "" : texto.strip();
        if (limpio.isEmpty()) throw new BadRequestException("El mensaje no puede quedar vacío");
        if (limpio.length() > MAX_TEXTO) throw new BadRequestException("El mensaje no puede superar " + MAX_TEXTO + " caracteres");
        m.setTexto(limpio);
        m.setEditadoEn(LocalDateTime.now());
        mensajeRepository.save(m);

        MensajeDTO dto = MensajeDTO.de(m, adjuntosDe(List.of(m)).getOrDefault(m.getId(), List.of()));
        publicar(s, m.getConversacion().getCanal(), EventosTiempoReal.MENSAJE_ACTUALIZADO, dto);
        return dto;
    }

    /** Eliminar un mensaje propio en los primeros 5 minutos: queda "Mensaje eliminado" y se borran sus archivos. */
    @Transactional
    public MensajeDTO eliminar(Long mensajeId) {
        Usuario yo = controlAcceso.actual();
        Mensaje m = mensaje(mensajeId);
        verificarPropioYReciente(m, yo);
        if (m.getTipo() == TipoMensaje.SISTEMA || m.getDocumento() != null) {
            throw new BadRequestException("Este mensaje no se puede eliminar");
        }
        Solicitud s = solicitudAbierta(yo, m.getConversacion().getSolicitud().getId(), m.getConversacion().getCanal());
        adjuntoService.eliminar(adjuntoRepository.findByMensajeId(m.getId()));
        m.setTexto(null);
        m.setEliminadoEn(LocalDateTime.now());
        mensajeRepository.save(m);

        MensajeDTO dto = MensajeDTO.de(m, List.of());
        publicar(s, m.getConversacion().getCanal(), EventosTiempoReal.MENSAJE_ACTUALIZADO, dto);
        return dto;
    }

    /** Marca leído hasta un mensaje: actualiza los no leídos, el "visto" de los demás y la campana. */
    @Transactional
    public void marcarLeido(Long solicitudId, CanalConversacion canal, Long hastaId) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitud(solicitudId);
        reglas.verificarAcceso(yo, s, canal);
        Conversacion conv = conversacionRepository.findBySolicitudIdAndCanal(solicitudId, canal).orElse(null);
        if (conv == null || hastaId == null) return;
        // No se puede "leer" más allá del último mensaje que existe
        long ultimoId = mensajeRepository.ultimos(List.of(conv.getId())).stream().mapToLong(Mensaje::getId).max().orElse(0);
        long hasta = Math.min(hastaId, ultimoId);

        ConversacionLectura lectura = lectura(conv, yo);
        if (hasta > lectura.getUltimoLeidoId()) {
            lectura.setUltimoLeidoId(hasta);
            lecturaRepository.save(lectura);
            publicar(s, canal, EventosTiempoReal.LEIDO,
                    Map.of("solicitudId", s.getId(), "canal", canal, "usuarioId", yo.getId(), "hastaId", hasta));
        }
        var notificaciones = notificacionRepository.findByUsuarioIdAndEnlaceAndLeidaFalse(yo.getId(), enlace(s, canal));
        notificaciones.forEach(n -> n.setLeida(true));
        notificacionRepository.saveAll(notificaciones);
    }

    /** "Fulano está escribiendo…": se reenvía a los demás participantes, no se guarda. */
    public void escribiendo(Long solicitudId, CanalConversacion canal) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitudRepository.findById(solicitudId).orElse(null);
        if (s == null || !reglas.participa(yo, s, canal) || !reglas.disponible(s, canal) || reglas.soloLectura(s)) return;
        List<Long> otros = reglas.participantes(s, canal).stream().map(Usuario::getId)
                .filter(id -> !id.equals(yo.getId())).toList();
        eventos.publicar(otros, EventosTiempoReal.ESCRIBIENDO,
                Map.of("solicitudId", s.getId(), "canal", canal, "usuarioId", yo.getId(), "nombre", yo.getNombre()));
    }

    // ─── Documentos de la práctica ───────────────────────────────────────────

    /** Lo entregado de los documentos obligatorios y lo que pidieron y sigue pendiente (en los canales que ve). */
    public EstadoDocumentosDTO documentos(Long solicitudId) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitud(solicitudId);
        controlAcceso.verificarLectura(s);
        Set<TipoDocumento> entregados = documentoRepository.findBySolicitudId(solicitudId).stream()
                .map(Documento::getTipo).collect(Collectors.toSet());
        var requeridos = Arrays.stream(TipoDocumento.REQUERIDOS)
                .map(t -> new EstadoDocumentosDTO.Requerido(t.name(), t.etiqueta, entregados.contains(t))).toList();
        var pendientes = mensajeRepository
                .findByConversacionSolicitudIdAndTipoAndDocumentoIsNullAndEliminadoEnIsNull(solicitudId, TipoMensaje.SOLICITUD_DOCUMENTO)
                .stream()
                .filter(m -> reglas.participa(yo, s, m.getConversacion().getCanal()))
                .map(m -> new EstadoDocumentosDTO.Pendiente(m.getId(), m.getTipoDocumento().name(), m.getTipoDocumento().etiqueta,
                        m.getConversacion().getCanal().name(),
                        m.getAutor() != null ? nombreVisible(m.getAutor()) : null, m.getCreadoEn()))
                .toList();
        return new EstadoDocumentosDTO(requeridos, pendientes);
    }

    // ─── Internos ────────────────────────────────────────────────────────────

    private record Canal(Solicitud solicitud, CanalConversacion canal, Conversacion conversacion) {}

    /** Canales de las prácticas visibles para el usuario en los que participa. */
    private List<Canal> canalesVisibles(Usuario yo) {
        List<Solicitud> solicitudes = switch (yo.getRol()) {
            case ESTUDIANTE -> solicitudRepository.findByEstudianteId(yo.getId());
            case EMPRESA -> yo.getEmpresa() == null ? List.of() : solicitudRepository.findByEmpresaId(yo.getEmpresa().getId());
            case SUPERVISOR_EMPRESA -> solicitudRepository.findBySupervisorId(yo.getId());
            case COORDINADOR, ADMIN_INSTITUCION -> solicitudRepository.findAll();
            case PLATAFORMA -> List.of();
        };
        if (solicitudes.isEmpty()) return List.of();
        Map<Long, Map<CanalConversacion, Conversacion>> existentes = new HashMap<>();
        conversacionRepository.findBySolicitudIdIn(solicitudes.stream().map(Solicitud::getId).toList())
                .forEach(c -> existentes.computeIfAbsent(c.getSolicitud().getId(), k -> new EnumMap<>(CanalConversacion.class))
                        .put(c.getCanal(), c));

        List<Canal> canales = new ArrayList<>();
        for (Solicitud s : solicitudes) {
            for (CanalConversacion canal : CanalConversacion.values()) {
                if (!reglas.participa(yo, s, canal) || !reglas.disponible(s, canal)) continue;
                Conversacion conv = existentes.getOrDefault(s.getId(), Map.of()).get(canal);
                boolean tuvoMensajes = conv != null && conv.getUltimoMensajeEn() != null;
                if (tuvoMensajes || !reglas.soloLectura(s)) canales.add(new Canal(s, canal, conv));
            }
        }
        return canales;
    }

    private ConversacionDTO.ConversacionDTOBuilder resumen(Usuario yo, Solicitud s, CanalConversacion canal,
                                                          Conversacion conv, Mensaje ultimo, long noLeidos) {
        String titulo, subtitulo, foto = null;
        if (reglas.esEstudianteDe(yo, s)) {
            if (canal == CanalConversacion.COORDINACION) {
                titulo = "Coordinación de prácticas";
                subtitulo = "Práctica en " + s.getEmpresa().getNombre();
            } else {
                titulo = s.getEmpresa().getNombre();
                subtitulo = s.getSupervisor() != null ? "Supervisor: " + s.getSupervisor().getNombre() : "Empresa";
            }
        } else {
            titulo = s.getEstudiante().getNombre();
            foto = s.getEstudiante().getFotoPerfil();
            subtitulo = canal == CanalConversacion.COORDINACION
                    ? "Práctica en " + s.getEmpresa().getNombre()
                    : Optional.ofNullable(s.getEstudiante().getCarrera()).orElse("Practicante");
        }
        return ConversacionDTO.builder()
                .solicitudId(s.getId())
                .canal(canal)
                .titulo(titulo)
                .subtitulo(subtitulo)
                .fotoPerfil(foto)
                .estadoSolicitud(s.getEstado().name())
                .soloLectura(reglas.soloLectura(s))
                .ultimoMensaje(vistaPrevia(ultimo))
                .ultimoMensajeEn(conv != null ? conv.getUltimoMensajeEn() : null)
                .noLeidos(noLeidos);
    }

    private static String vistaPrevia(Mensaje m) {
        if (m == null) return null;
        if (m.getEliminadoEn() != null) return "Mensaje eliminado";
        if (m.getTipo() == TipoMensaje.SOLICITUD_DOCUMENTO) return "Solicitud de documento: " + m.getTipoDocumento().etiqueta;
        if (m.getTexto() == null || m.getTexto().isBlank()) return "Archivo adjunto";
        String texto = m.getTexto().replaceAll("\\s+", " ").strip();
        return texto.length() > 90 ? texto.substring(0, 89) + "…" : texto;
    }

    private Map<Long, Long> noLeidosPorConversacion(List<Long> convIds, Usuario yo) {
        if (convIds.isEmpty()) return Map.of();
        Map<Long, Long> mapa = new HashMap<>();
        for (Object[] fila : mensajeRepository.noLeidos(convIds, yo.getId())) mapa.put((Long) fila[0], (Long) fila[1]);
        return mapa;
    }

    private List<MensajeDTO> aDto(List<Mensaje> mensajes) {
        Map<Long, List<AdjuntoDTO>> adjuntos = adjuntosDe(mensajes);
        return mensajes.stream().map(m -> MensajeDTO.de(m, adjuntos.getOrDefault(m.getId(), List.of()))).toList();
    }

    private Map<Long, List<AdjuntoDTO>> adjuntosDe(List<Mensaje> mensajes) {
        if (mensajes.isEmpty()) return Map.of();
        return adjuntoRepository.findByMensajeIdIn(mensajes.stream().map(Mensaje::getId).toList()).stream()
                .collect(Collectors.groupingBy(a -> a.getMensaje().getId(), Collectors.mapping(AdjuntoDTO::de, Collectors.toList())));
    }

    private Conversacion obtenerOCrear(Solicitud s, CanalConversacion canal) {
        return conversacionRepository.findBySolicitudIdAndCanal(s.getId(), canal)
                .orElseGet(() -> conversacionRepository.saveAndFlush(Conversacion.builder().solicitud(s).canal(canal).build()));
    }

    /** Tras un mensaje: actividad de la conversación, lo propio queda leído y el estudiante entra al resumen por correo. */
    private void registrarActividad(Conversacion conv, Mensaje m, Usuario autor) {
        conv.setUltimoMensajeEn(m.getCreadoEn());
        conversacionRepository.save(conv);
        ConversacionLectura propia = lectura(conv, autor);
        propia.setUltimoLeidoId(m.getId());
        lecturaRepository.save(propia);
        Usuario estudiante = conv.getSolicitud().getEstudiante();
        if (!estudiante.getId().equals(autor.getId())) lectura(conv, estudiante);
    }

    private ConversacionLectura lectura(Conversacion conv, Usuario u) {
        return lecturaRepository.findByConversacionIdAndUsuarioId(conv.getId(), u.getId())
                .orElseGet(() -> lecturaRepository.save(ConversacionLectura.builder().conversacion(conv).usuario(u).build()));
    }

    private void publicar(Solicitud s, CanalConversacion canal, String tipo, Object datos) {
        eventos.publicar(reglas.participantes(s, canal).stream().map(Usuario::getId).toList(), tipo, datos);
    }

    private void verificarPropioYReciente(Mensaje m, Usuario yo) {
        if (m.getAutor() == null || !m.getAutor().getId().equals(yo.getId())) {
            throw new UnauthorizedException("Solo puedes modificar tus propios mensajes");
        }
        if (m.getEliminadoEn() != null) throw new BadRequestException("El mensaje ya fue eliminado");
        if (m.getCreadoEn().isBefore(LocalDateTime.now().minus(VENTANA_EDICION))) {
            throw new BadRequestException("Solo puedes editar o eliminar un mensaje en los primeros 5 minutos");
        }
    }

    private void limitar(Usuario yo) {
        limitador.verificar("mensajes:" + yo.getId(), MENSAJES_POR_MINUTO, Duration.ofMinutes(1),
                "Estás enviando mensajes muy rápido. Espera un momento.");
    }

    private Solicitud solicitud(Long id) {
        return solicitudRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Práctica no encontrada"));
    }

    /** Verifica acceso y que la práctica no esté cerrada (chat en solo lectura). */
    private Solicitud solicitudAbierta(Usuario yo, Long solicitudId, CanalConversacion canal) {
        Solicitud s = solicitud(solicitudId);
        reglas.verificarAcceso(yo, s, canal);
        if (reglas.soloLectura(s)) throw new BadRequestException("La práctica está cerrada: el chat es solo de lectura");
        return s;
    }

    private Mensaje mensaje(Long id) {
        return mensajeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Mensaje no encontrado"));
    }

    static String enlace(Solicitud s, CanalConversacion canal) {
        return "mensajes?solicitud=" + s.getId() + "&canal=" + canal.name();
    }

    // Cómo se presenta quien escribe al estudiante
    static String nombreVisible(Usuario u) {
        if (u.getRol() == null) return u.getNombre();
        if (u.getRol().esCoordinacion()) return u.getNombre() + " (Coordinación)";
        if (u.getRol() == Rol.SUPERVISOR_EMPRESA && u.getEmpresa() != null) {
            return u.getNombre() + " (" + u.getEmpresa().getNombre() + ")";
        }
        return u.getNombre();
    }
}
