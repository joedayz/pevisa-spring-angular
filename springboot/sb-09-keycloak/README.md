# SB-09 · Seguridad con Keycloak
**PEVISA Repuestos** · Spring Boot 4.1.2 · Spring Security 7.1.2 · Keycloak 26.8.2 · Java 25

Esta guía se hace paso a paso sobre `start/`. Cada paso corresponde a un `TODO` del código, dice qué escribir, dónde y por qué.
Al terminar tendrás lo mismo que hay en `solution/`, que sirve para comparar.

Esta sesión es una **migración**: `start/` es el código completo de SB-08 (compila y pasa sus 245 tests) y lo cambias para que
las cuentas y el inicio de sesión vivan en Keycloak.

## Qué aprenden en esta sesión
- Qué hace un servidor de identidad y qué deja de hacer la API
- RS256 con las claves públicas de Keycloak: ningún secreto en la API
- Leer un token real antes de programar contra él
- Validar `aud` y `typ`, con tokens reales de Keycloak que lo justifican
- Roles desde `realm_access.roles`, filtrados a los roles de negocio
- Retirar las cuentas locales con una migración Flyway (V7)
- Refresh, logout, cuentas desactivadas y fuerza bruta, observados contra Keycloak
- Qué responde la API cuando Keycloak se cae (503, no 401)

## El problema
En SB-08 la API hacía todo: guardaba cuentas y hashes, verificaba contraseñas, firmaba tokens y custodiaba el secreto.
Quedaron límites sin resolver: sin refresh token, sin revocación, sin bloqueo por intentos, sin cambio de contraseña y sin gestión de cuentas.
Y cada aplicación nueva de PEVISA tendría que repetirlo todo.

Un servidor de identidad se ocupa de las cuentas y el inicio de sesión para todas las aplicaciones. **La API deja de ver contraseñas: solo valida tokens.**

| Desaparece de la API | Queda igual |
|----------------------|-------------|
| `POST /auth/login`, `POST /usuarios` | La cadena de filtros (salvo el login) |
| Tabla `usuarios` (la retira V7) | `@PuedeLeerCatalogo`, `@PuedeModificarCatalogo`… |
| BCrypt, `UsuarioDetailsService`, `AuthService` | 401 y 403 en `problem+json` |
| `JwtEncoder`, `JwtService` | La matriz de permisos y su test |
| `JWT_SECRET` y `ADMIN_PASSWORD` | OpenAPI con `bearerAuth` |

Lo único que cambia de verdad en la seguridad es **el `JwtDecoder` y la forma de leer los roles**. En SB-08 se dijo que sería así;
la separación en `JwtConfig` lo hizo posible.

## Roles y usuarios de desarrollo
Los roles son los mismos de SB-08 (`ADMIN`, `ALMACEN`, `VENTAS`, `CONSULTA`) con la misma matriz de permisos. Ahora se administran en Keycloak.

| Usuario | Contraseña | Rol |
|---------|------------|-----|
| `admin.pevisa` | `admin-clave-dev-1` | ADMIN |
| `ana.almacen` | `ana-clave-dev-123` | ALMACEN |
| `luis.ventas` | `luis-clave-dev-12` | VENTAS |
| `rosa.consulta` | `rosa-clave-dev-12` | CONSULTA |

**Solo desarrollo.** `pevisa-realm.json` nunca se importa en producción.

## Mapa de pasos
| Paso | TODO | Archivo | Qué haces |
|:----:|:----:|---------|-----------|
| 1 | 10 | `docker-compose.yml` | Agregar el servicio `keycloak` |
| 2 | | | Mirar un token real (sin código) |
| 3 | 1 | `db/migration/V7__retirar_usuarios_locales.sql` | Retirar las tablas de cuentas |
| 4 | 3 | `config/KeycloakProperties` | Dónde está Keycloak y qué tokens acepta |
| 5 | 9 | `application.yml`, `application-test.yml` | Valores de esas propiedades |
| 6 | 4 | `config/JwtConfig` | RS256 y los validadores de `iss`, `aud` y `typ` |
| 7 | 5 | `seguridad/KeycloakRolesConverter` | `realm_access.roles` → `ROLE_*` |
| 8 | 6 | `config/SeguridadConfig` | Sin login local; `preferred_username` |
| 9 | 8 | `controller/AuthController` | Solo `GET /me` |
| 10 | 2 | varios | Borrar todo lo de cuentas locales |
| 11 | 7 | `GlobalExceptionHandler`, `SeguridadConfig` | Keycloak caído: 503, no 401 |
| 12 | | tests | Copiar los tests de `solution/` |

Ya viene hecho en `start/`: `keycloak/pevisa-realm.json` (el realm de desarrollo) y la matriz de permisos (las anotaciones de roles).

## Antes de empezar
Requisitos: **Java 25**, Maven y Docker. Los contenedores usan los mismos nombres y puertos que las sesiones anteriores, más Keycloak en el **8180**.
Detén los composes de SB-05 a SB-08.

```bash
cd start
mvn test            # 245 tests, todos verdes. Es tu punto de partida.
```

---

## Paso 1 · Levantar Keycloak (`TODO 10`)
**Qué:** agrega el servicio `keycloak` a `docker-compose.yml`, dentro de `services:` (donde está el comentario `# TODO 10`).

