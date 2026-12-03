# SB-09 · Seguridad con Keycloak

**PEVISA Repuestos** · Spring Boot 4.1.2 · Spring Security 7.1.2 · Keycloak 26.8.2 · Java 25

## Qué aprenden en esta sesión

- Qué hace un servidor de identidad y qué deja de hacer la API
- RS256 con las claves públicas de Keycloak: ningún secreto en la API
- Leer un token real antes de programar contra él
- Validar `aud` y `typ`, con tokens reales de Keycloak que lo justifican
- Roles desde `realm_access.roles`, filtrados a los roles de negocio
- Retirar las cuentas locales con una migración Flyway (V7)
- Refresh, logout, cuentas desactivadas y fuerza bruta, observados contra Keycloak
- Qué responde la API cuando Keycloak se cae (503, no 401)

## Qué cambia respecto a SB-08

| Archivo | Cambio |
|---------|--------|
| `config/JwtConfig` | RS256 con `withJwkSetUri`; validadores de emisor, `aud` y `typ` |
| `config/KeycloakProperties` | Nuevo. `issuer-uri`, `jwk-set-uri`, `audiencia` |
| `seguridad/KeycloakRolesConverter` | Nuevo. `realm_access.roles` → `ROLE_*` |
| `config/SeguridadConfig` | Sin login local; `preferred_username`; los fallos de servicio llegan al manejador |
| `controller/AuthController` | Solo `GET /me` |
| `exception/*` | Nuevo `IDENTIDAD_NO_DISPONIBLE` (503); se retiran los códigos de cuentas locales |
| `db/migration/V7__retirar_usuarios_locales.sql` | Nueva (V6 no se toca) |
| `keycloak/pevisa-realm.json` | Nuevo. Realm de **desarrollo** |
| `docker-compose.yml` | Servicio `keycloak` |
| Borrados | `Usuario`, `UsuarioRepository`, `JwtService`, `UsuarioDetailsService`, `AdminInicial`, `AuthService`, `UsuarioService`, `UsuarioController`, `AutenticacionConfig`, `JwtProperties` y sus DTOs, excepciones y tests |

## Requisitos

- **Java 25**
- Docker

Los contenedores usan los mismos nombres y puertos que las sesiones anteriores, más Keycloak en el **8180**.

## Levantar

```bash
export KEYCLOAK_ADMIN_PASSWORD=$(openssl rand -hex 16)
docker compose up -d
cd solution && mvn spring-boot:run
```

Consola de Keycloak: `http://localhost:8180` (usuario `admin`).

| Variable | Para qué | Por defecto |
|----------|----------|-------------|
| `KEYCLOAK_ADMIN_PASSWORD` | Administrador de Keycloak | ninguno: obligatoria |
| `KEYCLOAK_ISSUER_URI` | Debe coincidir exacto con el `iss` del token | `http://localhost:8180/realms/pevisa` |
| `KEYCLOAK_JWK_SET_URI` | Claves públicas del realm | `.../protocol/openid-connect/certs` |
| `CORS_ORIGENES` | Orígenes del navegador | `http://localhost:4200` |

## Usuarios de desarrollo

| Usuario | Contraseña | Rol |
|---------|------------|-----|
| `admin.pevisa` | `admin-clave-dev-1` | ADMIN |
| `ana.almacen` | `ana-clave-dev-123` | ALMACEN |
| `luis.ventas` | `luis-clave-dev-12` | VENTAS |
| `rosa.consulta` | `rosa-clave-dev-12` | CONSULTA |

**Solo desarrollo.** `pevisa-realm.json` nunca se importa en producción.

## Probar

```bash
TOKEN=$(curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pevisa-cli-dev \
  -d username=ana.almacen -d password=ana-clave-dev-123 | jq -r .access_token)

curl -s localhost:8080/api/v1/auth/me -H "Authorization: Bearer $TOKEN"
curl -s localhost:8080/api/v1/repuestos -H "Authorization: Bearer $TOKEN"
```

`pevisa-cli-dev` usa el *password grant* y existe solo para probar desde `curl`. Angular usa Authorization Code + PKCE con `pevisa-angular` (ANG-02).

## Tests (sin Docker ni Keycloak)

```bash
mvn test
```

| Test | Cantidad |
|------|----------|
| `SeguridadAutorizacionTest` | 69 |
| `ValidacionTokenKeycloakTest` | 12 |
| `KeycloakIntegracionTest` | 7 |
| `KeycloakRolesConverterTest` | 6 |
| `KeycloakPropertiesTest` | 2 |
| `OpenApiContratoTest` | 22 |
| Heredados | resto |
| **Total en `solution/`** | **212** |

Los tokens de los tests los firma `TokensDePrueba` con una clave RSA propia, imitando la forma de los tokens reales;
las reglas de validación son las de producción. `start/` es el código de SB-08 y sus 245 tests pasan.

## Qué se verificó y qué no

Contra Keycloak 26.8.2 real y la aplicación en ejecución (perfil `test` con H2 y Redis):
la forma de los tokens, la matriz de permisos con usuarios del realm, el rechazo de tokens de `otra-app`, ID y refresh tokens,
refresh, logout, desactivación de cuenta, bloqueo por fuerza bruta, la API con Keycloak caído (caché caliente y fría) y la
recuperación al volver Keycloak con claves nuevas.

No verificado: Postgres real, el login en el navegador y Keycloak en modo producción.

## Limitaciones conocidas

- Un access token sigue valiendo hasta 5 minutos tras el logout o la desactivación de la cuenta.
- Con el *password grant*, una cuenta desactivada responde `Account disabled` y revela que existe.
- Keycloak en `start-dev` pierde sus claves al recrear el contenedor: todos los tokens previos quedan inválidos.
- `issuer-uri` debe coincidir exacto con el `iss`; dentro de Docker hace falta fijar el hostname de Keycloak (SB-15).

## Siguiente sesión

**SB-10 · Auditoría** — quién creó y modificó cada repuesto, y el primer aspecto propio (AOP).
