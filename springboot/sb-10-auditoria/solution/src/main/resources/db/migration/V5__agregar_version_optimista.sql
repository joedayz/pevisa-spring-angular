-- =============================================================================
-- V5 — Columna de versión para bloqueo optimista
-- =============================================================================
-- Problema ("actualización perdida"): Ana y Luis abren el mismo repuesto.
-- Ana cambia el precio y guarda. Luis cambia el stock y guarda: su formulario
-- todavía trae el precio viejo, así que el cambio de Ana se pierde en silencio.
--
-- Solución: cada UPDATE incrementa `version` y solo se aplica si la versión en la
-- base sigue siendo la que se leyó (UPDATE ... WHERE id = ? AND version = ?).
-- Si no coincide, nadie pierde datos: se rechaza con 409 y se recarga.
--
-- DEFAULT 0 hace que las filas existentes queden con versión 0 sin una
-- migración de datos aparte.
-- =============================================================================

ALTER TABLE repuestos
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