**Archivo:** `docker-compose.yml`
```yaml
  keycloak:
    image: quay.io/keycloak/keycloak:26.8.2
    container_name: pevisa-keycloak
    command: ["start-dev", "--import-realm"]
    environment:
      KC_BOOTSTRAP_ADMIN_USERNAME: admin
      KC_BOOTSTRAP_ADMIN_PASSWORD: ${KEYCLOAK_ADMIN_PASSWORD:?defina KEYCLOAK_ADMIN_PASSWORD}
    ports:
      - "8180:8080"
    volumes:
      - ./keycloak/pevisa-realm.json:/opt/keycloak/data/import/pevisa-realm.json:ro
```
**Por qué:**
- `start-dev --import-realm` arranca en modo desarrollo e importa el realm al iniciar. Puerto **8180** para no chocar con la API (8080).
- `${KEYCLOAK_ADMIN_PASSWORD:?...}`: sin valor por defecto a propósito. Compose se niega a arrancar si no defines la contraseña del administrador.
- El volumen es de solo lectura (`:ro`) y apunta al realm de **desarrollo**, que tiene usuarios con contraseñas conocidas.
- `start-dev` guarda claves y sesiones en una base dentro del contenedor, que se pierde al recrearlo. Producción necesita base persistente, HTTPS y hostname fijo (SB-15).

```bash
export KEYCLOAK_ADMIN_PASSWORD=$(openssl rand -hex 16)
docker compose up -d
```
Espera unos segundos y comprueba que el realm existe:
```bash
curl -s localhost:8180/realms/pevisa/.well-known/openid-configuration | jq .issuer
# "http://localhost:8180/realms/pevisa"
```
La consola está en `http://localhost:8180` (usuario `admin`, la contraseña que exportaste).

El realm importado tiene:

| Elemento | Para qué |
|----------|----------|
| Roles de realm `ADMIN`, `ALMACEN`, `VENTAS`, `CONSULTA` | Los mismos de SB-08 |
| Cliente `pevisa-api` | Representa a la API. No inicia sesión: existe para que los tokens digan que van dirigidos a ella (`aud`) |
| Cliente `pevisa-angular` | La web: Authorization Code + PKCE, sin secreto (ANG-02) |
| Cliente `pevisa-cli-dev` | Solo desarrollo: permite pedir un token con usuario y contraseña desde `curl` |
| Cliente `otra-app` | Otra aplicación del mismo realm, **sin** audiencia para la API. Sirve para demostrar por qué se valida `aud` |
| Fuerza bruta: 5 intentos | Bloqueo temporal, creciente hasta 15 minutos |
| Política: 12 caracteres, distinta del usuario | La que antes vivía en `UsuarioService` |
| Token de acceso: 5 minutos | En SB-08 eran 30. Ahora se renueva con refresh token |

## Paso 2 · Mirar un token real antes de programar
**Qué:** no se escribe código. Pide un token a Keycloak y míralo. Todo lo que sigue (los claims que se validan, dónde están los roles)
sale de aquí, no de la documentación ni de la memoria.

Define una función para decodificar la parte del medio de un JWT:
```bash
decodificar() { python3 -c "import sys,json,base64; p=sys.stdin.read().strip().split('.')[1]; print(json.dumps(json.loads(base64.urlsafe_b64decode(p+'='*(-len(p)%4))), indent=2))"; }
```
Pide un token como `ana.almacen` y decodifícalo:
```bash
TOKEN=$(curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pevisa-cli-dev \
  -d username=ana.almacen -d password=ana-clave-dev-123 | jq -r .access_token)
echo "$TOKEN" | decodificar
```
Keycloak 26.8.2 responde algo así (resumido):
```
header : {"alg": "RS256", "typ": "JWT", "kid": "jC-6HXH..."}
iss                = http://localhost:8180/realms/pevisa
sub                = e8cdd7d5-1423-443e-a0d9-2c67d8549bab
aud                = pevisa-api
azp                = pevisa-cli-dev
typ                = Bearer
preferred_username = ana.almacen
realm_access       = {"roles": ["ALMACEN"]}
(además: acr, email, family_name, given_name, jti, name, sid…)
```
Compáralo con SB-08:

| En SB-08 | En Keycloak | Consecuencia para el código |
|----------|-------------|-----------------------------|
| HS256, sin `kid` | RS256 con `kid` | Clave pública descargada del endpoint JWKS; `kid` indica cuál usar |
| `"roles": [...]` | `"realm_access": {"roles": [...]}` | El convertidor de Spring no lo lee: hace falta `KeycloakRolesConverter` (paso 7) |
| `sub` = username | `sub` = UUID | El nombre está en `preferred_username` (paso 8) |
| Sin `aud` | `aud = pevisa-api` | Lo pone el *audience mapper* del cliente. Hay que validarlo |
| Sin `typ` | `typ = Bearer` | Distingue el token de acceso de otros que Keycloak emite |
| Solo usuario y roles | Nombre, email… | Datos personales en un token que cualquiera que lo tenga puede leer |

