-- =============================================================================
-- V6 — Usuarios y roles (autenticación con base de datos propia)
-- =============================================================================
-- Qué se guarda y qué NO:
--   * password_hash: el hash BCrypt con su prefijo de algoritmo ("{bcrypt}$2a$10$...").
--     NUNCA la contraseña. BCrypt es lento a propósito y lleva la sal incluida: dos
--     usuarios con la misma contraseña tienen hashes distintos.
--     El prefijo {bcrypt} permite migrar a otro algoritmo sin invalidar los hashes
--     existentes (DelegatingPasswordEncoder reconoce cada formato por su prefijo).
--     Mide 68 caracteres; VARCHAR(100) deja margen para algoritmos más largos.
--   * No hay usuarios de ejemplo en la migración: una contraseña conocida en el
--     repositorio llegaría a producción. El primer administrador se crea al arrancar
--     desde variables de entorno (ver AdminInicial).
-- =============================================================================

CREATE TABLE usuarios (
    id            BIGSERIAL     PRIMARY KEY,
    username      VARCHAR(50)   NOT NULL,
    password_hash VARCHAR(100)  NOT NULL,
    nombre        VARCHAR(100)  NOT NULL,
    activo        BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT usuarios_username_uq  UNIQUE (username),
    -- "Ana" y "ana" serían dos cuentas distintas y una fuente de confusión (y de suplantación).
    -- La aplicación normaliza a minúsculas; la base lo garantiza.
    CONSTRAINT usuarios_username_minusculas_ck CHECK (username = lower(username))
);

CREATE TABLE usuario_roles (
    usuario_id BIGINT      NOT NULL,
    rol        VARCHAR(20) NOT NULL,

    PRIMARY KEY (usuario_id, rol),
    CONSTRAINT usuario_roles_usuario_fk FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT usuario_roles_rol_ck     CHECK (rol IN ('ADMIN', 'ALMACEN', 'VENTAS', 'CONSULTA'))
);

COMMENT ON TABLE  usuarios               IS 'Cuentas de acceso a la API';
COMMENT ON COLUMN usuarios.password_hash IS 'Hash BCrypt con prefijo {bcrypt}. Nunca la contraseña en claro.';
