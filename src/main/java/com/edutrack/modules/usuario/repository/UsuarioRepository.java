package com.edutrack.modules.usuario.repository;
// Consultas JPA de usuario

import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    boolean existsByEmail(String email);
    List<Usuario> findByRol(Rol rol);
    List<Usuario> findByEmpresaIdAndRol(Long empresaId, Rol rol);
    List<Usuario> findByInstitucionIdAndRolInAndActivoTrue(Long institucionId, java.util.Collection<Rol> roles);
    List<Usuario> findByRolAndActivoTrueOrderByNombre(Rol rol);
    List<Usuario> findByRolAndCarreraAndActivoTrue(Rol rol, String carrera);
    List<Usuario> findByEmailVerificadoFalseAndActivoTrueAndProveedorAndCreadoEnBefore(String proveedor, java.time.LocalDateTime antes);
}