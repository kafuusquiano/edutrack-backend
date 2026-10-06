package com.edutrack.modules.plataforma.service;
// Panel de plataforma: alta, edición y suspensión de instituciones y su primer administrador.
// La sesión de la plataforma no tiene institución en contexto (ve todas), pero aquí solo se leen cifras agregadas.
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.auditoria.service.AuditoriaService;
import com.edutrack.modules.auth.service.InvitacionService;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.repository.InstitucionRepository;
import com.edutrack.modules.plataforma.dto.InstitucionPlataformaDTO;
import com.edutrack.modules.plataforma.dto.InstitucionRequest;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.ControlAcceso;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PlataformaService {

    private static final String QUIEN_INVITA = "EduTrack";

    private final InstitucionRepository institucionRepository;
    private final UsuarioRepository     usuarioRepository;
    private final InvitacionService     invitacionService;
    private final AuditoriaService      auditoriaService;
    private final ControlAcceso         controlAcceso;
    private final EntityManager         em;

    public List<InstitucionPlataformaDTO> listar() {
        List<Institucion> instituciones = institucionRepository.findByEsPlataformaFalseOrderByCreadoEnDesc();
        Map<Long, Map<String, Long>> usuarios = agrupar(em.createQuery(
                "select u.institucionId, u.rol, count(u) from Usuario u where u.activo = true and u.eliminadoEn is null "
                        + "group by u.institucionId, u.rol", Object[].class).getResultList());
        Map<Long, Map<String, Long>> practicas = agrupar(em.createQuery(
                "select s.institucionId, s.estado, count(s) from Solicitud s group by s.institucionId, s.estado",
                Object[].class).getResultList());
        Map<Long, LocalDateTime> actividad = new HashMap<>();
        for (Object[] f : em.createQuery("select l.institucionId, max(l.fecha) from LogAuditoria l group by l.institucionId",
                Object[].class).getResultList()) {
            actividad.put((Long) f[0], (LocalDateTime) f[1]);
        }
        Map<Long, List<InstitucionPlataformaDTO.Administrador>> admins = new HashMap<>();
        for (Usuario u : usuarioRepository.findByRol(Rol.ADMIN_INSTITUCION)) {
            if (u.getEliminadoEn() != null) continue;
            admins.computeIfAbsent(u.getInstitucionId(), k -> new ArrayList<>()).add(new InstitucionPlataformaDTO.Administrador(
                    u.getId(), u.getNombre(), u.getEmail(), InvitacionService.esPendiente(u)));
        }
        return instituciones.stream().map(i -> InstitucionPlataformaDTO.builder()
                .id(i.getId())
                .nombre(i.getNombre())
                .codigo(i.getCodigo())
                .horasRequeridas(i.getHorasRequeridas())
                .activa(i.getActiva())
                .contactoEmail(i.getContactoEmail())
                .creadoEn(i.getCreadoEn())
                .ultimaActividad(actividad.get(i.getId()))
                .usuariosPorRol(usuarios.getOrDefault(i.getId(), Map.of()))
                .practicasPorEstado(practicas.getOrDefault(i.getId(), Map.of()))
                .administradores(admins.getOrDefault(i.getId(), List.of()))
                .build()).toList();
    }

    /** Totales de toda la plataforma para la cabecera del panel. */
    public Map<String, Object> resumen() {
        List<InstitucionPlataformaDTO> lista = listar();
        long activas = lista.stream().filter(i -> Boolean.TRUE.equals(i.getActiva())).count();
        long usuarios = lista.stream().flatMap(i -> i.getUsuariosPorRol().values().stream()).mapToLong(Long::longValue).sum();
        long estudiantes = lista.stream().mapToLong(i -> i.getUsuariosPorRol().getOrDefault("ESTUDIANTE", 0L)).sum();
        long enCurso = lista.stream().mapToLong(i -> i.getPracticasPorEstado().getOrDefault("EN_CURSO", 0L)).sum();
        return Map.of("instituciones", lista.size(), "activas", activas, "usuarios", usuarios,
                "estudiantes", estudiantes, "practicasEnCurso", enCurso);
    }

    /** Alta de una institución e invitación a su primer administrador. */
    @Transactional
    public InstitucionPlataformaDTO crear(InstitucionRequest req) {
        if (req.getCodigo() == null) throw new BadRequestException("El código de la institución es obligatorio");
        if (req.getAdminNombre() == null || req.getAdminNombre().isBlank() || req.getAdminEmail() == null) {
            throw new BadRequestException("Indica el nombre y el correo del administrador de la institución");
        }
        String codigo = req.getCodigo().trim().toUpperCase(Locale.ROOT);
        if (institucionRepository.existsByCodigoIgnoreCase(codigo)) throw new BadRequestException("Ya existe una institución con ese código");
        if (usuarioRepository.existsByEmail(req.getAdminEmail().trim().toLowerCase())) {
            throw new BadRequestException("Ya existe una cuenta con el correo del administrador");
        }
        Institucion institucion = institucionRepository.save(Institucion.builder()
                .nombre(req.getNombre().trim())
                .codigo(codigo)
                .horasRequeridas(req.getHorasRequeridas())
                .contactoEmail(limpiar(req.getContactoEmail()))
                .activa(true)
                .esPlataforma(false)
                .build());
        invitacionService.invitar(req.getAdminNombre(), req.getAdminEmail(), Rol.ADMIN_INSTITUCION, null, QUIEN_INVITA, institucion.getId());
        registrar("CREAR_INSTITUCION", "Institución " + codigo + " creada");
        log.info("Institución {} creada desde la plataforma", codigo);
        return buscar(institucion.getId());
    }

    @Transactional
    public InstitucionPlataformaDTO actualizar(Long id, InstitucionRequest req) {
        Institucion i = cliente(id);
        i.setNombre(req.getNombre().trim());
        i.setHorasRequeridas(req.getHorasRequeridas());
        i.setContactoEmail(limpiar(req.getContactoEmail()));
        institucionRepository.save(i);
        registrar("EDITAR_INSTITUCION", "Institución " + i.getCodigo() + " actualizada");
        return buscar(id);
    }

    /** Suspender impide el acceso de todas sus cuentas (el login y cada petición lo comprueban). */
    @Transactional
    public InstitucionPlataformaDTO cambiarEstado(Long id, boolean activa) {
        Institucion i = cliente(id);
        i.setActiva(activa);
        institucionRepository.save(i);
        registrar(activa ? "REACTIVAR_INSTITUCION" : "SUSPENDER_INSTITUCION", "Institución " + i.getCodigo());
        return buscar(id);
    }

    /** Otro administrador para la institución (o el reemplazo si el primero no aceptó). */
    @Transactional
    public InstitucionPlataformaDTO invitarAdministrador(Long id, String nombre, String email) {
        Institucion i = cliente(id);
        if (nombre == null || nombre.isBlank() || email == null || !email.contains("@")) {
            throw new BadRequestException("Indica el nombre y un correo válido");
        }
        if (usuarioRepository.existsByEmail(email.trim().toLowerCase())) throw new BadRequestException("Ya existe una cuenta con ese correo");
        invitacionService.invitar(nombre, email, Rol.ADMIN_INSTITUCION, null, QUIEN_INVITA, i.getId());
        registrar("INVITAR_ADMIN", "Nuevo administrador invitado en " + i.getCodigo());
        return buscar(id);
    }

    @Transactional
    public void reenviarInvitacion(Long usuarioId) {
        Usuario u = usuarioRepository.findById(usuarioId)
                .filter(x -> x.getRol() == Rol.ADMIN_INSTITUCION)
                .orElseThrow(() -> new ResourceNotFoundException("Administrador no encontrado"));
        invitacionService.reenviar(u, QUIEN_INVITA);
    }

    private InstitucionPlataformaDTO buscar(Long id) {
        return listar().stream().filter(i -> i.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Institución no encontrada"));
    }

    /** Las instituciones clientes (la interna de la plataforma no se edita ni se suspende). */
    private Institucion cliente(Long id) {
        return institucionRepository.findById(id).filter(i -> !Boolean.TRUE.equals(i.getEsPlataforma()))
                .orElseThrow(() -> new ResourceNotFoundException("Institución no encontrada"));
    }

    private void registrar(String accion, String detalle) {
        Usuario yo = controlAcceso.actual();
        auditoriaService.registrarEnInstitucion(yo.getEmail(), accion, "Plataforma", detalle, yo.getInstitucionId());
    }

    private static Map<Long, Map<String, Long>> agrupar(List<Object[]> filas) {
        Map<Long, Map<String, Long>> mapa = new HashMap<>();
        for (Object[] f : filas) {
            mapa.computeIfAbsent((Long) f[0], k -> new TreeMap<>()).put(String.valueOf(f[1]), (Long) f[2]);
        }
        return mapa;
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
