package com.edutrack.modules.convenio.scheduler;

import com.edutrack.common.tenant.TenantContext;
import com.edutrack.modules.auditoria.service.AuditoriaService;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ConvenioVencimientoScheduler {

    private final ConvenioRepository  convenioRepository;
    private final NotificacionService notificacionService;
    private final AuditoriaService    auditoriaService;
    private final UsuarioRepository   usuarioRepository;
    private final InstitucionService  institucionService;

    @Scheduled(cron = "0 0 8 * * *")
    public void verificarConvenios() {
        log.info("=== Scheduler: Verificando convenios por vencer ===");

        // Sin request no hay institución en contexto: se procesa cada una por separado
        // para que convenios, coordinadores y notificaciones no se mezclen entre instituciones
        for (Institucion institucion : institucionService.getActivas()) {
            TenantContext.set(institucion.getId());
            try {
                verificarConveniosDeInstitucion();
            } catch (Exception e) {
                log.error("Scheduler: error en institución {}: {}", institucion.getCodigo(), e.getMessage(), e);
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void verificarConveniosDeInstitucion() {
        LocalDate hoy    = LocalDate.now();
        LocalDate limite = hoy.plusDays(30);
        List<Convenio> todos = convenioRepository.findAll();

        int vencidos  = 0;
        int porVencer = 0;

        for (Convenio c : todos) {

            // ── VENCIDO ──────────────────────────────────────────────────────
            if (c.getFechaFin().isBefore(hoy) &&
                c.getEstado() != EstadoConvenio.VENCIDO) {

                c.setEstado(EstadoConvenio.VENCIDO);
                convenioRepository.save(c);
                vencidos++;

                // Notificar a todos los coordinadores
                usuarioRepository.findByRol(Rol.COORDINADOR).forEach(coord ->
                    notificacionService.notificarConvenioVencimiento(
                        coord.getEmail(),
                        c.getEmpresa().getNombre(),
                        c.getFechaFin().toString(),
                        coord.getId()
                    )
                );

                auditoriaService.registrar(
                    "SISTEMA", "VENCIMIENTO",
                    "Convenio", "Convenio ID " + c.getId() + " marcado como VENCIDO",
                    "scheduler"
                );

            // ── POR VENCER ───────────────────────────────────────────────────
            } else if (!c.getFechaFin().isBefore(hoy) &&
                        c.getFechaFin().isBefore(limite) &&
                        c.getEstado() == EstadoConvenio.VIGENTE) {

                c.setEstado(EstadoConvenio.POR_VENCER);
                convenioRepository.save(c);
                porVencer++;

                // Notificar a la empresa
                String emailContacto = c.getEmpresa().getContactoEmail();
                if (emailContacto != null && !emailContacto.isEmpty()) {
                    // La notificación en plataforma va al administrador de la empresa
                    Long empresaUsuarioId = usuarioRepository
                        .findByEmpresaIdAndRol(c.getEmpresa().getId(), Rol.EMPRESA)
                        .stream().findFirst().map(u -> u.getId()).orElse(null);

                    notificacionService.notificarConvenioVencimiento(
                        emailContacto,
                        c.getEmpresa().getNombre(),
                        c.getFechaFin().toString(),
                        empresaUsuarioId
                    );
                }

                auditoriaService.registrar(
                    "SISTEMA", "ALERTA_VENCIMIENTO",
                    "Convenio", "Convenio ID " + c.getId() + " próximo a vencer: " + c.getFechaFin(),
                    "scheduler"
                );
            }
        }

        log.info("Scheduler institución {}: {} vencidos, {} por vencer",
                TenantContext.get(), vencidos, porVencer);
    }
}