**Ahora pide el token de `otra-app`**, con el mismo usuario administrador, y compáralo:
```bash
TOKEN_OTRA=$(curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=otra-app \
  -d username=admin.pevisa -d password=admin-clave-dev-1 | jq -r .access_token)
echo "$TOKEN_OTRA" | decodificar
```
Verás `"aud": null`, `"azp": "otra-app"`, `"typ": "Bearer"` y `realm_access.roles: ["ADMIN"]`.
**Mismo realm, misma firma, mismo emisor y rol ADMIN.** Solo falta `aud: pevisa-api`. Una API que valida firma y emisor (lo que hacía SB-08)
lo aceptaría: cualquier aplicación del realm, o quien robe un token de ella, podría operar como administrador.

**Keycloak emite además otros tokens firmados por el mismo realm:**
```bash
RESP=$(curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pevisa-cli-dev -d scope=openid \
  -d username=admin.pevisa -d password=admin-clave-dev-1)
echo "$RESP" | jq -r .id_token      | decodificar | jq '{aud, typ}'    # {"aud": "pevisa-cli-dev", "typ": "ID"}
echo "$RESP" | jq -r .refresh_token | decodificar | jq '{aud, typ}'    # {"typ": "Refresh", aud: ".../realms/pevisa"}
```
El ID token es para el cliente, no para la API; el refresh token es para pedir otro access token. Ninguno debe servir para llamar a la API.
Guarda `TOKEN`, `TOKEN_OTRA` y `RESP`: los usarás para comprobar el resultado en el paso 12.

> **Regla de la sesión:** antes de escribir código que dependa de un sistema externo, mira lo que ese sistema emite de verdad.
> Si una versión futura de Keycloak cambia dónde pone los roles, los tests seguirán en verde y producción no. Repite este paso con cada actualización de Keycloak.

## Paso 3 · Retirar las tablas de cuentas (`TODO 1`)
**Qué:** una migración nueva que borra `usuario_roles` y `usuarios`. Va en **dos** carpetas: la de Postgres y la de H2 para tests.

**Archivos** (el mismo contenido):
- `src/main/resources/db/migration/V7__retirar_usuarios_locales.sql`
- `src/main/resources/db/migration-test/V7__retirar_usuarios_locales.sql`

**Archivo:** `src/main/resources/db/migration/V7__retirar_usuarios_locales.sql`
```sql
-- ⚠ ESTA MIGRACIÓN BORRA DATOS. En un sistema real, ANTES de desplegarla:
--   1. Migrar las cuentas a Keycloak (o forzar un cambio de contraseña en el primer ingreso).
--   2. Verificar que todos inician sesión por Keycloak.
--   3. Respaldar la tabla. Recién entonces, desplegar V7.
-- En este curso las cuentas de SB-08 eran de prueba, por eso se eliminan directamente.
DROP TABLE IF EXISTS usuario_roles;
DROP TABLE IF EXISTS usuarios;
```
**Por qué:**
- **No borres ni edites `V6`.** Ya se ejecutó en todos los entornos y Flyway guarda su checksum: si cambia, la aplicación no arranca.
  El esquema solo avanza; para deshacer una decisión se escribe otra migración.
- `usuario_roles` primero porque tiene una clave foránea a `usuarios`.
- **Pregunta del TODO:** ¿qué haría falta en un sistema real antes de desplegar esto? Lo que dice el comentario: esta migración destruye las cuentas,
  así que primero hay que llevarlas a Keycloak, comprobar que todos entran y respaldar la tabla.

## Paso 4 · Dónde está Keycloak (`TODO 3`)
**Archivo:** `src/main/java/pe/com/pevisa/repuesto/config/KeycloakProperties.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.seguridad.keycloak")
public record KeycloakProperties(
        @NotBlank(message = "Falta app.seguridad.keycloak.issuer-uri (KEYCLOAK_ISSUER_URI)") String issuerUri,
        @NotBlank(message = "Falta app.seguridad.keycloak.jwk-set-uri (KEYCLOAK_JWK_SET_URI)") String jwkSetUri,
        @NotBlank(message = "Falta app.seguridad.keycloak.audiencia") String audiencia
) {
}
```
**Por qué:**
- `issuerUri`: valor exacto del claim `iss`. Debe coincidir carácter por carácter con lo que Keycloak escribe en el token (host y puerto incluidos).
- `jwkSetUri`: URL de las claves públicas del realm. Se consulta en la primera petición, no al arrancar: **la API levanta aunque Keycloak esté caído.**
- `audiencia`: lo que debe aparecer en `aud`. Es lo que impide que un token emitido para `otra-app` sirva aquí.
- **¿Por qué aquí no hace falta ningún secreto?** En SB-08 el `JWT_SECRET` firmaba y verificaba. Ahora Keycloak firma con su clave **privada** y la API solo
  necesita la **pública**, que se descarga sola. Robar esta configuración no permite emitir tokens.

## Paso 5 · Los valores (`TODO 9`)
**Archivo:** `src/main/resources/application.yml`. Borra el comentario `# TODO 9`, y reemplaza los bloques `app.seguridad.jwt` y `app.seguridad.admin-inicial` por:
```yaml
# ── Seguridad (SB-09: Keycloak) ─────────────────────────────────────────────
app:
  seguridad:
    keycloak:
      issuer-uri: ${KEYCLOAK_ISSUER_URI:http://localhost:8180/realms/pevisa}
      jwk-set-uri: ${KEYCLOAK_JWK_SET_URI:http://localhost:8180/realms/pevisa/protocol/openid-connect/certs}
      audiencia: pevisa-api
    cors:
      origenes-permitidos: ${CORS_ORIGENES:http://localhost:4200}
```
(`cors` ya existe; déjalo como está.)

