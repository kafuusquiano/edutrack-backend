package com.edutrack.common.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

// Base de toda entidad que pertenece a una institución: Hibernate filtra y asigna institucion_id
@MappedSuperclass
@Getter
@Setter
public abstract class TenantEntity {

    @TenantId
    @Column(name = "institucion_id", nullable = false, updatable = false)
    private Long institucionId;
}
