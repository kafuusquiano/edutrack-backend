package com.edutrack.shared.tenant;

// Institución activa en el hilo actual. Sin valor = modo root (ve todas las instituciones).
public final class TenantContext {

    private static final ThreadLocal<Long> ACTUAL = new ThreadLocal<>();

    private TenantContext() {}

    public static Long get() {
        return ACTUAL.get();
    }

    public static void set(Long institucionId) {
        ACTUAL.set(institucionId);
    }

    public static void clear() {
        ACTUAL.remove();
    }
}