**Archivo:** `src/main/resources/application-test.yml`. Al final, reemplaza el bloque `app.seguridad.jwt` y `admin-inicial` por:
```yaml
# Pruebas: los tokens se firman con una clave RSA generada en cada test (TokensDePrueba).
# Estas URLs no se contactan: el decodificador real se reemplaza por uno con esa clave pública.
app:
  seguridad:
    keycloak:
      issuer-uri: http://keycloak-de-prueba/realms/pevisa
      jwk-set-uri: http://keycloak-de-prueba/realms/pevisa/protocol/openid-connect/certs
      audiencia: pevisa-api
```
Opcional: en `application.yml` cambia `version: 8.0.0` por `9.0.0`.

**Por qué:** **¿por qué aquí sí se aceptan valores por defecto y con `JWT_SECRET` no?** Porque estas URLs no son secretas: son direcciones públicas.
Un secreto por defecto acabaría en producción; una URL de desarrollo por defecto, como mucho, apunta a un Keycloak que no existe y la API lo dice al fallar.

| Variable | Para qué | Por defecto |
|----------|----------|-------------|
| `KEYCLOAK_ADMIN_PASSWORD` | Administrador de Keycloak (la usa compose) | ninguno: obligatoria |
| `KEYCLOAK_ISSUER_URI` | Debe coincidir exacto con el `iss` del token | `http://localhost:8180/realms/pevisa` |
| `KEYCLOAK_JWK_SET_URI` | Claves públicas del realm | `.../protocol/openid-connect/certs` |
| `CORS_ORIGENES` | Orígenes del navegador | `http://localhost:4200` |

## Paso 6 · Validar tokens RS256 (`TODO 4`)
**Qué:** reemplaza HS256 por RS256 con las claves públicas de Keycloak. Se borran el `JwtEncoder` y la clave secreta: la API ya no firma nada.

**Archivo:** `src/main/java/pe/com/pevisa/repuesto/config/JwtConfig.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
@EnableConfigurationProperties(KeycloakProperties.class)
public class JwtConfig {

    @Bean
    public JwtDecoder jwtDecoder(KeycloakProperties propiedades) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(propiedades.jwkSetUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(validadores(propiedades));
        return decoder;
    }

    public static OAuth2TokenValidator<Jwt> validadores(KeycloakProperties propiedades) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(propiedades.issuerUri()),
                new JwtAudienceValidator(propiedades.audiencia()),
                new JwtClaimValidator<String>("typ", "Bearer"::equals));
    }
}
```
**Por qué:** cada regla evita un ataque concreto, y cada una sale de lo que viste en el paso 2.

| Regla | Qué evita |
|-------|-----------|
| Firma RS256 | Un token firmado por otro, o con otro algoritmo |
| `exp`, `nbf` (60 s de tolerancia) | Un token vencido |
| `iss` | Un token de otro realm u otro servidor Keycloak |
| `aud` = `pevisa-api` | Un token **válido** del mismo realm, emitido para otra aplicación (`otra-app`). *Pregunta del TODO:* sin esto, el `TOKEN_OTRA` del paso 2 entra como ADMIN |
| `typ` = `Bearer` | Un ID token (`typ: ID`) o un refresh token (`typ: Refresh`) usado como token de acceso |

- `.jwsAlgorithm(RS256)`: Keycloak publica varios algoritmos en su discovery (PS384, ES384, EdDSA…). Se acepta solo el que usa el realm.
  Un token firmado con HS256 usando la clave pública como secreto (la "confusión de algoritmo") se rechaza.
- `validadores(...)` es `static` y está separado del decodificador para que los tests apliquen las reglas **reales** sobre tokens firmados con una clave propia, sin levantar Keycloak.

## Paso 7 · Leer los roles de Keycloak (`TODO 5`)
**Qué:** Keycloak pone los roles anidados en `realm_access.roles`, no en `roles`. El convertidor por defecto de Spring no sabe leer ese formato:
sin esta clase, ningún usuario tendría roles y todo respondería 403.

**Archivo:** `src/main/java/pe/com/pevisa/repuesto/seguridad/KeycloakRolesConverter.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.seguridad;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import pe.com.pevisa.repuesto.model.Rol;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class KeycloakRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private static final Set<String> ROLES_DE_NEGOCIO =
            Arrays.stream(Rol.values()).map(Enum::name).collect(Collectors.toUnmodifiableSet());

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(ROLES_DE_NEGOCIO::contains)
                .map(rol -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + rol))
                .toList();
    }
}
```
**Por qué:**
- `instanceof Collection<?>` en lugar de un cast: si el token trae un formato inesperado, devuelve una lista vacía (403) y no una excepción (500).
- **¿Por qué filtrar con el enum `Rol`?** Un realm creado desde la consola agrega a cada usuario `default-roles-pevisa`, `offline_access` y `uma_authorization`.
  Un rol que nadie revisó no debe conceder nada por coincidencia de nombre. Solo pasan `ADMIN`, `ALMACEN`, `VENTAS` y `CONSULTA`.
