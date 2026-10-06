package com.edutrack.modules.auth.service;
// Cuentas registradas por la propia persona que nunca verificaron su email
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Evita que una cuenta sin verificar "ocupe" un email para siempre: si alguien registra el correo
 * de otra persona, el dueño real puede registrarse igual (se reemplaza la cuenta pendiente) y,
 * si nadie la verifica, se elimina a los {@value #DIAS_VALIDEZ} días.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CuentasPendientes {

    public static final int DIAS_VALIDEZ = 7;

    private final UsuarioRepository   usuarioRepository;
    private final EmpresaRepository   empresaRepository;
    private final ConvenioRepository  convenioRepository;
    private final SolicitudRepository solicitudRepository;

    /** Autorregistro nunca verificado (las invitaciones pendientes NO entran: están inactivas). */
    public static boolean sinVerificar(Usuario u) {
        return !Boolean.TRUE.equals(u.getEmailVerificado())
                && Boolean.TRUE.equals(u.getActivo())
                && "LOCAL".equals(u.getProveedor());
    }

    /** Elimina la cuenta y su empresa (si la creó al registrarse y todavía no tiene actividad). */
    public void eliminar(Usuario u) {
        Empresa empresa = u.getEmpresa();
        usuarioRepository.delete(u);
        usuarioRepository.flush();
        if (empresa != null && convenioRepository.findByEmpresaId(empresa.getId()).isEmpty()
                && solicitudRepository.findByEmpresaId(empresa.getId()).isEmpty()) {
            empresaRepository.delete(empresa);
            empresaRepository.flush();   // antes de que el registro inserte otra con el mismo RUC
        }
        log.info("Cuenta sin verificar eliminada (id {})", u.getId());
    }

    // Todos los días a las 03:30: sin petición no hay institución en contexto, así que ve todas
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void eliminarAntiguas() {
        var antiguas = usuarioRepository.findByEmailVerificadoFalseAndActivoTrueAndProveedorAndCreadoEnBefore(
                "LOCAL", LocalDateTime.now().minusDays(DIAS_VALIDEZ));
        antiguas.forEach(this::eliminar);
        if (!antiguas.isEmpty()) log.info("Limpieza: {} cuentas sin verificar eliminadas", antiguas.size());
    }
}
