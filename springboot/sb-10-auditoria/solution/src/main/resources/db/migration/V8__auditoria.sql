-- =============================================================================
-- V8 — Auditoría: quién creó y modificó cada repuesto, y el historial de cambios
-- =============================================================================
-- Dos niveles distintos:
--   1. created_by / updated_by en la propia fila: QUIÉN y CUÁNDO, solo el último cambio.
--      Los llena Spring Data JPA (@CreatedBy, @LastModifiedBy) con el usuario del token.
--   2. repuestos_aud + revision_auditoria: CADA versión del repuesto, con quién la hizo.
--      Las llena Hibernate Envers en la misma transacción que el cambio: si el cambio
--      hace rollback, su registro de auditoría también.
-- =============================================================================

-- 1. Columnas de autoría. Las filas que ya existían no tienen autor conocido: se marcan
--    explícitamente en lugar de inventar uno. Después, NOT NULL para las nuevas.
ALTER TABLE repuestos ADD COLUMN created_by VARCHAR(50);
ALTER TABLE repuestos ADD COLUMN updated_by VARCHAR(50);
UPDATE repuestos SET created_by = 'anterior-a-v8', updated_by = 'anterior-a-v8';
ALTER TABLE repuestos ALTER COLUMN created_by SET NOT NULL;
ALTER TABLE repuestos ALTER COLUMN updated_by SET NOT NULL;

-- 2. Una fila por transacción que modificó entidades auditadas (una "revisión").
CREATE TABLE revision_auditoria (
    id       BIGSERIAL                PRIMARY KEY,
    momento  TIMESTAMP WITH TIME ZONE NOT NULL,
    usuario  VARCHAR(50)              NOT NULL
);

-- 3. Una fila por cada versión de cada repuesto. revtype: 0 alta, 1 modificación, 2 baja.
--    Sin NOT NULL en los datos: en una baja se guardan los últimos valores (store_data_at_delete),
--    pero la tabla debe aceptar lo que Envers escriba.
--    Sin FK hacia repuestos: el historial de un repuesto eliminado debe sobrevivir a su borrado.
CREATE TABLE repuestos_aud (
    id          BIGINT         NOT NULL,
    rev         BIGINT         NOT NULL,
    revtype     SMALLINT,
    codigo      VARCHAR(50),
    descripcion VARCHAR(200),
    division    VARCHAR(50),
    marca       VARCHAR(100),
    precio      NUMERIC(12, 2),
    stock       INTEGER,
    CONSTRAINT repuestos_aud_pk  PRIMARY KEY (id, rev),
    CONSTRAINT repuestos_aud_rev_fk FOREIGN KEY (rev) REFERENCES revision_auditoria (id)
);

CREATE INDEX repuestos_aud_rev_idx ON repuestos_aud (rev);

COMMENT ON TABLE repuestos_aud      IS 'Historial de versiones de cada repuesto (Hibernate Envers)';
COMMENT ON TABLE revision_auditoria IS 'Quién y cuándo, por transacción';