- El enum `Rol` sigue siendo la lista de roles que la API **entiende**. Si creas un rol nuevo en Keycloak, hay que agregarlo también al enum y a las anotaciones de permisos; si no, nadie lo verá.

## Paso 8 · Ajustar la cadena de filtros (`TODO 6`)
En `SeguridadConfig` hay tres cambios pequeños.

**a) Quita el login público.** En `authorizeHttpRequests`, borra la línea:
```java
.requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
```
y el import de `HttpMethod`, y agrega (opcional) el comentario `// SB-09: ya no hay POST /auth/login. El login ocurre en Keycloak; la API no ve contraseñas.`
El login es de Keycloak: la API no tiene endpoint de login que proteger.

**b) Reemplaza el bean `jwtAuthenticationConverter`.** Borra el cuerpo actual (el de `JwtGrantedAuthoritiesConverter` con claim `roles`) y deja:
```java
@Bean
public JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
    convertidor.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());
    convertidor.setPrincipalClaimName("preferred_username");
    return convertidor;
}
```
Imports: agrega `pe.com.pevisa.repuesto.seguridad.KeycloakRolesConverter` y quita `JwtGrantedAuthoritiesConverter`.

**Pregunta:** ¿qué mostraría `/auth/me` si se usara `sub`? Un UUID (`e8cdd7d5-1423-...`). Sirve como identificador estable, pero no le dice nada a quien lee un log.
`preferred_username` es `ana.almacen`.

**c) El manejo de Keycloak caído** se agrega en el paso 11, después de provocar el error.

## Paso 9 · Solo `GET /me` (`TODO 8`)
**Archivo:** `src/main/java/pe/com/pevisa/repuesto/controller/AuthController.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.pevisa.repuesto.dto.PerfilResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Datos del usuario autenticado. El inicio de sesión es en Keycloak.")
public class AuthController {

    @Operation(summary = "Quién soy",
            description = "Usuario y roles de negocio según el token de Keycloak. No consulta la base de datos ni a Keycloak.")
    @ApiResponse(responseCode = "200", description = "El perfil según el token")
    @GetMapping("/me")
    public PerfilResponse me(JwtAuthenticationToken autenticacion) {
        List<String> roles = autenticacion.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .sorted()
                .toList();
        return new PerfilResponse(autenticacion.getName(), roles);
    }
}
```
**Por qué:**
- Desaparecen `POST /login` y el `AuthService`. El login, el refresh y el logout son de Keycloak: Angular redirige a Keycloak (Authorization Code + PKCE, ANG-02),
  pide tokens nuevos con el refresh token y cierra la sesión allí. **Esta API nunca ve una contraseña.**
- **¿Por qué es mejor leer `getAuthorities()` que el claim crudo?** Porque `/me` muestra exactamente lo que decide los permisos: las autoridades ya convertidas
  y filtradas, sin los roles técnicos que `KeycloakRolesConverter` descarta. Si leyera `realm_access.roles`, mostraría `offline_access` aunque no conceda nada.
- `autenticacion.getName()` es `preferred_username`, por el `setPrincipalClaimName` del paso 8.

## Paso 10 · Retirar las cuentas locales (`TODO 2`)
**Qué:** borrar todo lo que gestionaba cuentas y emitía tokens. Esta es la parte satisfactoria: menos código, menos superficie de ataque.

Desde `start/`:
```bash
J=src/main/java/pe/com/pevisa/repuesto
T=src/test/java/pe/com/pevisa/repuesto

rm $J/model/Usuario.java $J/repository/jpa/UsuarioRepository.java $J/mapper/UsuarioMapper.java \
   $J/seguridad/{JwtService,UsuarioDetailsService,AdminInicial}.java \
   $J/service/{AuthService,UsuarioService}.java $J/controller/UsuarioController.java \
   $J/config/{AutenticacionConfig,JwtProperties}.java \
   $J/dto/{LoginRequest,TokenResponse,CrearUsuarioRequest,UsuarioResponse}.java \
   $J/exception/{CredencialesInvalidasException,UsuarioDuplicadoException,ContrasenaInvalidaException}.java

rm $T/config/JwtPropertiesTest.java $T/repository/UsuarioRepositoryTest.java \
   $T/seguridad/{AdminInicialTest,AuthIntegracionTest,ToStringSeguroTest}.java \
   $T/service/{AuthServiceTest,UsuarioServiceTest}.java
```
Quedan referencias a los códigos de error de cuentas. Limpia tres archivos en `exception/`:

**`CodigoError`**: quita `CREDENCIALES_INVALIDAS`, `USUARIO_DUPLICADO` y `CONTRASENA_INVALIDA` del enum. (`IDENTIDAD_NO_DISPONIBLE` se agrega en el paso 11.)

**`ConstraintBd`**: quita la constante `USERNAME_UNICO` y la línea del `if` que devuelve `CodigoError.USUARIO_DUPLICADO`.

**`GlobalExceptionHandler`**: en el `switch` del detalle del 409 (`manejarIntegridad`), quita la línea `case USUARIO_DUPLICADO -> ...`.

