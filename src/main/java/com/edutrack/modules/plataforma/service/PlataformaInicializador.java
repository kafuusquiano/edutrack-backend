package com.edutrack.modules.plataforma.service;
// Crea la primera cuenta de plataforma al arrancar, si no existe ninguna y está configurada
import com.edutrack.modules.auth.service.InvitacionService;
import com.edutrack.modules.institucion.repository.InstitucionRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * PLATAFORMA_ADMIN_EMAIL: correo del dueño del servicio.
 * PLATAFORMA_ADMIN_PASSWORD (solo para desarrollo local): crea la cuenta ya activa con esa contraseña.
 * Sin contraseña (producción) se envía una invitación por correo para que elija la suya.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlataformaInicializador implements ApplicationRunner {

    private final UsuarioRepository     usuarioRepository;
    private final InstitucionRepository institucionRepository;
    private final InvitacionService     invitacionService;
    private final PasswordEncoder       passwordEncoder;

    @Value("${app.plataforma.admin-email:}")
    private String email;

    @Value("${app.plataforma.admin-nombre:Administración EduTrack}")
    private String nombre;

    @Value("${app.plataforma.admin-password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (email == null || email.isBlank() || !usuarioRepository.findByRol(Rol.PLATAFORMA).isEmpty()) return;
        var institucion = institucionRepository.findFirstByEsPlataformaTrue().orElse(null);
        if (institucion == null) {
            log.warn("No existe la institución interna de la plataforma (migración V11)");
            return;
        }
        if (usuarioRepository.existsByEmail(email.trim().toLowerCase())) {
            log.warn("PLATAFORMA_ADMIN_EMAIL ya pertenece a otra cuenta: no se creó la cuenta de plataforma");
            return;
        }
        if (password != null && !password.isBlank()) {
            Usuario u = Usuario.builder()
                    .nombre(nombre).email(email.trim().toLowerCase())
                    .password(passwordEncoder.encode(password))
                    .rol(Rol.PLATAFORMA).activo(true).emailVerificado(true).dosFactores(false).proveedor("LOCAL")
                    .build();
            u.setInstitucionId(institucion.getId());
            usuarioRepository.save(u);
            log.info("Cuenta de plataforma creada (activa)");
        } else {
            invitacionService.invitar(nombre, email, Rol.PLATAFORMA, null, "EduTrack", institucion.getId());
            log.info("Cuenta de plataforma creada: se envió la invitación por correo");
        }
    }
}
