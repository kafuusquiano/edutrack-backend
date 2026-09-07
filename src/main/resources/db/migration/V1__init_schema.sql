        -- Creación del esquema inicial de EduTrack
        -- Tablas: usuarios, roles, empresas, convenios, solicitudes, horas, documentos, evaluaciones, notificaciones, auditoria
        CREATE TABLE usuarios (
            id          BIGINT AUTO_INCREMENT PRIMARY KEY,
            nombre      VARCHAR(100) NOT NULL,
            email       VARCHAR(100) NOT NULL UNIQUE,
            password    VARCHAR(255) NOT NULL,
            rol         ENUM('ESTUDIANTE','EMPRESA','COORDINADOR') NOT NULL,
            carrera     VARCHAR(100),
            ciclo       VARCHAR(20),
            ruc         VARCHAR(11),
            sector      VARCHAR(100),
            activo      BOOLEAN NOT NULL DEFAULT TRUE,
            creado_en   DATETIME
        );

        CREATE TABLE empresas (
            id               BIGINT AUTO_INCREMENT PRIMARY KEY,
            nombre           VARCHAR(150) NOT NULL,
            ruc              VARCHAR(11) UNIQUE,
            sector           VARCHAR(100),
            direccion        VARCHAR(200),
            telefono         VARCHAR(20),
            contacto_nombre  VARCHAR(100),
            contacto_email   VARCHAR(100),
            usuario_id       BIGINT,
            activa           BOOLEAN NOT NULL DEFAULT TRUE,
            creado_en        DATETIME,
            FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
        );

        CREATE TABLE convenios (
            id           BIGINT AUTO_INCREMENT PRIMARY KEY,
            empresa_id   BIGINT NOT NULL,
            descripcion  VARCHAR(255) NOT NULL,
            fecha_inicio DATE NOT NULL,
            fecha_fin    DATE NOT NULL,
            estado       ENUM('VIGENTE','POR_VENCER','VENCIDO') NOT NULL DEFAULT 'VIGENTE',
            creado_en    DATETIME,
            FOREIGN KEY (empresa_id) REFERENCES empresas(id)
        );

        CREATE TABLE solicitudes (
            id             BIGINT AUTO_INCREMENT PRIMARY KEY,
            estudiante_id  BIGINT NOT NULL,
            empresa_id     BIGINT NOT NULL,
            convenio_id    BIGINT,
            fecha_inicio   DATE NOT NULL,
            fecha_fin      DATE NOT NULL,
            descripcion    TEXT,
            estado         ENUM('PENDIENTE','APROBADA','RECHAZADA','EN_CURSO','FINALIZADA') NOT NULL DEFAULT 'PENDIENTE',
            evaluada       BOOLEAN DEFAULT FALSE,
            creado_en      DATETIME,
            FOREIGN KEY (estudiante_id) REFERENCES usuarios(id),
            FOREIGN KEY (empresa_id)    REFERENCES empresas(id),
            FOREIGN KEY (convenio_id)   REFERENCES convenios(id)
        );

        CREATE TABLE registro_horas (
            id            BIGINT AUTO_INCREMENT PRIMARY KEY,
            solicitud_id  BIGINT NOT NULL,
            fecha         DATE NOT NULL,
            horas         INT NOT NULL,
            descripcion   TEXT,
            creado_en     DATETIME,
            FOREIGN KEY (solicitud_id) REFERENCES solicitudes(id)
        );

        CREATE TABLE documentos (
            id            BIGINT AUTO_INCREMENT PRIMARY KEY,
            solicitud_id  BIGINT NOT NULL,
            tipo          ENUM('CARTA_PRESENTACION','CONVENIO','INFORME_FINAL','OTRO') NOT NULL,
            nombre        VARCHAR(255) NOT NULL,
            url           VARCHAR(500) NOT NULL,
            public_id     VARCHAR(255),
            fecha_subida  DATETIME,
            FOREIGN KEY (solicitud_id) REFERENCES solicitudes(id)
        );

        CREATE TABLE evaluaciones (
            id               BIGINT AUTO_INCREMENT PRIMARY KEY,
            solicitud_id     BIGINT NOT NULL,
            tipo             ENUM('EMPRESA_A_ESTUDIANTE','ESTUDIANTE_A_EMPRESA') NOT NULL,
            puntualidad      INT,
            responsabilidad  INT,
            trabajo_equipo   INT,
            conocimientos    INT,
            comunicacion     INT,
            comentario       TEXT,
            creado_en        DATETIME,
            FOREIGN KEY (solicitud_id) REFERENCES solicitudes(id)
        );

        CREATE TABLE notificaciones (
            id          BIGINT AUTO_INCREMENT PRIMARY KEY,
            usuario_id  BIGINT NOT NULL,
            titulo      VARCHAR(200) NOT NULL,
            mensaje     TEXT NOT NULL,
            tipo        VARCHAR(20) DEFAULT 'INFO',
            leida       BOOLEAN DEFAULT FALSE,
            creado_en   DATETIME,
            FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
        );

        CREATE TABLE log_auditoria (
            id       BIGINT AUTO_INCREMENT PRIMARY KEY,
            usuario  VARCHAR(100),
            accion   VARCHAR(100),
            entidad  VARCHAR(100),
            detalle  TEXT,
            ip       VARCHAR(50),
            fecha    DATETIME
        );