Opcional: en `model/Rol.java`, el comentario que menciona el `CHECK` de V6 ya no aplica; puedes actualizarlo para decir que los roles se administran en Keycloak.

**Por qué:** si dejas el código de cuentas, queda funcionalidad sin uso que alguien tendrá que mantener y auditar. Además, `UsuarioController` sin `JwtEncoder`
ni `UsuarioRepository` ya no puede arrancar.

**Checkpoint:** debe compilar.
```bash
mvn -q compile
```
Si falla, el error indica qué referencia quedó (busca `Usuario`, `Credenciales`, `JwtProperties`).

## Paso 11 · Cuando Keycloak se cae (`TODO 7`)
Este paso empieza por **provocar el error**, porque el código correcto solo se entiende viéndolo fallar.

### 11a. Reproducirlo
Con el código de los pasos anteriores, arranca la API y pide algo con un token válido, **con Keycloak apagado y la API recién arrancada** (sin claves en caché):
```bash
mvn spring-boot:run                     # terminal 1 (Keycloak aún corriendo, para sacar el token)
TOKEN=$(curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pevisa-cli-dev \
  -d username=ana.almacen -d password=ana-clave-dev-123 | jq -r .access_token)
```
Detén la API (`Ctrl+C`), apaga Keycloak y vuelve a arrancar solo la API:
```bash
docker compose stop keycloak
mvn spring-boot:run                     # arranca bien: no consulta las claves al iniciar
curl -si localhost:8080/api/v1/repuestos -H "Authorization: Bearer $TOKEN"
```
Obtienes un **401 "Inicie sesión nuevamente"**, con `"instance": "/error"` en lugar de `/api/v1/repuestos`. Está mal por dos razones:
el token es válido, y volver a iniciar sesión no arregla nada porque Keycloak está caído.

**Causa:** si el decodificador no puede descargar las claves, Spring Security lanza `AuthenticationServiceException` y, por defecto, la **vuelve a lanzar**
en lugar de entregarla al entry point. La petición termina en el `/error` del contenedor, que no tiene token, y de ahí sale el 401.

### 11b. Corregirlo en dos lugares
**1.** `exception/CodigoError`: agrega el código (donde estaban los que quitaste):
```java
IDENTIDAD_NO_DISPONIBLE(HttpStatus.SERVICE_UNAVAILABLE, "Servidor de identidad no disponible", "identidad-no-disponible"),
```
**2.** `exception/GlobalExceptionHandler`: import y manejador.
```java
import org.springframework.security.authentication.AuthenticationServiceException;
```
```java
@ExceptionHandler(AuthenticationServiceException.class)
public ProblemDetail manejarIdentidadNoDisponible(AuthenticationServiceException ex, HttpServletRequest request) {
    log.error("{} {} -> 503: no se pudo verificar el token ({})", request.getMethod(), request.getRequestURI(), ex.getMessage());
    return problema(CodigoError.IDENTIDAD_NO_DISPONIBLE,
            "No se pudo verificar la sesión porque el servidor de identidad no responde. Intente en unos minutos.");
}
```
`AuthenticationServiceException` es más específica que `AuthenticationException`, así que Spring elige este método. Log en nivel `ERROR` (es un problema del servidor, no del cliente)
y el `detail` **no incluye la URL interna de Keycloak**.

**3.** `config/SeguridadConfig`: que el fallo llegue a nuestro manejador. Imports:
```java
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
```
En `oauth2ResourceServer`, agrega `.withObjectPostProcessor(...)` después de `.jwt(...)`:
```java
.oauth2ResourceServer(o -> o
        .jwt(j -> j.jwtAuthenticationConverter(convertidor))
        .withObjectPostProcessor(entregarFallosAlManejador(manejadorErrores))
        .authenticationEntryPoint(manejadorErrores)
        .accessDeniedHandler(manejadorErrores))
```
Y agrega el método a la clase:
```java
private static ObjectPostProcessor<BearerTokenAuthenticationFilter> entregarFallosAlManejador(
        ManejadorErroresSeguridad manejador) {
    return new ObjectPostProcessor<>() {
        @Override
        public <O extends BearerTokenAuthenticationFilter> O postProcess(O filtro) {
            AuthenticationEntryPointFailureHandler fallos = new AuthenticationEntryPointFailureHandler(manejador);
            fallos.setRethrowAuthenticationServiceException(false);
            filtro.setAuthenticationFailureHandler(fallos);
            return filtro;
        }
    };
}
```
### 11c. Comprobarlo
Reinicia la API (Keycloak sigue apagado) y repite el curl. Ahora:
```
HTTP 503
{"codigo": "IDENTIDAD_NO_DISPONIBLE", "status": 503, "instance": "/api/v1/repuestos",
 "detail": "No se pudo verificar la sesión porque el servidor de identidad no responde. Intente en unos minutos."}
```
Vuelve a levantar Keycloak (`docker compose start keycloak`) **sin reiniciar la API**. La API se recupera sola: ve un `kid` que no conoce y descarga las claves nuevas.

