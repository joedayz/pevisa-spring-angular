# SB-10 · Auditoría y AOP

**PEVISA Repuestos** · Spring Boot 4.1.2 · Hibernate Envers 7.4 · Java 25

## Qué aprenden en esta sesión

- Tres preguntas de auditoría y una herramienta para cada una: quién fue el último, qué cambió, qué se intentó
- Spring Data JPA auditing: `@CreatedBy`, `@LastModifiedBy`, `@CreatedDate`, `@LastModifiedDate` con el usuario del token
- Hibernate Envers: una versión completa por cambio, revisiones con usuario, bajas que conservan sus datos
- El primer aspecto propio: punto de corte, consejo `@Around`, proxy y orden respecto a la transacción
- Qué no debe entrar al registro de auditoría
- La migración V8 y la primera prueba completa contra Postgres real

## Qué cambia respecto a SB-09

| Archivo | Cambio |
|---------|--------|
| `db/migration/V8__auditoria.sql` | `created_by`, `updated_by`, `revision_auditoria`, `repuestos_aud` |
| `auditoria/UsuarioActual` | Nuevo. Quién es el usuario, para las tres piezas |
| `auditoria/AuditoriaConfig` | Nuevo. `@EnableJpaAuditing` y el `AuditorAware` |
| `auditoria/RevisionAuditoria`, `UsuarioRevisionListener` | Nuevos. Revisión de Envers con usuario |
| `auditoria/Auditada`, `AuditoriaAspect` | Nuevos. El aspecto |
| `model/Repuesto` | `@Audited`, autoría; `@PrePersist`/`@PreUpdate` reemplazados por la auditoría de Spring Data |
| `service/HistorialService` | Nuevo. Lee Envers y calcula qué campos cambiaron |
| `controller/RepuestoController` | `GET /{id}/historial` |
| `seguridad/PuedeVerAuditoria` | Nuevo. Solo ADMIN |
| `service/RepuestoService` | `@Auditada` en `crear`, `actualizar`, `eliminar` |
| `config/DataSourceConfig` | Escanea `auditoria`; `store_data_at_delete` |
| `dto/RepuestoResponse` | `createdBy`, `updatedBy` |
| `pom.xml` | `spring-boot-starter-aspectj` (antes `-aop`) y `hibernate-envers` |

## Requisitos

- **Java 25**
- Docker

## Levantar

```bash
export KEYCLOAK_ADMIN_PASSWORD=$(openssl rand -hex 16)
docker compose up -d
cd solution && mvn spring-boot:run
```

## Probar

```bash
tok() { curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pevisa-cli-dev -d username=$1 -d password=$2 | jq -r .access_token; }
ANA=$(tok ana.almacen ana-clave-dev-123); ADMIN=$(tok admin.pevisa admin-clave-dev-1)

curl -s -X POST localhost:8080/api/v1/repuestos -H "Authorization: Bearer $ANA" -H 'Content-Type: application/json' \
  -d '{"codigo":"AUD-1","descripcion":"Junta","division":"BOSCH","marca":"Bosch","precio":120,"stock":30}'
curl -s localhost:8080/api/v1/repuestos/11/historial -H "Authorization: Bearer $ADMIN"
```

El registro del aspecto sale en el log con el logger `pevisa.auditoria`.

## Tests (sin Docker)

```bash
mvn test
```

| Test | Cantidad |
|------|----------|
| `AuditoriaIntegracionTest` | 14 |
| `UsuarioActualTest` | 3 |
| `SeguridadAutorizacionTest` (con el historial) | 74 |
| Heredados | resto |
| **Total en `solution/`** | **234** |

`start/` es el código de SB-09 con siete TODOs; sus 212 tests pasan.

## Qué se verificó y qué no

- **Contra Postgres real, Keycloak real y Redis** (perfil por defecto): las nueve migraciones V1 a V8 y el `R__` se aplicaron y Hibernate validó el esquema.
- **Flujo de auditoría:** alta, modificación, intento rechazado, historial prohibido para ALMACEN, baja e historial completo, revisando las tablas en Postgres.
- **Sesiones anteriores:** el ERP legado (SB-03) y la caché del resumen en Redis (SB-05).

**No verificado:** auditoría bajo concurrencia real y el volumen de `repuestos_aud` con muchos cambios.

## Limitaciones conocidas

- Los repuestos anteriores a V8 no tienen historial hasta su primer cambio, y su autor es `anterior-a-v8`.
- Un cambio hecho con SQL directo en la base no queda en el historial ni tiene autor: Envers y Spring Data solo ven lo que pasa por Hibernate.
- El registro del aspecto es una línea de log: su conservación y protección dependen de a dónde se envíe (SB-14).
- `repuestos_aud` crece sin límite; no hay política de retención.
- Si un método de `RepuestoService` llama a otro con `this.`, esa llamada no pasa por el aspecto.

## Siguiente sesión

**SB-11 · Testing** — Testcontainers con Postgres, Redis y Keycloak reales en los tests.
