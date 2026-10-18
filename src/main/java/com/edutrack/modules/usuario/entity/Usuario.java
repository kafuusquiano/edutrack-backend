package com.edutrack.modules.usuario.entity;

import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.security.RolPermisos;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Entity
@Table(name = "usuarios")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Usuario extends TenantEntity implements UserDetails {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String email;

    // Nunca se serializa: Usuario viaja anidado en Empresa, Convenio, Notificacion, etc.
    @JsonIgnore
    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    private Rol rol;  

    private String carrera;
    private String ciclo;
    private String ruc;
    private String sector;
    private String fotoPerfil;

    // Empresa a la que pertenece (roles EMPRESA y SUPERVISOR_EMPRESA)
    @ManyToOne
    @JoinColumn(name = "empresa_id")
    private Empresa empresa;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    @Column(nullable = false)
    @Builder.Default
    private Boolean emailVerificado = false;

    @Column(nullable = false)
    @Builder.Default
    private Boolean dosFactores = false;

    @Column(nullable = false)
    @Builder.Default
    private String proveedor = "LOCAL";   // LOCAL | GOOGLE

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    // Los tokens emitidos antes de esta fecha ya no son válidos (cambio o recuperación de contraseña)
    private LocalDateTime passwordCambiadoEn;

    // La cuenta se eliminó a pedido del titular: sus datos personales se anonimizaron (derechos ARCO)
    private LocalDateTime eliminadoEn;

    @PrePersist
    protected void onCreate() { creadoEn = LocalDateTime.now(); }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (rol == null) return List.of();
        // ROLE_X para hasRole() + cada permiso del rol para hasAuthority()
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + rol.name()));
        RolPermisos.de(rol).forEach(p -> authorities.add(new SimpleGrantedAuthority(p.name())));
        return authorities;
    }

    @Override public String getUsername()              { return email;    }
    @Override public String getPassword()              { return password; }
    @Override public boolean isAccountNonExpired()     { return true;     }
    @Override public boolean isAccountNonLocked()      { return true;     }
    @Override public boolean isCredentialsNonExpired() { return true;     }
    @Override public boolean isEnabled()               { return activo;   }
}