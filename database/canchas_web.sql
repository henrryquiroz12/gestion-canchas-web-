-- ============================================================
-- FREDY QUEEN SOCCER — Base de datos: canchas_web (Normalizada RBAC)
-- ============================================================
-- Versión:       2.0 (Normalizada: personas, roles, usuarios, usuario_roles)
-- Motor:         MySQL 8.0+
-- Charset:       utf8mb4 / utf8mb4_0900_ai_ci
-- Zona horaria:  America/Lima (interpretación en capa Java)
--
-- NEGOCIO:
--   Empresa: Fredy Queen Soccer — Trujillo, Perú.
--   RBAC: Administrador y Cliente.
--   El usuario Administrador puede operar simultáneamente como Cliente.
--   Normalización:
--     - `personas`: Datos personales (nombres, apellido_paterno, apellido_materno, dni, email, etc.)
--     - `usuarios`: Credenciales y seguridad (apodo, usuario, password, activo, persona_id)
--     - `roles`: Catálogo RBAC (ROLE_ADMIN, ROLE_CLIENTE)
--     - `usuario_roles`: Asociación N:M de roles por usuario
-- ============================================================

DROP DATABASE IF EXISTS canchas_web;
CREATE DATABASE canchas_web
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE canchas_web;

-- ============================================================
-- TABLA 1: configuracion_negocio
-- ============================================================
CREATE TABLE configuracion_negocio (
    id                       SMALLINT     NOT NULL,
    nombre_empresa           VARCHAR(100) NOT NULL,
    ciudad                   VARCHAR(80),
    direccion                VARCHAR(200),
    telefono                 VARCHAR(9)   NOT NULL,
    email_contacto           VARCHAR(100) NOT NULL,
    hora_apertura_default    TIME         NOT NULL,
    hora_cierre_default      TIME         NOT NULL,
    hora_inicio_iluminacion  TIME         NOT NULL,
    recargo_iluminacion      DECIMAL(8,2) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT chk_config_singleton CHECK (id = 1),
    CONSTRAINT chk_config_telefono CHECK (telefono REGEXP '^9[0-9]{8}$'),
    CONSTRAINT chk_config_recargo CHECK (recargo_iluminacion >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 2: personas (Datos personales del cliente / administrador)
-- ============================================================
CREATE TABLE personas (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    nombres           VARCHAR(50)  NOT NULL,
    apellido_paterno  VARCHAR(50)  NOT NULL,
    apellido_materno  VARCHAR(50)  NOT NULL,
    dni               VARCHAR(8)   NULL,
    email             VARCHAR(100) NULL,
    telefono          VARCHAR(9)   NULL,
    direccion         VARCHAR(150) NULL,
    genero            VARCHAR(20)  NOT NULL DEFAULT 'PREFER_NOT_TO_SAY',
    departamento      VARCHAR(50)  NULL,
    provincia         VARCHAR(80)  NULL,
    fecha_registro    DATE         NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_persona_dni (dni),
    UNIQUE KEY uk_persona_email (email),
    INDEX idx_persona_nombres (nombres, apellido_paterno),
    CONSTRAINT chk_persona_nombres CHECK (REGEXP_LIKE(nombres, '\\A\\p{L}[\\p{L}\\p{M}]*( +\\p{L}[\\p{L}\\p{M}]*)*\\z', 'c')),
    CONSTRAINT chk_persona_apellido_paterno CHECK (CHAR_LENGTH(apellido_paterno) = 0 OR REGEXP_LIKE(apellido_paterno, '\\A\\p{L}[\\p{L}\\p{M}]*( +\\p{L}[\\p{L}\\p{M}]*)*\\z', 'c')),
    CONSTRAINT chk_persona_apellido_materno CHECK (CHAR_LENGTH(apellido_materno) = 0 OR REGEXP_LIKE(apellido_materno, '\\A\\p{L}[\\p{L}\\p{M}]*( +\\p{L}[\\p{L}\\p{M}]*)*\\z', 'c')),
    CONSTRAINT chk_persona_dni CHECK (dni IS NULL OR (CHAR_LENGTH(dni) = 8 AND NOT REGEXP_LIKE(dni, '[^0-9]', 'c'))),
    CONSTRAINT chk_persona_telefono CHECK (telefono IS NULL OR telefono REGEXP '^9[0-9]{8}$'),
    CONSTRAINT chk_persona_genero CHECK (genero IN ('MALE', 'FEMALE', 'PREFER_NOT_TO_SAY'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 3: roles (RBAC)
-- ============================================================
CREATE TABLE roles (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    nombre      VARCHAR(50)  NOT NULL,
    descripcion VARCHAR(100) NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_rol_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 4: usuarios (Credenciales estrictas y relación normalizada)
-- ============================================================
CREATE TABLE usuarios (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    persona_id  BIGINT       NOT NULL,
    apodo       VARCHAR(50)  NULL,
    usuario     VARCHAR(50)  NOT NULL,
    password    VARCHAR(255) NOT NULL,
    activo      BIT(1)       NOT NULL DEFAULT 1,

    PRIMARY KEY (id),
    UNIQUE KEY uk_usuario_persona (persona_id),
    UNIQUE KEY uk_usuario_usuario (usuario),
    CONSTRAINT fk_usuario_persona
        FOREIGN KEY (persona_id) REFERENCES personas (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 5: usuario_roles (Asignación RBAC)
-- ============================================================
CREATE TABLE usuario_roles (
    usuario_id  BIGINT NOT NULL,
    rol_id      BIGINT NOT NULL,

    PRIMARY KEY (usuario_id, rol_id),
    INDEX idx_usuario_roles_rol (rol_id, usuario_id),
    CONSTRAINT fk_usuario_roles_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_usuario_roles_rol
        FOREIGN KEY (rol_id) REFERENCES roles (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 6: canchas
-- ============================================================
CREATE TABLE canchas (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    nombre       VARCHAR(80)  NOT NULL,
    tipo         VARCHAR(20)  NOT NULL,
    precio_hora  DECIMAL(8,2) NOT NULL,
    descripcion  VARCHAR(255),
    imagen_url   VARCHAR(255),
    disponible   BIT(1)       NOT NULL DEFAULT 1,

    PRIMARY KEY (id),
    CONSTRAINT chk_cancha_tipo   CHECK (tipo IN ('NORMAL', 'GRANDE')),
    CONSTRAINT chk_cancha_precio CHECK (precio_hora > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 7: horario_operacion_dia
-- ============================================================
CREATE TABLE horario_operacion_dia (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    fecha                 DATE         NOT NULL,
    hora_apertura         TIME,
    hora_cierre           TIME,
    cerrado               BIT(1)       NOT NULL DEFAULT 0,
    motivo                VARCHAR(200),
    fecha_actualizacion   DATETIME     NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_horario_fecha (fecha),
    CONSTRAINT chk_horario_coherencia CHECK (
        (cerrado = 1)
        OR
        (cerrado = 0 AND hora_apertura IS NOT NULL AND hora_cierre IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 8: bloqueo_cancha
-- ============================================================
CREATE TABLE bloqueo_cancha (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    cancha_id       BIGINT       NOT NULL,
    fecha           DATE         NOT NULL,
    hora_inicio     TIME         NOT NULL,
    motivo          VARCHAR(200),
    activo          BIT(1)       NOT NULL DEFAULT 1,
    fecha_creacion  DATETIME     NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_bloqueo_slot (cancha_id, fecha, hora_inicio),
    CONSTRAINT fk_bloqueo_cancha
        FOREIGN KEY (cancha_id) REFERENCES canchas (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 9: alquileres
-- ============================================================
CREATE TABLE alquileres (
    id                              BIGINT       NOT NULL AUTO_INCREMENT,
    cliente_id                      BIGINT       NOT NULL,
    cancha_id                       BIGINT       NOT NULL,
    fecha_alquiler                  DATE         NOT NULL,
    hora_inicio                     TIME         NOT NULL,
    hora_fin                        TIME         NOT NULL,
    estado                          VARCHAR(20)  NOT NULL DEFAULT 'PENDIENTE',
    metodo_pago                     VARCHAR(20)  NOT NULL,
    precio_base_aplicado            DECIMAL(8,2) NOT NULL,
    recargo_iluminacion_aplicado    DECIMAL(8,2) NOT NULL DEFAULT 0.00,
    monto_total                     DECIMAL(8,2) NOT NULL,
    fecha_creacion                  DATETIME     NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT fk_alquiler_cliente
        FOREIGN KEY (cliente_id) REFERENCES usuarios (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_alquiler_cancha
        FOREIGN KEY (cancha_id) REFERENCES canchas (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_alquiler_estado CHECK (
        estado IN ('PENDIENTE', 'CONFIRMADO', 'CANCELADO', 'COMPLETADO')
    ),
    CONSTRAINT chk_alquiler_metodo_pago CHECK (
        metodo_pago IN ('EFECTIVO', 'YAPE', 'PLIN', 'TRANSFERENCIA', 'TARJETA')
    ),
    CONSTRAINT chk_alquiler_precio_base CHECK (precio_base_aplicado >= 0),
    CONSTRAINT chk_alquiler_recargo     CHECK (recargo_iluminacion_aplicado >= 0),
    CONSTRAINT chk_alquiler_monto       CHECK (monto_total >= 0),
    INDEX idx_alquiler_slot             (cancha_id, fecha_alquiler, hora_inicio, estado),
    INDEX idx_alquiler_cliente_fecha    (cliente_id, fecha_alquiler),
    INDEX idx_alquiler_fecha_estado     (fecha_alquiler, estado)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 10: facturas
-- ============================================================
-- Pagos en línea Checkout Pro Orders, separado del estado de alquiler.
CREATE TABLE reservation_payments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    provider_order_id VARCHAR(80) NULL,
    idempotency_key CHAR(36) NOT NULL,
    amount DECIMAL(8,2) NOT NULL,
    status VARCHAR(24) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    paid_at DATETIME(6) NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_reservation_payment_reservation UNIQUE (reservation_id),
    CONSTRAINT uk_reservation_payment_order UNIQUE (provider_order_id),
    CONSTRAINT uk_reservation_payment_idempotency UNIQUE (idempotency_key),
    INDEX idx_reservation_payment_expiration (status, expires_at),
    CONSTRAINT fk_reservation_payment_reservation FOREIGN KEY (reservation_id)
        REFERENCES alquileres(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE facturas (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    alquiler_id      BIGINT       NOT NULL,
    numero_factura   VARCHAR(20)  NULL,
    fecha_emision    DATETIME     NOT NULL,
    monto_total      DECIMAL(8,2) NOT NULL,
    estado           VARCHAR(20)  NOT NULL DEFAULT 'EMITIDA',

    PRIMARY KEY (id),
    UNIQUE KEY uk_factura_numero   (numero_factura),
    UNIQUE KEY uk_factura_alquiler (alquiler_id),
    CONSTRAINT fk_factura_alquiler
        FOREIGN KEY (alquiler_id) REFERENCES alquileres (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_factura_estado CHECK (estado IN ('EMITIDA', 'ANULADA')),
    CONSTRAINT chk_factura_monto  CHECK (monto_total >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 11: torneos
-- ============================================================
CREATE TABLE torneos (
    id                      BIGINT         NOT NULL AUTO_INCREMENT,
    nombre                  VARCHAR(150)   NOT NULL,
    slug                    VARCHAR(150)   NOT NULL,
    descripcion             TEXT,
    formato                 VARCHAR(100)   NULL,
    precio_por_equipo       DECIMAL(10,2)  NOT NULL DEFAULT 0.00,
    fecha_inicio            DATE           NULL,
    fecha_fin               DATE           NULL,
    cupos_maximos           INT            NULL,
    inscripciones_abiertas  BIT(1)         NOT NULL DEFAULT 1,
    estado                  VARCHAR(30)    NOT NULL DEFAULT 'ACTIVO',
    fecha_creacion          DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    UNIQUE KEY uk_torneo_slug (slug),
    CONSTRAINT chk_torneo_precio CHECK (precio_por_equipo >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- TABLA 12: inscripciones_torneo
-- ============================================================
CREATE TABLE inscripciones_torneo (
    id                  BIGINT         NOT NULL AUTO_INCREMENT,
    torneo_id           BIGINT         NOT NULL,
    cliente_id          BIGINT         NOT NULL,
    nombre_equipo       VARCHAR(150)   NOT NULL,
    monto_aplicado      DECIMAL(10,2)  NOT NULL,
    estado              VARCHAR(30)    NOT NULL,
    fecha_inscripcion   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    UNIQUE KEY uk_inscripcion_cliente (torneo_id, cliente_id),
    UNIQUE KEY uk_inscripcion_equipo  (torneo_id, nombre_equipo),
    CONSTRAINT fk_inscripcion_torneo
        FOREIGN KEY (torneo_id) REFERENCES torneos (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_inscripcion_cliente
        FOREIGN KEY (cliente_id) REFERENCES usuarios (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_inscripcion_estado CHECK (
        estado IN ('CONFIRMADA', 'PENDIENTE_PAGO', 'CANCELADA')
    ),
    CONSTRAINT chk_inscripcion_monto CHECK (monto_aplicado >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ============================================================
-- DATOS ESTRUCTURALES INICIALES
-- ============================================================
INSERT INTO configuracion_negocio (
    id, nombre_empresa, ciudad, direccion, telefono, email_contacto,
    hora_apertura_default, hora_cierre_default,
    hora_inicio_iluminacion, recargo_iluminacion
) VALUES (
    1, 'Fredy Queen Soccer', 'Trujillo', 'Trujillo, Perú', '949356493', 'freddyquinnsoccer@gmail.com',
    '07:00:00', '00:00:00',
    '18:00:00', 20.00
);

INSERT INTO canchas (id, nombre, tipo, precio_hora, descripcion, imagen_url, disponible) VALUES
    (1,  'Cancha 1',  'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-01/cover.jpg',  1),
    (2,  'Cancha 2',  'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-02/cover.jpg',  1),
    (3,  'Cancha 3',  'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-03/cover.jpg',  1),
    (4,  'Cancha 4',  'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-04/cover.jpg',  1),
    (5,  'Cancha 5',  'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-05/cover.jpg',  1),
    (6,  'Cancha 6',  'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-06/cover.jpg',  1),
    (7,  'Cancha 7',  'GRANDE', 60.00, 'Fútbol 7 · Grass Sintético', '/images/courts/court-07/cover.jpeg', 1),
    (8,  'Cancha 8',  'GRANDE', 60.00, 'Fútbol 7 · Grass Sintético', '/images/courts/court-08/cover.jpg',  1),
    (9,  'Cancha 9',  'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-09/cover.jpeg', 1),
    (10, 'Cancha 10', 'NORMAL', 40.00, 'Fútbol 6 · Grass Sintético', '/images/courts/court-10/cover.jpeg', 1);

INSERT INTO torneos (
    id, nombre, slug, descripcion, formato, precio_por_equipo,
    fecha_inicio, fecha_fin, cupos_maximos, inscripciones_abiertas, estado, fecha_creacion
) VALUES
    (1, 'Torneo de Bienvenida', 'torneo-bienvenida',
     'Torneo inaugural gratuito para dar la bienvenida a los equipos de Trujillo. Demuestra el talento de tu equipo y compite en el mejor ambiente deportivo.',
     NULL, 0.00, NULL, NULL, NULL, 1, 'ACTIVO', NOW()),
    (2, 'Copa Fredy Queen', 'copa-fredy-queen',
     'El torneo estelar de Fredy Queen Soccer. Premios para los mejores equipos y una experiencia competitiva de alto nivel en nuestras canchas sintéticas.',
     NULL, 280.00, NULL, NULL, NULL, 1, 'ACTIVO', NOW());

-- ============================================================
-- ROLES INICIALES (RBAC)
-- ============================================================
INSERT INTO roles (id, nombre, descripcion) VALUES
    (1, 'ROLE_ADMIN', 'Administrador General del Sistema'),
    (2, 'ROLE_CLIENTE', 'Cliente de la Plataforma');

-- ============================================================
-- ADMINISTRADOR INICIAL (Marlon Quipuzco Vargas)
-- ============================================================
INSERT INTO personas (
    id, nombres, apellido_paterno, apellido_materno, dni, email,
    telefono, direccion, genero, departamento, provincia, fecha_registro
) VALUES (
    1, 'Marlon', 'Quipuzco', 'Vargas', '70000001', 'mark2026@fredyqueensoccer.com',
    '949356493', 'Trujillo, Perú', 'MALE', 'LA_LIBERTAD', 'Trujillo', CURDATE()
);

-- Contraseña encriptada BCrypt de 'Proyectoweb2026'
INSERT INTO usuarios (id, persona_id, apodo, usuario, password, activo) VALUES
    (1, 1, 'Mark', 'Mark2026', '$2a$10$jeHX8uTiYT3uQc4uHXF4rO9DtY15MGT8Ks77TmPFpt0IxzDZab0a6', 1);

-- Marlon tiene permisos tanto de Administrador como de Cliente
INSERT INTO usuario_roles (usuario_id, rol_id) VALUES
    (1, 1), -- ROLE_ADMIN
    (1, 2); -- ROLE_CLIENTE

-- ============================================================
-- VISTAS DE CONSULTA NORMALIZADAS
-- ============================================================

DROP VIEW IF EXISTS vw_clientes;
CREATE VIEW vw_clientes AS
SELECT 
    u.id,
    p.dni,
    u.usuario AS username,
    CONCAT(p.nombres, ' ', p.apellido_paterno, ' ', p.apellido_materno) AS nombre_completo,
    p.email,
    p.telefono,
    p.direccion,
    p.genero,
    p.departamento,
    p.provincia,
    u.activo,
    p.fecha_registro
FROM usuarios u
JOIN personas p ON u.persona_id = p.id
JOIN usuario_roles ur ON u.id = ur.usuario_id
JOIN roles r ON ur.rol_id = r.id
WHERE r.nombre = 'ROLE_CLIENTE';

DROP VIEW IF EXISTS vw_administradores;
CREATE VIEW vw_administradores AS
SELECT 
    u.id,
    u.usuario AS username,
    CONCAT(p.nombres, ' ', p.apellido_paterno, ' ', p.apellido_materno) AS nombre_completo,
    p.email,
    p.telefono,
    p.genero,
    u.activo,
    p.fecha_registro
FROM usuarios u
JOIN personas p ON u.persona_id = p.id
JOIN usuario_roles ur ON u.id = ur.usuario_id
JOIN roles r ON ur.rol_id = r.id
WHERE r.nombre = 'ROLE_ADMIN';
