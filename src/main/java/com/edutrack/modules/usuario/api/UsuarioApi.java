package com.edutrack.modules.usuario.api;

import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Usuario para los demás módulos (admin, asistente, auth, calendario, comunicacion, convenio, curriculum, empresa, horas, notificacion, oferta, plataforma, privacidad, reporte, security, seguimiento, solicitud).
 * Otros módulos no usan UsuarioRepository directamente: así el módulo usuario controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class UsuarioApi {

    private final UsuarioRepository repositorio;

    public long countByEmpresaIdAndRolAndActivoTrueAndIdNot(Long empresaId, Rol rol, Long excluirId) {
        return repositorio.countByEmpresaIdAndRolAndActivoTrueAndIdNot(empresaId, rol, excluirId);
    }

    public long countByInstitucionIdAndRolAndActivoTrueAndIdNot(Long institucionId, Rol rol, Long excluirId) {
        return repositorio.countByInstitucionIdAndRolAndActivoTrueAndIdNot(institucionId, rol, excluirId);
    }

    public long countByRolAndActivoTrueAndIdNot(Rol rol, Long excluirId) {
        return repositorio.countByRolAndActivoTrueAndIdNot(rol, excluirId);
    }

    public void delete(Usuario entidad) {
        repositorio.delete(entidad);
    }

    public boolean existsByEmail(String email) {
        return repositorio.existsByEmail(email);
    }

    public List<Usuario> findAll() {
        return repositorio.findAll();
    }

    public Optional<Usuario> findByEmail(String email) {
        return repositorio.findByEmail(email);
    }

    public List<Usuario> findByEmailVerificadoFalseAndActivoTrueAndProveedorAndCreadoEnBefore(String proveedor, java.time.LocalDateTime antes) {
        return repositorio.findByEmailVerificadoFalseAndActivoTrueAndProveedorAndCreadoEnBefore(proveedor, antes);
    }

    public List<Usuario> findByEmpresaIdAndRol(Long empresaId, Rol rol) {
        return repositorio.findByEmpresaIdAndRol(empresaId, rol);
    }

    public Optional<Usuario> findById(Long id) {
        return repositorio.findById(id);
    }

    public List<Usuario> findByInstitucionIdAndRolInAndActivoTrue(Long institucionId, java.util.Collection<Rol> roles) {
        return repositorio.findByInstitucionIdAndRolInAndActivoTrue(institucionId, roles);
    }

    public List<Usuario> findByRol(Rol rol) {
        return repositorio.findByRol(rol);
    }

    public List<Usuario> findByRolAndActivoTrueOrderByNombre(Rol rol) {
        return repositorio.findByRolAndActivoTrueOrderByNombre(rol);
    }

    public void flush() {
        repositorio.flush();
    }

    public Usuario save(Usuario entidad) {
        return repositorio.save(entidad);
    }
}
