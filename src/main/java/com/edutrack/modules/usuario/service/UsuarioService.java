package com.edutrack.modules.usuario.service;

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.service.EmailService;
import com.edutrack.modules.usuario.dto.UsuarioDTO;
import com.edutrack.modules.usuario.dto.UsuarioRequestDTO;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.common.service.AlmacenamientoArchivos;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsuarioService {

    private final UsuarioRepository            usuarioRepository;
    private final CodigoVerificacionRepository codigoRepo;
    private final EmailService                 emailService;
    private final PasswordEncoder              passwordEncoder;
    private final AlmacenamientoArchivos       almacenamiento;
    private final ControlAcceso                controlAcceso;

    private static final String TIPO_CAMBIO_PASSWORD = "CAMBIO_PASSWORD";

    // ─── Consultas ──────────────────────────────────────────────────────────

    public List<UsuarioDTO> getAll() {
        return usuarioRepository.findAll()
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    public List<UsuarioDTO> getByRol(Rol rol) {
        return usuarioRepository.findByRol(rol)
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    public Usuario getEntidadById(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    public Usuario getEntidadByEmail(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    public UsuarioDTO getById(Long id) {
        return toDTO(getEntidadById(id));
    }

    public UsuarioDTO getByEmail(String email) {
        return toDTO(getEntidadByEmail(email));
    }

    // ─── Actualizar perfil ──────────────────────────────────────────────────

    @Transactional
    public UsuarioDTO update(Long id, UsuarioRequestDTO datos) {
        controlAcceso.verificarMismoUsuario(id);
        Usuario u = getEntidadById(id);
        u.setNombre(datos.getNombre());
        u.setCarrera(datos.getCarrera());
        u.setCiclo(datos.getCiclo());
        u.setRuc(datos.getRuc());
        u.setSector(datos.getSector());
        return toDTO(usuarioRepository.save(u));
    }

    // ─── Cambio de password en 2 pasos ─────────────────────────────────────

    @Transactional
    public void solicitarCodigoCambioPassword(String email) {
        usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        codigoRepo.invalidarCodigos(email, TIPO_CAMBIO_PASSWORD);

        String codigo = String.format("%06d", new SecureRandom().nextInt(1_000_000));

        codigoRepo.save(CodigoVerificacion.builder()
                .email(email)
                .codigo(codigo)
                .tipo(TIPO_CAMBIO_PASSWORD)
                .usado(false)
                .expiraEn(LocalDateTime.now().plusMinutes(10))
                .build());

        emailService.enviarCodigoVerificacion(email, codigo);
        log.info("Código de cambio de password solicitado para: {}", email);
    }

    @Transactional
    public void cambiarPassword(String email, String codigo,
                                String nuevaPassword, String confirmarPassword) {
        if (!nuevaPassword.equals(confirmarPassword)) {
            throw new BadRequestException("Las contraseñas no coinciden");
        }

        CodigoVerificacion cv = codigoRepo
                .findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(email, TIPO_CAMBIO_PASSWORD)
                .orElseThrow(() -> new BadRequestException(
                        "No hay un código activo. Solicita uno nuevo."));

        if (LocalDateTime.now().isAfter(cv.getExpiraEn())) {
            throw new BadRequestException("El código ha expirado. Solicita uno nuevo.");
        }

        if (!cv.getCodigo().equals(codigo)) {
            throw new BadRequestException("Código incorrecto");
        }

        cv.setUsado(true);
        codigoRepo.save(cv);

        Usuario u = getEntidadByEmail(email);
        u.setPassword(passwordEncoder.encode(nuevaPassword));
        usuarioRepository.save(u);

        enviarPasswordCambiadoAsync(u.getEmail(), u.getNombre());
        log.info("Password actualizado exitosamente para: {}", email);
    }

    // ─── Toggle 2FA ──────────────────────────────────────────────────────────

    @Transactional
    public UsuarioDTO toggle2FA(String email, boolean activar) {
        Usuario u = getEntidadByEmail(email);
        u.setDosFactores(activar);
        usuarioRepository.save(u);
        enviar2FAToggleAsync(u.getEmail(), u.getNombre(), activar);
        log.info("2FA {} para: {}", activar ? "activado" : "desactivado", email);
        return toDTO(u);
    }

    // ─── Foto de perfil ─────────────────────────────────────────────────────

    @Transactional
    public UsuarioDTO actualizarFoto(Long id, MultipartFile file) {
        controlAcceso.verificarMismoUsuario(id);
        Usuario u = getEntidadById(id);
        if (u.getFotoPerfil() != null) {
            almacenamiento.eliminarFotoPerfil(id);
        }
        String url = almacenamiento.subirFotoPerfil(file, id);
        u.setFotoPerfil(url);
        return toDTO(usuarioRepository.save(u));
    }

    @Transactional
    public UsuarioDTO eliminarFoto(Long id) {
        controlAcceso.verificarMismoUsuario(id);
        Usuario u = getEntidadById(id);
        if (u.getFotoPerfil() != null) {
            almacenamiento.eliminarFotoPerfil(id);
            u.setFotoPerfil(null);
            usuarioRepository.save(u);
        }
        return toDTO(u);
    }

    // ─── Async helpers ────────────────────────────────────────────────────────

    @Async
    public void enviarPasswordCambiadoAsync(String email, String nombre) {
        try {
            emailService.enviarPasswordCambiado(email, nombre);
        } catch (Exception e) {
            log.warn("No se pudo enviar confirmación a {}: {}", email, e.getMessage());
        }
    }

    @Async
    public void enviar2FAToggleAsync(String email, String nombre, boolean activado) {
        try {
            emailService.enviar2FAToggle(email, nombre, activado);
        } catch (Exception e) {
            log.warn("No se pudo enviar notificación 2FA a {}: {}", email, e.getMessage());
        }
    }

    // ─── Mapper ──────────────────────────────────────────────────────────────

    public UsuarioDTO toDTO(Usuario u) {
        return UsuarioDTO.builder()
                .id(u.getId())
                .nombre(u.getNombre())
                .email(u.getEmail())
                .rol(u.getRol())
                .carrera(u.getCarrera())
                .ciclo(u.getCiclo())
                .ruc(u.getRuc())
                .sector(u.getSector())
                .fotoPerfil(u.getFotoPerfil())
                .activo(u.getActivo())
                .creadoEn(u.getCreadoEn())
                .build();
    }
}