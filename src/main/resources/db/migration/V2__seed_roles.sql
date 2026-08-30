    -- Inserción de roles iniciales: ESTUDIANTE, EMPRESA, COORDINADOR
    -- Usuario coordinador por defecto para pruebas
    INSERT INTO usuarios (nombre, email, password, rol, activo, creado_en)
    VALUES (
        'Coordinador EduTrack',
        'coordinador@edutrack.com',
        '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', -- password: admin123
        'COORDINADOR',
        TRUE,
        NOW()
    );