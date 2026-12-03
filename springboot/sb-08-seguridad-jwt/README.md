# SB-08 · Seguridad con JWT y base de datos propia

**PEVISA Repuestos** · Spring Boot 4.1.2 · Spring Security 7.1.2 · Java 25

## Qué aprenden en esta sesión

- Autenticación frente a autorización
- Contraseñas con BCrypt: sal, prefijo de algoritmo y el límite de 72 bytes
- JWT firmado (HS256): contenido, validación de firma, vencimiento y emisor
- La cadena de filtros de Spring Security 7: denegar por defecto, sin sesión, CSRF, CORS y actuator
- Roles con `@PreAuthorize` mediante anotaciones con nombre de negocio
- 401 y 403 en `application/problem+json`, igual que el resto de los errores
- Ataques contra un JWT y cómo se comprueba que fallan
- El límite de un token sin estado

## Roles

| Operación | ADMIN | ALMACEN | VENTAS | CONSULTA |
|-----------|:-----:|:-------:|:------:|:--------:|
| Leer el catálogo | ✔ | ✔ | ✔ | ✔ |
| Crear, reemplazar y eliminar repuestos | ✔ | ✔ | | |
| Historial de pedidos del ERP | ✔ | | ✔ | |
| Crear usuarios | ✔ | | | |
| `/actuator/*` (salvo health e info) | ✔ | | | |

## Qué cambia respecto a SB-07

| Archivo | Cambio |
|---------|--------|
| `db/migration/V6__crear_usuarios_y_roles.sql` | Tablas `usuarios` y `usuario_roles` (sin usuarios de ejemplo) |
| `model/Usuario`, `model/Rol` | Nuevos |
| `config/SeguridadConfig` | Cadena de filtros, convertidor de roles y CORS |
| `config/JwtConfig`, `JwtProperties` | Codificador y decodificador HS256; el arranque falla sin secreto |
| `config/AutenticacionConfig` | `PasswordEncoder` y `AuthenticationManager` |
| `seguridad/*` | `JwtService`, `UsuarioDetailsService`, `AdminInicial`, manejo de errores del filtro y las anotaciones de permisos |
| `service/AuthService`, `service/UsuarioService` | Login y creación de usuarios |
| `controller/AuthController`, `controller/UsuarioController` | `POST /auth/login`, `GET /auth/me`, `POST /usuarios` |
| `controller/RepuestoController`, `PedidoController` | Anotaciones de permisos |
| `exception/*` | Códigos `NO_AUTENTICADO`, `CREDENCIALES_INVALIDAS`, `PROHIBIDO`, `USUARIO_DUPLICADO`, `CONTRASENA_INVALIDA` |
| `config/OpenApiConfig` | Esquema `bearerAuth` y 401/403 automáticos |
| `application.yml` | `app.seguridad.*`; health sin detalles para anónimos |
| `pom.xml` | Security, resource server, security-test y H2 2.5.252 (ver más abajo) |

## Requisitos

- **Java 25**
- Docker (para correr la aplicación; los tests no lo necesitan)

Los contenedores usan los mismos nombres y puertos que SB-05 a SB-07. Detén sus composes antes de levantar este.

## Levantar

```bash
docker compose up -d

export JWT_SECRET=$(openssl rand -base64 48)
export ADMIN_USUARIO=admin
export ADMIN_PASSWORD='una-clave-larga-y-unica'    # solo para el primer arranque
cd solution && mvn spring-boot:run
```

Sin `JWT_SECRET` la aplicación **no arranca**, a propósito. `ADMIN_USUARIO` y `ADMIN_PASSWORD` solo se usan si la tabla
de usuarios está vacía; después conviene quitarlos del entorno.

| Variable | Para qué | Por defecto |
|----------|----------|-------------|
| `JWT_SECRET` | Clave de firma, mínimo 32 caracteres | ninguno: obligatoria |
| `ADMIN_USUARIO`, `ADMIN_PASSWORD` | Primer administrador | vacío |
| `CORS_ORIGENES` | Orígenes del navegador permitidos | `http://localhost:4200` |

## Probar

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"una-clave-larga-y-unica"}' | jq -r .accessToken)

curl -s localhost:8080/api/v1/repuestos                                   # 401
curl -s localhost:8080/api/v1/repuestos -H "Authorization: Bearer $TOKEN" # 200
curl -s localhost:8080/api/v1/auth/me   -H "Authorization: Bearer $TOKEN"

curl -s -X POST localhost:8080/api/v1/usuarios -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"username":"rosa.consulta","password":"rosa-clave-larga-1","nombre":"Rosa","roles":["CONSULTA"]}'
```

En Swagger UI (`/swagger-ui.html`), el botón **Authorize** acepta el token.

## Tests (sin Docker)

```bash
mvn test
```

| Test | Cantidad |
|------|----------|
| `SeguridadAutorizacionTest` (matriz de permisos) | 77 |
| `AuthIntegracionTest` (de punta a punta, con ataques) | 20 |
| `OpenApiContratoTest` | 23 |
| `AuthServiceTest`, `UsuarioServiceTest`, `UsuarioRepositoryTest` | 8 + 6 + 6 |
| `JwtPropertiesTest`, `AdminInicialTest`, `ToStringSeguroTest` | 5 + 3 + 3 |
| Heredados de SB-07 | resto |
| **Total en `solution/`** | **245** |

`start/` arranca con una cadena de seguridad **provisional que deja todo abierto** para que sus 111 tests heredados pasen.
El TODO 9 la reemplaza.

## Qué se verificó y qué no

Verificado contra la aplicación en ejecución (perfil `test` con H2, un Redis real y un secreto generado con `openssl`):
login y token, la matriz de permisos con usuarios reales, los cinco ataques contra el token con su control positivo,
respuestas idénticas para causas de login distintas, ausencia de contraseñas y del secreto en el log, CORS, actuator
y el fallo de arranque sin secreto.

No verificado: Postgres real (solo H2), Swagger UI en el navegador, y la carga del sistema bajo muchos logins (BCrypt es costoso a propósito).

## H2 2.5.252

Spring Boot 4.1.2 trae H2 2.4.240, que tiene un defecto: una `CHECK` con varios valores (como `usuario_roles_rol_ck`)
falla con `Check constraint invalid` cuando se evalúa desde una conexión distinta a la que la creó. Este módulo fija
`h2.version` a 2.5.252, que lo corrige. Solo afecta a los tests. Quitarlo al subir de Spring Boot.

## Limitaciones conocidas

- Sin refresh tokens ni revocación: un token vale hasta que vence (30 minutos), aunque se desactive la cuenta o cambien sus roles.
- Sin límite de intentos de login (SB-13).
- Solo se pueden crear usuarios; no hay desactivación, cambio de roles ni de contraseña.
- La documentación OpenAPI es pública; en producción se desactiva.

## Siguiente sesión

**SB-09 · Keycloak** — cuentas, login, refresh tokens y revocación en un servidor de identidad. Cambia el `JwtDecoder` (RS256 con
la clave pública de Keycloak) y el claim de los roles; la cadena de filtros y la matriz de permisos quedan igual.
