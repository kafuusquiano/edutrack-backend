package com.edutrack.modules.usuario.service;
// Alta de cuentas por invitación: la cuenta queda inactiva hasta que la persona elige su contraseña
import com.edutrack.shared.exception.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import com.edutrack.security.LimitadorIntentos;
import com.edutrack.shared.service.EmailService;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;

// Cada operación es atómica: si un paso falla (p. ej. al emitir la constancia o notificar),
// no quedan cambios a medias en la base de datos
@Transactional
@Service
@RequiredArgsConstructor
@Slf4j
public class InvitacionService {

    public static final String TIPO_INVITACION = "INVITACION";
    private static final int HORAS_VALIDEZ = 48;

    private final UsuarioRepository            usuarioRepository;
    private final CodigoVerificacionRepository codigoRepo;
    private final PasswordEncoder              passwordEncoder;
    private final EmailService                 emailService;
    private final LimitadorIntentos            limitador;

    private static final int INVITACIONES_POR_HORA = 30;

    /**
     * Crea la cuenta (inactiva, en la institución de quien invita) y envía el código por correo.
     * Se llama dentro de una petición autenticada: Hibernate asigna la institución del invitador.
     */
    public Usuario invitar(String nombre, String email, Rol rol, Empresa empresa, String invitadoPor) {
        return invitar(nombre, email, rol, empresa, invitadoPor, null);
    }

    /**
     * @param institucionId institución de la cuenta nueva cuando la invita la plataforma (sesión sin institución);
     *                      null = la de quien invita (la asigna Hibernate)
     */
    public Usuario invitar(String nombre, String email, Rol rol, Empresa empresa, String invitadoPor, Long institucionId) {
        // Cada invitación envía un correo: se limita por quien invita para que no se use como spam
        limitador.verificar("invitaciones:" + invitadoPor, INVITACIONES_POR_HORA, Duration.ofHours(1),
                "Enviaste demasiadas invitaciones en la última hora. Inténtalo más tarde.");
        String emailNormalizado = email.trim().toLowerCase();
        Usuario usuario = Usuario.builder()
                .nombre(nombre.trim())
                .email(emailNormalizado)
                // Contraseña aleatoria inutilizable hasta que la persona active la cuenta
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .rol(rol)
                .empresa(empresa)
                .activo(false)
                .emailVerificado(false)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build();
        if (institucionId != null) usuario.setInstitucionId(institucionId);
        try {
            // saveAndFlush: el email es único en toda la plataforma (también en otras instituciones,
            // que esta sesión no ve), así que el duplicado se detecta por la restricción de la BD
            usuario = usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("Ya existe una cuenta con ese correo");
        }

        enviarCodigo(usuario, invitadoPor);
        log.info("Invitación {} creada: usuario {}", rol, usuario.getId());
        return usuario;
    }

    /** Nuevo código para una invitación todavía pendiente (el anterior deja de valer). */
    public void reenviar(Usuario usuario, String invitadoPor) {
        if (!esPendiente(usuario)) throw new BadRequestException("Esa cuenta ya fue activada");
        limitador.verificar("invitaciones:" + invitadoPor, INVITACIONES_POR_HORA, Duration.ofHours(1),
                "Enviaste demasiadas invitaciones en la última hora. Inténtalo más tarde.");
        enviarCodigo(usuario, invitadoPor);
    }

    private void enviarCodigo(Usuario usuario, String invitadoPor) {
        String email = usuario.getEmail();
        codigoRepo.invalidarCodigos(email, TIPO_INVITACION);
        String codigo = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        codigoRepo.save(CodigoVerificacion.builder()
                .email(email).codigo(codigo).tipo(TIPO_INVITACION)
                .usado(false).expiraEn(LocalDateTime.now().plusHours(HORAS_VALIDEZ)).build());
        try {
            emailService.enviarInvitacion(email, usuario.getNombre(), codigo, etiqueta(usuario.getRol()), invitadoPor);
        } catch (Exception e) {
            log.warn("No se pudo enviar la invitación (usuario {}): {}", usuario.getId(), e.getMessage());
        }
    }

    /** Una cuenta invitada que todavía no se activó (nunca eligió contraseña). */
    /** Rol en palabras para el correo de invitación */
    private static String etiqueta(Rol rol) {
        return switch (rol) {
            case SUPERVISOR_EMPRESA -> "supervisor de prácticas";
            case COORDINADOR        -> "coordinador";
            case ADMIN_INSTITUCION  -> "administrador de la institución";
            case PLATAFORMA         -> "administrador de la plataforma EduTrack";
            default                 -> rol.name().toLowerCase();
        };
    }

    public static boolean esPendiente(Usuario u) {
        return !Boolean.TRUE.equals(u.getEmailVerificado()) && !Boolean.TRUE.equals(u.getActivo())
                && u.getEliminadoEn() == null;
    }
}