> **Claves que desaparecen.** Si recreas el contenedor (`docker compose up -d --force-recreate keycloak`), Keycloak genera claves nuevas (`kid` distinto) y los tokens
> anteriores pasan a 401. En `start-dev` las claves viven en una base dentro del contenedor. En producción Keycloak necesita una base persistente: si no, cada reinicio cierra la sesión de todo el mundo.

**Qué pasa si la instancia ya tenía las claves en caché:** un token válido sigue dando 200 aunque Keycloak esté caído. Solo una instancia nueva, sin caché, devuelve 503.

## Paso 12 · Los tests
Los tests no levantan Keycloak, igual que no levantan Redis desde SB-05. `TokensDePrueba` genera un par de claves RSA y firma tokens con la forma de los reales del paso 2.
El decodificador de los tests usa esa clave pública, pero **las reglas son las de producción**: llama a `JwtConfig.validadores()`.

Copia desde `solution/` (desde `start/`):
```bash
S=../solution/src/test/java/pe/com/pevisa/repuesto
T=src/test/java/pe/com/pevisa/repuesto
cp $S/seguridad/{TokensDePrueba,ValidacionTokenKeycloakTest,KeycloakIntegracionTest,KeycloakRolesConverterTest,SeguridadAutorizacionTest}.java $T/seguridad/
cp $S/config/{KeycloakPropertiesTest,OpenApiContratoTest}.java $T/config/
cp ../solution/src/main/resources/db/migration-test/V7__retirar_usuarios_locales.sql src/main/resources/db/migration-test/   # si no lo creaste en el paso 3
mvn test            # 212 tests
```
(`SeguridadAutorizacionTest` y `OpenApiContratoTest` reemplazan las versiones de SB-08.)

| Test | Cantidad | Qué prueba |
|------|----------|------------|
| `SeguridadAutorizacionTest` | 69 | La matriz de SB-08 sin los endpoints de usuarios; no hay login local; Keycloak caído da 503 |
| `ValidacionTokenKeycloakTest` | 12 | Cada regla por separado: sin `aud`, `aud` ajena, ID token, refresh token, sin `typ`, otro realm, vencido, otra clave, confusión de algoritmo; y que `aud` como texto o con varias audiencias se acepte |
| `KeycloakIntegracionTest` | 7 | Aplicación completa: `/me` con `preferred_username`, roles que gobiernan el acceso, solo roles técnicos, siete tokens rechazados con el mismo cuerpo, actuator y V7 aplicada |
| `KeycloakRolesConverterTest` | 6 | Roles de realm, roles técnicos descartados, nombres parecidos, el formato de SB-08 ignorado, roles de cliente ignorados, formatos inesperados sin excepción |
| `KeycloakPropertiesTest` | 2 | La API arranca sin Keycloak; sin issuer o sin audiencia, no arranca |
| `OpenApiContratoTest` | 22 | El contrato de SB-08 sin los endpoints de usuarios |
| Heredados | resto | |
| **Total** | **212** | |

No necesitan Docker ni Keycloak.

**Lo que estos tests no garantizan:** que Keycloak siga emitiendo tokens con esa forma. Por eso el paso 2 se repite con cada actualización de Keycloak.
En SB-11, Testcontainers permite automatizarlo.

---

## Probar contra Keycloak
Con Keycloak y Postgres arriba (`docker compose up -d`):
```bash
mvn spring-boot:run
```
La API ya no necesita `JWT_SECRET` ni `ADMIN_PASSWORD`.

**Prueba 1: `/me` y el catálogo.**
```bash
curl -s localhost:8080/api/v1/auth/me -H "Authorization: Bearer $TOKEN"        # {"username":"ana.almacen","roles":["ALMACEN"]}
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/repuestos -H "Authorization: Bearer $TOKEN"   # 200
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/repuestos                                      # 401
```
Si los tokens del paso 2 ya vencieron (5 minutos), pídelos de nuevo.

**Prueba 2: los tokens que no deben servir.** Usa los del paso 2:
```bash
api() { curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/repuestos -H "Authorization: Bearer $1"; }
api "$TOKEN_OTRA"                              # 401  otra-app: mismo realm, rol ADMIN, sin aud
api "$(echo "$RESP" | jq -r .id_token)"        # 401  ID token
api "$(echo "$RESP" | jq -r .refresh_token)"   # 401  refresh token
api "$(echo "$RESP" | jq -r .access_token)"    # 200  control: el access token del admin
```
El control importa: sin él, todos los 401 podrían deberse a que nada funciona.

**Prueba 3: la matriz con los cuatro usuarios del realm.**
```bash
token() { curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pevisa-cli-dev -d username="$1" -d password="$2" | jq -r .access_token; }
codigo() { curl -s -o /dev/null -w '%{http_code}\n' "${@:2}" -H "Authorization: Bearer $1"; }

ADMIN=$(token admin.pevisa admin-clave-dev-1);  ANA=$(token ana.almacen ana-clave-dev-123)
LUIS=$(token luis.ventas luis-clave-dev-12);    ROSA=$(token rosa.consulta rosa-clave-dev-12)

codigo "$ROSA"  localhost:8080/api/v1/repuestos                      # 200
codigo "$ROSA"  localhost:8080/api/v1/pedidos                        # 403
codigo "$LUIS"  localhost:8080/api/v1/pedidos                        # 200
codigo "$LUIS"  -X DELETE localhost:8080/api/v1/repuestos/1          # 403
codigo "$ANA"   localhost:8080/api/v1/pedidos                        # 403
codigo "$ANA"   localhost:8080/actuator/flyway                       # 403
codigo "$ADMIN" localhost:8080/actuator/flyway                       # 200
```
Compara con la tabla de roles de SB-08.

