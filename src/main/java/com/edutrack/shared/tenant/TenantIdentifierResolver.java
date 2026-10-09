package com.edutrack.shared.tenant;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Indica a Hibernate qué institución filtra cada sesión (@TenantId).
 * Sin TenantContext (login, registro, scheduler, seeder) la sesión es ROOT:
 * no filtra y conserva el institucionId asignado explícitamente a cada entidad.
 */
@Component
public class TenantIdentifierResolver
        implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {

    public static final Long ROOT = -1L;

    @Override
    public Long resolveCurrentTenantIdentifier() {
        Long actual = TenantContext.get();
        return actual != null ? actual : ROOT;
    }

    @Override
    public boolean isRoot(Long tenantId) {
        return ROOT.equals(tenantId);
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
