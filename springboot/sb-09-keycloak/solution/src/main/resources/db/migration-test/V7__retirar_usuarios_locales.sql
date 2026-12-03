-- =============================================================================
-- V7 — Retirar las cuentas locales: ahora viven en Keycloak
-- =============================================================================
-- V6 NO se borra ni se edita. Ya se ejecutó en todos los entornos y Flyway guarda su
-- checksum: el esquema solo avanza. Para deshacer una decisión se escribe otra migración.
--
-- ⚠ ESTA MIGRACIÓN BORRA DATOS. En un sistema real, ANTES de desplegarla:
--   1. Migrar las cuentas a Keycloak (o forzar un cambio de contraseña en el primer ingreso).
--   2. Verificar que todos inician sesión por Keycloak.
--   3. Respaldar la tabla. Recién entonces, desplegar V7.
-- En este curso las cuentas de SB-08 eran de prueba, por eso se eliminan directamente.
-- =============================================================================

DROP TABLE IF EXISTS usuario_roles;
DROP TABLE IF EXISTS usuarios;