**Prueba 4: el ciclo de vida, observado.** Pide un token con refresh token y úsalo:
```bash
RESP=$(curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pevisa-cli-dev -d username=ana.almacen -d password=ana-clave-dev-123)
ACCESS=$(echo "$RESP" | jq -r .access_token); REFRESH=$(echo "$RESP" | jq -r .refresh_token)

# refresh: token nuevo sin contraseña
curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=refresh_token -d client_id=pevisa-cli-dev -d refresh_token="$REFRESH" | jq -r .access_token | cut -c1-30

# logout
curl -s -o /dev/null -w '%{http_code}\n' -X POST localhost:8180/realms/pevisa/protocol/openid-connect/logout \
  -d client_id=pevisa-cli-dev -d refresh_token="$REFRESH"                         # 204

# refresh tras logout → invalid_grant
curl -s -X POST localhost:8180/realms/pevisa/protocol/openid-connect/token \
  -d grant_type=refresh_token -d client_id=pevisa-cli-dev -d refresh_token="$REFRESH"

# el access token anterior, contra la API
codigo "$ACCESS" localhost:8080/api/v1/repuestos                                  # 200 ⚠
```
**El access token sigue valiendo tras el logout** (hasta 5 minutos). La API no le pregunta a Keycloak en cada petición: valida la firma localmente.

| Qué resolvió Keycloak | Qué no |
|-----------------------|--------|
| Refresh, logout, desactivación y bloqueo se administran en un solo lugar | El access token sigue valiendo en la API hasta que vence, tras el logout y tras desactivar la cuenta |
| Tras el logout o la desactivación, el refresh se rechaza: la sesión ya no se puede extender | La ventana bajó de 30 a 5 minutos, pero existe |
| Durante un bloqueo por fuerza bruta, incluso la contraseña correcta recibe el mensaje genérico, así que no revela que hay bloqueo | Con el *password grant*, una cuenta desactivada responde `Account disabled` y revela que existe |

**Fuerza bruta:** prueba 6 contraseñas incorrectas seguidas para `rosa.consulta`; después usa la **correcta** durante el bloqueo. Responde igual que las incorrectas
(`Invalid user credentials`). Espera 1 minuto o desbloquea la cuenta en la consola de Keycloak.

`pevisa-cli-dev` usa el *password grant* y existe solo para probar desde `curl`. Angular usa Authorization Code + PKCE con `pevisa-angular` (ANG-02).

## Ejercicios
1. **Quita la validación de audiencia.** Comenta el `JwtAudienceValidator` en `JwtConfig.validadores`, reinicia y repite `api "$TOKEN_OTRA"`. ¿Qué responde? Ejecuta
   `ValidacionTokenKeycloakTest`: ¿qué tests fallan? Revierte.
2. **Quita la validación de `typ`.** Lo mismo con `api` sobre el ID token y el refresh token.
3. **Logout y token anterior.** Haz logout en Keycloak y usa el access token anterior contra la API. Explica el resultado (prueba 4).
4. **Instancia nueva con Keycloak caído.** Es el paso 11: léelo antes de corregirlo.
5. **Desafío: introspección.** ¿Qué cambiaría si la API le preguntara a Keycloak por cada token (introspección) en lugar de validar el JWT localmente?
   ¿Qué se gana y qué se pierde con Keycloak caído?
   *Pista:* se gana revocación inmediata; se pierde una llamada de red por petición y la API depende de que Keycloak responda siempre.

## Qué se verificó y qué no
Contra Keycloak 26.8.2 real y la aplicación en ejecución (perfil `test` con H2 y Redis):
la forma de los tokens, la matriz de permisos con usuarios del realm, el rechazo de tokens de `otra-app`, ID y refresh tokens,
refresh, logout, desactivación de cuenta, bloqueo por fuerza bruta, la API con Keycloak caído (caché caliente y fría) y la
recuperación al volver Keycloak con claves nuevas.

No verificado: Postgres real, el login en el navegador y Keycloak en modo producción.

## Dónde mirar más
`guia.html` explica el porqué con más detalle: la forma de los tokens, el ciclo de vida de la sesión y el error del 401 falso.

## Limitaciones conocidas
- Un access token sigue valiendo hasta 5 minutos tras el logout o la desactivación de la cuenta.
- Con el *password grant*, una cuenta desactivada responde `Account disabled` y revela que existe.
- Keycloak en `start-dev` pierde sus claves al recrear el contenedor: todos los tokens previos quedan inválidos.
- `issuer-uri` debe coincidir exacto con el `iss`; dentro de Docker hace falta fijar el hostname de Keycloak (SB-15).
- El realm importado tiene usuarios con contraseñas conocidas: es solo para desarrollo.

## Siguiente sesión
**SB-10 · Auditoría**: quién creó y modificó cada repuesto, y el primer aspecto propio (AOP).
