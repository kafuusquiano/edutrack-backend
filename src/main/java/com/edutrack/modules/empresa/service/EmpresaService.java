package com.edutrack.modules.empresa.service;
// Lógica de negocio de empresas
import com.edutrack.shared.exception.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.empresa.dto.MiembroEmpresaDTO;
import com.edutrack.modules.usuario.service.InvitacionService;
import com.edutrack.modules.auth.dto.InvitacionRequestDTO;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.modules.empresa.dto.EmpresaDTO;
import com.edutrack.modules.empresa.dto.EmpresaRequestDTO;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

// Cada operación es atómica: si un paso falla (p. ej. al emitir la constancia o notificar),
// no quedan cambios a medias en la base de datos
@Transactional
@Service
@RequiredArgsConstructor
public class EmpresaService {

    private final EmpresaRepository empresaRepository;
    private final UsuarioApi usuarioApi;
    private final InvitacionService invitacionService;

    public List<EmpresaDTO> getAll() {
        return empresaRepository.findByActivaTrue().stream().map(EmpresaDTO::de).toList();
    }

    public EmpresaDTO getById(Long id) {
        return EmpresaDTO.de(getEntidad(id));
    }

    public EmpresaDTO getMiEmpresa(Long usuarioId) {
        return EmpresaDTO.de(getEntidadDeUsuario(usuarioId));
    }

    public EmpresaDTO updateMiEmpresa(Long usuarioId, EmpresaRequestDTO datos) {
        return update(getEntidadDeUsuario(usuarioId).getId(), datos);
    }

    public EmpresaDTO create(EmpresaRequestDTO datos) {
        if (datos.getNombre() == null || datos.getNombre().isBlank()) {
            throw new BadRequestException("El nombre de la empresa es obligatorio");
        }
        if (datos.getRuc() != null && empresaRepository.existsByRuc(datos.getRuc())) {
            throw new BadRequestException("Ya existe una empresa con ese RUC");
        }
        Empresa empresa = Empresa.builder()
                .nombre(datos.getNombre())
                .ruc(datos.getRuc())
                .sector(datos.getSector())
                .direccion(datos.getDireccion())
                .telefono(datos.getTelefono())
                .contactoNombre(datos.getContactoNombre())
                .contactoEmail(datos.getContactoEmail())
                .activa(true)
                .build();
        return EmpresaDTO.de(empresaRepository.save(empresa));
    }

    // Actualización parcial: solo cambia los campos enviados (el RUC no se modifica)
    public EmpresaDTO update(Long id, EmpresaRequestDTO datos) {
        Empresa empresa = getEntidad(id);
        if (datos.getNombre()         != null) empresa.setNombre(datos.getNombre());
        if (datos.getSector()         != null) empresa.setSector(datos.getSector());
        if (datos.getDireccion()      != null) empresa.setDireccion(datos.getDireccion());
        if (datos.getTelefono()       != null) empresa.setTelefono(datos.getTelefono());
        if (datos.getContactoNombre() != null) empresa.setContactoNombre(datos.getContactoNombre());
        if (datos.getContactoEmail()  != null) empresa.setContactoEmail(datos.getContactoEmail());
        return EmpresaDTO.de(empresaRepository.save(empresa));
    }

    // ─── Supervisores de la empresa ───────────────────────────────────────────

    public List<MiembroEmpresaDTO> getSupervisores(Long usuarioId) {
        Empresa empresa = getEntidadDeUsuario(usuarioId);
        return usuarioApi.findByEmpresaIdAndRol(empresa.getId(), Rol.SUPERVISOR_EMPRESA)
                .stream().map(MiembroEmpresaDTO::de).toList();
    }

    public MiembroEmpresaDTO invitarSupervisor(Long usuarioId, InvitacionRequestDTO datos) {
        Empresa empresa = getEntidadDeUsuario(usuarioId);
        Usuario supervisor = invitacionService.invitar(
                datos.getNombre(), datos.getEmail(), Rol.SUPERVISOR_EMPRESA, empresa, empresa.getNombre());
        return MiembroEmpresaDTO.de(supervisor);
    }

    /** Activa o desactiva a un supervisor de la propia empresa (un invitado pendiente no se puede activar así). */
    public MiembroEmpresaDTO toggleSupervisor(Long usuarioId, Long supervisorId) {
        Empresa empresa = getEntidadDeUsuario(usuarioId);
        Usuario supervisor = usuarioApi.findById(supervisorId)
                .filter(u -> u.getRol() == Rol.SUPERVISOR_EMPRESA && u.getEmpresa() != null
                        && u.getEmpresa().getId().equals(empresa.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Supervisor no encontrado en tu empresa"));
        if (InvitacionService.esPendiente(supervisor)) {
            throw new BadRequestException("El supervisor aún no activó su cuenta desde la invitación");
        }
        supervisor.setActivo(!supervisor.getActivo());
        return MiembroEmpresaDTO.de(usuarioApi.save(supervisor));
    }

    public void delete(Long id) {
        Empresa empresa = getEntidad(id);
        empresa.setActiva(false);
        empresaRepository.save(empresa);
    }

    private Empresa getEntidad(Long id) {
        return empresaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada"));
    }

    private Empresa getEntidadDeUsuario(Long usuarioId) {
        Empresa empresa = usuarioApi.findById(usuarioId)
                .map(Usuario::getEmpresa)
                .orElse(null);
        if (empresa == null) throw new ResourceNotFoundException("Empresa no encontrada para este usuario");
        return empresa;
    }
}
