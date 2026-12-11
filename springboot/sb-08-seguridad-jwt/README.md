# SB-08 · Seguridad con JWT y base de datos propia
**PEVISA Repuestos** · Spring Boot 4.1.2 · Spring Security 7.1.2 · Java 25

Esta guía se hace paso a paso sobre `start/`. Cada paso corresponde a un `TODO` del código, dice qué escribir, dónde y por qué.
Al terminar tendrás lo mismo que hay en `solution/`, que sirve para comparar.

## Qué aprenden en esta sesión
- Autenticación frente a autorización
- Contraseñas con BCrypt: sal, prefijo de algoritmo y el límite de 72 bytes
- JWT firmado (HS256): contenido, validación de firma, vencimiento y emisor
- La cadena de filtros de Spring Security 7: denegar por defecto, sin sesión, CSRF, CORS y actuator
- Roles con `@PreAuthorize` mediante anotaciones con nombre de negocio
- 401 y 403 en `application/problem+json`, igual que el resto de los errores
- Ataques contra un JWT y cómo se comprueba que fallan
- El límite de un token sin estado

## El problema
Hasta SB-07 cualquiera que conozca la URL puede borrar un repuesto, cambiar un precio o leer el historial de pedidos del ERP.
No hay forma de saber quién hizo qué.

## Roles
| Operación | ADMIN | ALMACEN | VENTAS | CONSULTA |
|-----------|:-----:|:-------:|:------:|:--------:|
| Leer el catálogo | ✔ | ✔ | ✔ | ✔ |
| Crear, reemplazar y eliminar repuestos | ✔ | ✔ | | |
| Historial de pedidos del ERP | ✔ | | ✔ | |
| Crear usuarios | ✔ | | | |
| `/actuator/*` (salvo health e info) | ✔ | | | |

## El flujo que vamos a construir
```
1. POST /api/v1/auth/login  {"username":"ana","password":"..."}
      AuthenticationManager → UsuarioDetailsService (tabla usuarios) → BCrypt compara el hash
      → 200 {"accessToken":"eyJ...","tokenType":"Bearer","expiresIn":1800}

2. GET /api/v1/repuestos   Authorization: Bearer eyJ...
      filtro del resource server: firma + emisor + vencimiento → roles del token
      @PuedeLeerCatalogo: ¿alguno de sus roles puede leer?
      → 200 / 401 / 403
```
La base de datos se consulta **solo en el login**. Después cada petición se autentica con el token, sin sesión en el servidor.

## Mapa de pasos
| Paso | Archivo | Qué haces |
|:----:|---------|-----------|
| 1 | `db/migration/V6__crear_usuarios_y_roles.sql` | Crear las tablas `usuarios` y `usuario_roles` |
| 2 | `model/Usuario` | Leer: por qué no usa `@Data` |
| 3 | `seguridad/UsuarioDetailsService` | Buscar al usuario en nuestra tabla |
| 4 | `config/AutenticacionConfig` | `AuthenticationManager` (compara la contraseña) |
| 5 | `config/JwtConfig` | Codificador y decodificador del JWT |
| 6 | `seguridad/JwtService` | Emitir el token |
| 7 | `service/AuthService` | Login: autenticar y emitir |
| 8 | `controller/AuthController` | `POST /auth/login` y `GET /auth/me` |
| 9 | `config/SeguridadConfig` | La cadena de filtros real |
| 10 | `exception/GlobalExceptionHandler` | 401 y 403 con el formato de error |
| 11 | `RepuestoController`, `PedidoController` | Aplicar la matriz de roles |
| 12 | `config/OpenApiConfig` | Candado en Swagger y 401/403 en el contrato |
| 13 | `application.yml` | Secreto, CORS, primer administrador |

Ya vienen hechos en `start/`: DTOs, `UsuarioRepository`, `UsuarioService`, `UsuarioController`, `AdminInicial`, las cuatro anotaciones
de permisos (`@SoloAdmin`, `@PuedeLeerCatalogo`, `@PuedeModificarCatalogo`, `@PuedeVerPedidos`) y `ManejadorErroresSeguridad`.
Léelos antes de empezar; los pasos los usan.

## Antes de empezar
Requisitos: **Java 25**, Maven y Docker. Los contenedores usan los mismos nombres y puertos que SB-05 a SB-07: detén sus composes.

```bash
cd start
mvn test            # 111 tests, todos verdes. Es tu punto de partida.
```
`start/` trae una cadena de seguridad **provisional que deja todo abierto**, para que esos tests pasen desde el primer momento.
Sin ella, Spring Boot bloquearía todo con una contraseña generada en el log. La reemplazas en el paso 9.

---

## Paso 1 · Las tablas de usuarios (`TODO 1`)
**Qué:** crea la migración de Postgres. La versión H2 para tests ya existe en `db/migration-test/V6__crear_usuarios_y_roles.sql`; úsala de guía.

**Archivo:** `src/main/resources/db/migration/V6__crear_usuarios_y_roles.sql`
```sql
CREATE TABLE usuarios (
    id            BIGSERIAL     PRIMARY KEY,
    username      VARCHAR(50)   NOT NULL,
    password_hash VARCHAR(100)  NOT NULL,
    nombre        VARCHAR(100)  NOT NULL,
    activo        BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP     NOT NULL DEFAULT NOW(),
    CONSTRAINT usuarios_username_uq  UNIQUE (username),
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
```
**Por qué:**
- `password_hash` guarda el hash con su prefijo (`{bcrypt}$2a$10$...`, 68 caracteres), nunca la contraseña. `VARCHAR(100)` deja margen para algoritmos más largos.
- El `CHECK` de minúsculas evita que `Ana` y `ana` sean dos cuentas. La aplicación normaliza; la base lo garantiza.
- `ON DELETE CASCADE`: al borrar un usuario se borran sus roles.
- **La migración no inserta ningún administrador.** Una contraseña escrita en el repositorio llegaría a producción. El primer
  ADMIN se crea al arrancar desde variables de entorno (lo hace `AdminInicial`, paso 13).
- El `CHECK` de roles repite la lista del enum `Rol`. Si agregas un rol, tocas ambos.

**Comprueba:** `mvn test` sigue en verde.

### Ver el problema
Con la migración lista, la aplicación ya arranca contra Postgres (`ddl-auto: validate` necesitaba las tablas).
```bash
docker compose up -d
mvn spring-boot:run          # en otra terminal
```
```bash
curl -s -X POST localhost:8080/api/v1/usuarios -H 'Content-Type: application/json' \
  -d '{"username":"intruso","password":"una-clave-larga-1","nombre":"Intruso","roles":["ADMIN"]}'
```
Responde **201**: cualquiera, sin token, se acaba de crear un administrador. Eso es lo que vamos a cerrar. Detén la aplicación.

> Ese usuario `intruso` quedó en tu Postgres local. Antes del paso 13, bórralo para que el primer administrador se cree solo:
> `docker exec -it pevisa-postgres psql -U pevisa -d pevisa_db -c "DELETE FROM usuarios"`

## Paso 2 · Leer la entidad `Usuario` (`TODO 2`)
No hay que escribir nada. Abre `model/Usuario.java` y observa:
- Usa `@Getter @Setter @ToString(exclude = "passwordHash")` y **no `@Data`**. `@Data` genera un `toString()` con todos los campos,
  y el hash terminaría en cualquier log que imprima el objeto.
- `roles` es un `@ElementCollection` EAGER sobre `usuario_roles`: casi siempre se necesitan junto al usuario y son pocos.

## Paso 3 · Buscar al usuario (`TODO 3`)
**Qué:** `UserDetailsService` es la interfaz con la que Spring Security pide "dame los datos de este usuario".
Aquí la implementamos contra nuestra tabla.

**Archivo:** `src/main/java/pe/com/pevisa/repuesto/seguridad/UsuarioDetailsService.java`
```java
package pe.com.pevisa.repuesto.seguridad;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.pevisa.repuesto.model.Rol;
import pe.com.pevisa.repuesto.model.Usuario;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository repositorio;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Usuario u = repositorio.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("usuario no existe"));
        return User.withUsername(u.getUsername())
                .password(u.getPasswordHash())
                .roles(u.getRoles().stream().map(Rol::name).toArray(String[]::new))   // agrega el prefijo ROLE_
                .disabled(!u.isActivo())
                .build();
    }
}
```
**Por qué:**
- Normalizar (`trim` + minúsculas) hace que `" Ana "` y `ana` sean la misma cuenta, igual que al crearla.
- `.roles("ADMIN")` produce la autoridad **`ROLE_ADMIN`**. `hasRole('ADMIN')` busca justamente `ROLE_ADMIN`; sin el prefijo
  la comprobación fallaría aunque el usuario tenga el rol.
- `.disabled(!activo)`: una cuenta desactivada no puede iniciar sesión.
- Esta es la única pieza que desaparece en SB-09: con Keycloak, las cuentas viven en el servidor de identidad.

## Paso 4 · Comparar la contraseña (`TODO 4`)
**Qué:** el `PasswordEncoder` ya está (`DelegatingPasswordEncoder`, BCrypt con prefijo `{bcrypt}`). Falta el `AuthenticationManager`,
que es quien hace el login: usa el `UserDetailsService` para buscar al usuario y el encoder para comparar el hash.

**Archivo:** `src/main/java/pe/com/pevisa/repuesto/config/AutenticacionConfig.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AutenticacionConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService usuarios, PasswordEncoder encoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
        proveedor.setPasswordEncoder(encoder);
        return new ProviderManager(proveedor);
    }
}
```
**Por qué:**
- **El prefijo `{bcrypt}`**: el día que haya que cambiar de algoritmo, los hashes viejos siguen funcionando porque cada hash dice con qué se creó.
- BCrypt es lento a propósito y lleva la sal incluida: dos personas con la misma contraseña tienen hashes distintos.
- **Si el usuario no existe**, `DaoAuthenticationProvider` igualmente compara la contraseña contra un hash de relleno
  (`mitigateAgainstTimingAttack`). Así la demora no delata qué usuarios existen.

## Paso 5 · Emitir y validar el JWT (`TODO 5`)
**Qué:** dos beans. El `JwtEncoder` firma tokens; el `JwtDecoder` valida los que llegan.

**Archivo:** `src/main/java/pe/com/pevisa/repuesto/config/JwtConfig.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    private SecretKey clave(JwtProperties propiedades) {
        return new SecretKeySpec(propiedades.secreto().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtProperties propiedades) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave(propiedades)));
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtProperties propiedades) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(clave(propiedades))
                .macAlgorithm(MacAlgorithm.HS256)   // un solo algoritmo, el que fija el servidor
                .build();
        // firma (implícita) + exp/nbf (60 s de tolerancia de reloj) + emisor
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(propiedades.emisor()));
        return decoder;
    }
}
```
**Por qué:**
- `JwtProperties` ya existe: es un `record` validado. La aplicación **no arranca** si falta el secreto o tiene menos de 32 caracteres.
- El decodificador acepta **un solo algoritmo**, el del servidor, no el que declare la cabecera del token. Por eso un token con
  `"alg": "none"` se rechaza.
- `createDefaultWithIssuer` rechaza tokens vencidos y tokens de otro emisor, aunque estén firmados con la misma clave.
- **HS256** usa la misma clave para firmar y verificar. Sirve cuando emisor y verificador son la misma aplicación. Si otro microservicio
  debiera validar nuestros tokens, tendría que conocer la clave, y quien la conoce también puede firmar. En SB-09 Keycloak usa RS256
  (clave privada para firmar, pública para verificar) y solo cambia el `JwtDecoder`.

> **Desde aquí la aplicación necesita `JWT_SECRET`**, que se configura en el paso 13. Hasta entonces compruebas con `mvn test`
> (los tests traen un secreto en `application-test.yml`).

**Para probar (opcional):** quita la línea del validador de emisor y ejecuta `AuthIntegracionTest` desde `solution/` (paso final): un test de `tokensMalos` deja de fallar.

## Paso 6 · Emitir el token (`TODO 6`)
**Archivo:** `src/main/java/pe/com/pevisa/repuesto/seguridad/JwtService.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.seguridad;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import pe.com.pevisa.repuesto.config.JwtProperties;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtEncoder encoder;
    private final JwtProperties propiedades;

    public record TokenEmitido(String valor, Instant expiraEn, long segundosDeVida) {
    }

    public TokenEmitido emitir(String username, Collection<String> roles) {
        Instant ahora = Instant.now();
        Instant vence = ahora.plus(propiedades.expiracion());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(propiedades.emisor())
                .subject(username)
                .issuedAt(ahora)
                .expiresAt(vence)
                .id(UUID.randomUUID().toString())
                .claim("roles", roles)
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenEmitido(token, vence, propiedades.expiracion().toSeconds());
    }
}
```
**Por qué:** cada claim tiene un propósito.

| Claim | Contenido | Para qué |
|-------|-----------|----------|
| `iss` | `pevisa-repuestos` | El decodificador rechaza otro emisor |
| `sub` | el username | Quién es |
| `iat`, `exp` | emisión y vencimiento | Un token no vive para siempre |
| `jti` | UUID | Permitiría revocar un token concreto |
| `roles` | `["ADMIN"]` | Los roles **al momento de emitir** |

**El token está firmado, no cifrado.** Cualquiera que lo tenga puede leer su contenido (es base64); la firma solo garantiza que nadie lo modificó.
Nunca van dentro contraseñas ni datos personales. Lo verás en el paso 13 decodificándolo con `base64 -d`.

## Paso 7 · El login (`TODO 7`)
**Archivo:** `src/main/java/pe/com/pevisa/repuesto/service/AuthService.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import pe.com.pevisa.repuesto.dto.LoginRequest;
import pe.com.pevisa.repuesto.dto.TokenResponse;
import pe.com.pevisa.repuesto.exception.CredencialesInvalidasException;
import pe.com.pevisa.repuesto.seguridad.JwtService;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Pattern FORMATO_SEGURO_PARA_LOG = Pattern.compile("^[a-z0-9._-]{1,50}$");

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public TokenResponse login(LoginRequest request) {
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);
        Authentication autenticado;
        try {
            autenticado = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, request.getPassword()));
        } catch (AuthenticationException ex) {
            log.warn("Login fallido usuario='{}' causa={}", paraLog(username), ex.getClass().getSimpleName());
            throw new CredencialesInvalidasException();
        }

        List<String> roles = autenticado.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .sorted()
                .toList();

        JwtService.TokenEmitido token = jwtService.emitir(autenticado.getName(), roles);
        log.info("Login correcto usuario='{}'", autenticado.getName());
        return new TokenResponse(token.valor(), "Bearer", token.segundosDeVida());
    }

    private static String paraLog(String username) {
        return FORMATO_SEGURO_PARA_LOG.matcher(username).matches() ? username : "(formato inválido)";
    }
}
```
**Por qué:**
- **Cualquier `AuthenticationException` se convierte en la misma `CredencialesInvalidasException`** (401 `CREDENCIALES_INVALIDAS`).
  Usuario inexistente, contraseña incorrecta y cuenta desactivada responden idéntico. Si cada causa tuviera su mensaje, un atacante
  podría averiguar qué cuentas existen probando nombres. La causa real va solo al log.
- **Solo se copian las autoridades `ROLE_*`.** Spring Security 7 agrega además autoridades de factor (`FACTOR_PASSWORD`) que registran
  con qué se autenticó el usuario. Si se copiaran todas, el token llevaría `"roles": ["ALMACEN", "FACTOR_PASSWORD"]`.
  Compruébalo tú: agrega `System.out.println(autenticado.getAuthorities());` justo después del `authenticate(...)` y mira qué
  aparece junto a los roles. Quita el `println` después.
- `paraLog` evita que un "usuario" con saltos de línea (`ana\nINFO Login correcto...`) invente líneas en el log.

## Paso 8 · El controller de autenticación (`TODO 8`)
**Archivo:** `src/main/java/pe/com/pevisa/repuesto/controller/AuthController.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import pe.com.pevisa.repuesto.docs.ProblemaApi;
import pe.com.pevisa.repuesto.docs.RespuestaValidacion;
import pe.com.pevisa.repuesto.dto.LoginRequest;
import pe.com.pevisa.repuesto.dto.PerfilResponse;
import pe.com.pevisa.repuesto.dto.TokenResponse;
import pe.com.pevisa.repuesto.seguridad.Publico;
import pe.com.pevisa.repuesto.service.AuthService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "Inicio de sesión y datos del usuario autenticado")
public class AuthController {

    private final AuthService servicio;

    @Operation(summary = "Iniciar sesión",
            description = "Devuelve un JWT de corta duración. Usuario inexistente, contraseña incorrecta y cuenta "
                    + "desactivada responden igual (401 CREDENCIALES_INVALIDAS).")
    @ApiResponse(responseCode = "200", description = "Sesión iniciada")
    @ApiResponse(responseCode = "401", description = "Usuario o contraseña incorrectos (CREDENCIALES_INVALIDAS)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemaApi.class)))
    @RespuestaValidacion
    @Publico
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return servicio.login(request);
    }

    @Operation(summary = "Quién soy",
            description = "Devuelve el usuario y los roles que trae el token. No consulta la base de datos.")
    @ApiResponse(responseCode = "200", description = "El perfil según el token")
    @GetMapping("/me")
    public PerfilResponse me(@AuthenticationPrincipal Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new PerfilResponse(jwt.getSubject(), roles == null ? List.of() : roles);
    }
}
```
**Por qué:**
- `@Publico` solo marca el endpoint en el contrato OpenAPI (sin candado, sin 401). **No concede acceso**: quién entra sin token lo decide `SeguridadConfig` (paso 9).
- `/me` lee el usuario y los roles **del token**, no de la base. Si a la persona le quitaron un rol hace 5 minutos,
  `/me` sigue devolviendo el rol viejo hasta que el token venza. Es el límite de un token sin estado (ver el final de la guía).

**Checkpoint:** `mvn test` sigue en verde. Todavía todo está abierto: la cadena provisional sigue activa.

## Paso 9 · La cadena de filtros real (`TODO 9`)
Este es el paso central. Reemplaza la cadena provisional por la que protege la API.

**Archivo:** `src/main/java/pe/com/pevisa/repuesto/config/SeguridadConfig.java` (reemplaza el contenido)
```java
package pe.com.pevisa.repuesto.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;
import pe.com.pevisa.repuesto.seguridad.ManejadorErroresSeguridad;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableMethodSecurity                                      // activa @PreAuthorize
@EnableConfigurationProperties(CorsProperties.class)
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http,
                                       ManejadorErroresSeguridad manejadorErrores,
                                       JwtAuthenticationConverter convertidor,
                                       @Qualifier("corsConfigurationSource") CorsConfigurationSource cors) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(c -> c.configurationSource(cors))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(convertidor))
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores));
        return http.build();
    }

    @Bean
    public ManejadorErroresSeguridad manejadorErroresSeguridad(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        return new ManejadorErroresSeguridad(resolver);
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName("roles");   // por defecto Spring leería "scope"
        autoridades.setAuthorityPrefix("ROLE_");        // "ADMIN" → ROLE_ADMIN
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(autoridades);
        return convertidor;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties propiedades) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(propiedades.origenesPermitidos());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("WWW-Authenticate"));
        config.setAllowCredentials(false);
        config.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", config);
        return fuente;
    }
}
```
**Por qué, línea por línea:**

| Decisión | Razón |
|----------|-------|
| `csrf.disable()` | CSRF ataca a quien se autentica con una **cookie**, que el navegador envía sola. Aquí el token va en el encabezado `Authorization`, que el navegador no adjunta por su cuenta. Si algún día se pasara a cookies, hay que reactivarlo. |
| `STATELESS` | Sin sesión en el servidor: varias instancias detrás de un balanceador sin compartir sesiones. |
| `anyRequest().authenticated()` al final | **Denegar por defecto.** Lo que no esté en la lista pública exige token. Un endpoint nuevo nace protegido. |
| `/actuator/health` e `info` públicos | Los balanceadores los consultan. El resto de actuator (`flyway`, `caches`) expone información interna: solo ADMIN. |
| Documentación OpenAPI pública | Solo en desarrollo; en producción se desactiva. |
| `oauth2ResourceServer(jwt)` | La aplicación no emite sesiones: solo valida el `Bearer` que llega. |
| `JwtAuthenticationConverter` con claim `roles` y prefijo `ROLE_` | Spring leería por defecto el claim `scope`. Sin el prefijo, `hasRole('ADMIN')` no encontraría `ROLE_ADMIN`. |
| `ManejadorErroresSeguridad` en **dos** sitios | `oauth2ResourceServer` cubre tokens inválidos; `exceptionHandling` cubre peticiones sin token y accesos denegados. |
| CORS con lista explícita | Nunca `*`. Solo los orígenes de `CorsProperties` (por defecto `http://localhost:4200`, el Angular). |

**Dos trampas que verás tú mismo:**
1. **¿Por qué un 401 del filtro no llega a `@RestControllerAdvice`?** Porque ocurre en la cadena de filtros, antes de que Spring MVC
   despache la petición. Por eso `ManejadorErroresSeguridad` delega en el `HandlerExceptionResolver` de MVC: así el 401 y el 403 pasan por `GlobalExceptionHandler`.
2. **Quita el `@Qualifier("corsConfigurationSource")` y arranca:** falla porque hay dos candidatos (el nuestro y el que registra Spring MVC). Vuelve a ponerlo.

Compila y ejecuta los tests:
```bash
mvn test
```
Los tests de capa web ya vienen preparados para la seguridad real (`@Import(SeguridadConfig.class)`, `@WithMockUser(roles = "ADMIN")` y
`@MockitoBean JwtDecoder`; mira `GlobalExceptionHandlerTest`). Todo en verde. Si escribes tests web nuevos, necesitan esas tres cosas.

## Paso 10 · Formato de los errores 401 y 403 (`TODO 10`)
**Qué:** en `GlobalExceptionHandler` agrega dos manejadores. Los códigos `NO_AUTENTICADO` y `PROHIBIDO` ya están en `CodigoError`.

Imports nuevos:
```java
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
```
Métodos nuevos (antes de los manejadores de conflictos de datos):
```java
@ExceptionHandler(AuthenticationException.class)
public ResponseEntity<ProblemDetail> manejarNoAutenticado(AuthenticationException ex, HttpServletRequest request) {
    log.warn("{} {} -> 401 ({})", request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName());
    ProblemDetail pd = problema(CodigoError.NO_AUTENTICADO,
            "Credenciales ausentes, inválidas o vencidas. Inicie sesión nuevamente.");
    return ResponseEntity.status(pd.getStatus())
            .header(org.springframework.http.HttpHeaders.WWW_AUTHENTICATE, "Bearer")
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(pd);
}

@ExceptionHandler(AccessDeniedException.class)
public ProblemDetail manejarProhibido(AccessDeniedException ex, HttpServletRequest request) {
    log.warn("{} {} -> 403 acceso denegado", request.getMethod(), request.getRequestURI());
    return problema(CodigoError.PROHIBIDO, "No tiene permiso para realizar esta operación.");
}
```
Y en el método que traduce las violaciones de constraints (el que hoy decide el `detalle` del 409), agrega el caso del usuario duplicado:
```java
String detalle = switch (codigo) {
    case CODIGO_DUPLICADO -> "Ya existe un repuesto con ese código.";
    case USUARIO_DUPLICADO -> "Ya existe un usuario con ese nombre.";
    default -> "La operación entra en conflicto con los datos existentes.";
};
```
**Por qué:**
- El 401 es **igual sea cual sea la causa** (firma, vencimiento, emisor). Explicarle a quien ataca por qué falló el token solo le da pistas.
  Lleva `WWW-Authenticate: Bearer`, que el estándar exige en un 401.
- `AccessDeniedException` la lanza `@PreAuthorize` desde dentro del controller; el filtro la delega por `ManejadorErroresSeguridad`.
  Ambos caminos terminan en el mismo formato.

Respuestas que obtendrás:
```json
{ "status": 401, "title": "No autenticado", "codigo": "NO_AUTENTICADO",
  "detail": "Credenciales ausentes, inválidas o vencidas. Inicie sesión nuevamente." }

{ "status": 403, "title": "Acceso denegado", "codigo": "PROHIBIDO",
  "detail": "No tiene permiso para realizar esta operación." }
```

## Paso 11 · Aplicar la matriz de roles (`TODO 11`)
Con la cadena del paso 9, un usuario autenticado puede llamar a **todo**. La matriz se aplica con las anotaciones que ya existen.

**`RepuestoController`**: agrega los imports
```java
import pe.com.pevisa.repuesto.seguridad.PuedeLeerCatalogo;
import pe.com.pevisa.repuesto.seguridad.PuedeModificarCatalogo;
```
y la anotación sobre cada método:

| Método | Anotación |
|--------|-----------|
| `listar`, `listarPaginado`, `stockBajo`, `buscar`, `buscarPorId` | `@PuedeLeerCatalogo` |
| `crear`, `actualizar`, `eliminar` | `@PuedeModificarCatalogo` |

```java
@PuedeLeerCatalogo
@GetMapping
public List<RepuestoResponse> listar(...) { ... }

@PuedeModificarCatalogo
@PostMapping
public RepuestoResponse crear(...) { ... }
```
**`PedidoController`**: una sola anotación **a nivel de clase**, con su import `pe.com.pevisa.repuesto.seguridad.PuedeVerPedidos`:
```java
@PuedeVerPedidos
@RestController
@RequestMapping("/api/v1/pedidos")
public class PedidoController { ... }
```
(`UsuarioController` ya trae `@SoloAdmin`.)

**Por qué:** cada anotación es `@PreAuthorize` con un nombre de negocio. Mira `PuedeModificarCatalogo`:
```java
@PreAuthorize("hasAnyRole('ALMACEN','ADMIN')")
public @interface PuedeModificarCatalogo { }
```
Cambiar quién puede qué es editar **una línea** en un archivo, no buscar expresiones repartidas por los controllers.

**Pregunta:** si alguien agrega un endpoint nuevo y olvida la anotación, ¿quién entra? Cualquier usuario autenticado, porque
`anyRequest().authenticated()` solo exige estar autenticado. Por eso existe `SeguridadAutorizacionTest`, que recorre cada endpoint con cada rol y exige el resultado exacto de la tabla (lo copiarás al final).

## Paso 12 · Seguridad en el contrato OpenAPI (`TODO 12`)
**Qué:** que Swagger UI muestre el candado y que el contrato (y el cliente Angular generado) sepan que hay que enviar el token y que puede haber 401/403.

En `OpenApiConfig`, agrega los imports:
```java
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import pe.com.pevisa.repuesto.seguridad.Publico;
```
Al final del bean `pevisaOpenAPI()`, antes del `;`, encadena:
```java
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
```
Y agrega estos dos métodos a la clase:
```java
@Bean
public OperationCustomizer respuestasDeSeguridad() {
    return (operacion, metodo) -> {
        if (AnnotatedElementUtils.hasAnnotation(metodo.getMethod(), Publico.class)) {
            operacion.setSecurity(List.of());        // sin candado
            return operacion;
        }
        operacion.getResponses().addApiResponse("401",
                respuestaProblema("No autenticado: token ausente, inválido o vencido (NO_AUTENTICADO)"));
        boolean tieneRegla = AnnotatedElementUtils.hasAnnotation(metodo.getMethod(), PreAuthorize.class)
                || AnnotatedElementUtils.hasAnnotation(metodo.getBeanType(), PreAuthorize.class);
        if (tieneRegla) {
            operacion.getResponses().addApiResponse("403",
                    respuestaProblema("Autenticado, pero su rol no permite esta operación (PROHIBIDO)"));
        }
        return operacion;
    };
}

private ApiResponse respuestaProblema(String descripcion) {
    return new ApiResponse()
            .description(descripcion)
            .content(new Content().addMediaType("application/problem+json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/Problema"))));
}
```
**Por qué un `OperationCustomizer` y no un `@ApiResponse` por método:**
- Es una regla transversal. Con una anotación hay que acordarse de ponerla en cada endpoint nuevo.
- Un `@ApiResponse` en un método **elimina la respuesta 200 generada** (la trampa de SB-06). El customizer solo agrega.
- Los endpoints `@Publico` quedan sin candado. La lista pública existe en dos sitios (`SeguridadConfig` y `@Publico`);
  `OpenApiContratoTest` impide que diverjan.

## Paso 13 · Configuración (`TODO 13`)
**Archivo:** `src/main/resources/application.yml`. Reemplaza el comentario `# TODO 13` por:
```yaml
# ── Seguridad (SB-08) ───────────────────────────────────────────────────────
app:
  seguridad:
    jwt:
      secreto: ${JWT_SECRET:}          # sin valor por defecto, a propósito
      emisor: pevisa-repuestos
      expiracion: 30m
    cors:
      origenes-permitidos: ${CORS_ORIGENES:http://localhost:4200}
    admin-inicial:
      usuario: ${ADMIN_USUARIO:}
      password: ${ADMIN_PASSWORD:}
```
Y en `management.endpoint.health`, cambia `show-details: always` por:
```yaml
      show-details: when-authorized
      roles: ADMIN
```
**Por qué:**
- **¿Por qué el secreto no tiene valor por defecto?** Un secreto en `application.yml` terminaría en producción, y con él cualquiera
  podría firmar un token de administrador. `JwtProperties` hace que la aplicación no arranque sin `JWT_SECRET`: es más seguro que arrancar "funcionando" con un secreto adivinable.
- `origenes-permitidos` es una lista de páginas web autorizadas a llamar a la API desde un navegador.
- `admin-inicial` resuelve el problema del huevo y la gallina: solo un ADMIN crea usuarios, pero al empezar no hay ninguno.
  `AdminInicial` crea uno al arrancar **solo si la tabla está vacía**.
- `show-details: when-authorized`: `/actuator/health` es público (lo usan los balanceadores), pero los detalles (versión de la BD, estado de Redis) solo los ve un ADMIN.

---

## Ejecutar y probar
Si tienes el usuario `intruso` del paso 1, bórralo ahora (ver la nota allí).
```bash
docker compose up -d
export JWT_SECRET=$(openssl rand -base64 48)
export ADMIN_USUARIO=admin
export ADMIN_PASSWORD='una-clave-larga-y-unica'    # solo para el primer arranque
mvn spring-boot:run
```
El log debe decir `Administrador inicial creado: 'admin'. Quite ADMIN_PASSWORD del entorno.` Luego quita `ADMIN_PASSWORD` del entorno.

| Variable | Para qué | Por defecto |
|----------|----------|-------------|
| `JWT_SECRET` | Clave de firma, mínimo 32 caracteres | ninguno: obligatoria |
| `ADMIN_USUARIO`, `ADMIN_PASSWORD` | Primer administrador | vacío |
| `CORS_ORIGENES` | Orígenes del navegador permitidos | `http://localhost:4200` |

**Prueba 1: sin el secreto no arranca.** En otra terminal, `unset JWT_SECRET && mvn spring-boot:run` debe terminar con:
```
APPLICATION FAILED TO START
    Property: app.seguridad.jwt.secreto
    Reason: Falta el secreto del JWT: defina la variable de entorno JWT_SECRET
```

**Prueba 2: repetir el curl del problema.** ¿Qué responde ahora?
```bash
curl -si -X POST localhost:8080/api/v1/usuarios -H 'Content-Type: application/json' \
  -d '{"username":"intruso","password":"una-clave-larga-1","nombre":"Intruso","roles":["ADMIN"]}'
```
Debe ser **401** con `WWW-Authenticate: Bearer` y `"codigo": "NO_AUTENTICADO"`.

**Prueba 3: login y uso del token.**
```bash
TOKEN=$(curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"una-clave-larga-y-unica"}' | jq -r .accessToken)

curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/repuestos                                    # 401
curl -s -o /dev/null -w '%{http_code}\n' localhost:8080/api/v1/repuestos -H "Authorization: Bearer $TOKEN"  # 200
curl -s localhost:8080/api/v1/auth/me -H "Authorization: Bearer $TOKEN"
```

**Prueba 4: qué ve cualquiera que tenga el token.** Decodifica la parte del medio:
```bash
echo "$TOKEN" | cut -d. -f2 | tr '_-' '/+' | base64 -d 2>/dev/null; echo
```
Verás `iss`, `sub`, `iat`, `exp`, `jti` y `roles`. Es legible por cualquiera: **firmado, no cifrado.**

**Prueba 5: un usuario por rol y la matriz.** Crea uno por rol (como ADMIN):
```bash
crear() { curl -s -X POST localhost:8080/api/v1/usuarios -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$1\",\"password\":\"clave-larga-de-prueba-1\",\"nombre\":\"$1\",\"roles\":[\"$2\"]}" >/dev/null; }
crear rosa.consulta CONSULTA; crear vera.ventas VENTAS; crear alma.almacen ALMACEN

token() { curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
  -d "{\"username\":\"$1\",\"password\":\"clave-larga-de-prueba-1\"}" | jq -r .accessToken; }
codigo() { curl -s -o /dev/null -w '%{http_code}\n' "${@:2}" -H "Authorization: Bearer $(token $1)"; }

codigo rosa.consulta localhost:8080/api/v1/repuestos          # 200
codigo rosa.consulta localhost:8080/api/v1/pedidos            # 403
codigo vera.ventas   localhost:8080/api/v1/pedidos            # 200
codigo vera.ventas   -X DELETE localhost:8080/api/v1/repuestos/1   # 403
codigo alma.almacen  localhost:8080/api/v1/pedidos            # 403
codigo alma.almacen  localhost:8080/actuator/flyway           # 403
codigo rosa.consulta -X POST localhost:8080/api/v1/usuarios -H 'Content-Type: application/json' \
  -d '{"username":"x","password":"clave-larga-de-prueba-1","nombre":"x","roles":["CONSULTA"]}'   # 403
```
Compara cada resultado con la tabla de roles del inicio.

**Prueba 6: login que no revela usuarios.** Estos dos deben dar exactamente el mismo cuerpo (`CREDENCIALES_INVALIDAS`):
```bash
curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' -d '{"username":"rosa.consulta","password":"incorrecta-incorrecta"}'
curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' -d '{"username":"nadie.existe","password":"incorrecta-incorrecta"}'
```
En Swagger UI (`/swagger-ui.html`), el botón **Authorize** acepta el token.

## Cerrar con los tests de `solution/`
Los tests de `start/` no cubren la seguridad. Copia desde `solution/`:
```bash
cp -r ../solution/src/test/java/pe/com/pevisa/repuesto/seguridad src/test/java/pe/com/pevisa/repuesto/
cp ../solution/src/test/java/pe/com/pevisa/repuesto/service/{AuthServiceTest,UsuarioServiceTest}.java src/test/java/pe/com/pevisa/repuesto/service/
cp ../solution/src/test/java/pe/com/pevisa/repuesto/repository/UsuarioRepositoryTest.java src/test/java/pe/com/pevisa/repuesto/repository/
cp ../solution/src/test/java/pe/com/pevisa/repuesto/config/{JwtPropertiesTest,OpenApiContratoTest}.java src/test/java/pe/com/pevisa/repuesto/config/
mvn test            # 245 tests
```
| Test | Cantidad |
|------|----------|
| `SeguridadAutorizacionTest` (matriz de permisos) | 77 |
| `AuthIntegracionTest` (de punta a punta, con ataques) | 20 |
| `OpenApiContratoTest` | 23 |
| `AuthServiceTest`, `UsuarioServiceTest`, `UsuarioRepositoryTest` | 8 + 6 + 6 |
| `JwtPropertiesTest`, `AdminInicialTest`, `ToStringSeguroTest` | 5 + 3 + 3 |
| Heredados de SB-07 | resto |
| **Total** | **245** |

No necesitan Docker.

## Ejercicios
1. **Romper la matriz.** Agrega `'VENTAS'` a `@PuedeModificarCatalogo` y ejecuta `SeguridadAutorizacionTest`. ¿Cuántos casos fallan? Revierte.
2. **Los ataques contra el token.** Lee `AuthIntegracionTest#tokensMalos`. Cada uno se prueba con un control positivo (el token correcto da 200):

   | Ataque | Qué intenta | Resultado |
   |--------|-------------|-----------|
   | Clave adivinada | Firmar un token de ADMIN sin conocer el secreto | 401 |
   | `"alg": "none"` | Un token sin firma que pide ADMIN | 401 |
   | Payload adulterado | Cambiar `roles` a ADMIN reutilizando la firma | 401 |
   | Vencido | Reutilizar un token viejo | 401 |
   | Otro emisor | Un token válido de otro sistema con la misma clave | 401 |
   | **Control**: token correcto | | 200 |

   El control importa: sin él, todos los 401 podrían deberse a que nada funciona.
3. **El límite de 72 bytes.** BCrypt solo procesa 72 bytes y Spring Security 7 rechaza las contraseñas más largas con una excepción.
   `@Size(max = 72)` cuenta caracteres, y 40 letras `ñ` ocupan 80 bytes. Crea un usuario con 40 `ñ`: `UsuarioService` responde 400 `CONTRASENA_INVALIDA`. Quita la validación de bytes y verás un 500.
4. **Desafío: el token sobrevive.** Con un token vigente de `rosa.consulta`, desactiva su cuenta en la base:
   `docker exec -it pevisa-postgres psql -U pevisa -d pevisa_db -c "UPDATE usuarios SET activo=false WHERE username='rosa.consulta'"`.
   ¿Qué pasa con el login? ¿Y con el token que ya tenías? ¿Qué cambiaría si la vida del token fuera de 8 horas?

## El límite principal: el token sobrevive
Si se desactiva una cuenta, sus tokens siguen valiendo hasta que vencen: el token se valida sin consultar la base. Lo mismo pasa si a alguien le quitan un rol.

| Mitigación | Costo |
|------------|-------|
| Vida corta (30 minutos, la de hoy) | La exposición es de 30 minutos como máximo. El usuario vuelve a iniciar sesión. |
| Refresh token de vida larga | Al renovar sí se consulta la base y se nota la desactivación. Hay que guardar y revocar los refresh tokens. |
| Lista de revocación por `jti` (p. ej. en Redis) | Una consulta por petición: se pierde parte de la ventaja de no tener estado. |

Hoy solo se implementa la vida corta. En SB-09, Keycloak trae resueltos los refresh tokens y la revocación.

## Dónde mirar más
`guia.html` explica el porqué con más detalle: contraseñas, anatomía del JWT, la cadena de filtros, los hallazgos de la sesión y la prueba de que los tests detectan defensas rotas.

## Qué se verificó y qué no
Verificado contra la aplicación en ejecución (perfil `test` con H2, un Redis real y un secreto generado con `openssl`):
login y token, la matriz de permisos con usuarios reales, los cinco ataques contra el token con su control positivo,
respuestas idénticas para causas de login distintas, ausencia de contraseñas y del secreto en el log, CORS, actuator
y el fallo de arranque sin secreto.

No verificado: Postgres real (solo H2), Swagger UI en el navegador, y la carga del sistema bajo muchos logins (BCrypt es costoso a propósito).

## H2 2.5.252
Spring Boot 4.1.2 trae H2 2.4.240, que tiene un defecto: una `CHECK` con varios valores (como `usuario_roles_rol_ck`)
falla con `Check constraint invalid` cuando se evalúa desde una conexión distinta a la que la creó. Este módulo fija
`h2.version` a 2.5.252 en el `pom.xml`, que lo corrige. Solo afecta a los tests. Quitarlo al subir de Spring Boot.

## Limitaciones conocidas
- Sin refresh tokens ni revocación: un token vale hasta que vence (30 minutos), aunque se desactive la cuenta o cambien sus roles.
- Sin límite de intentos de login (SB-13).
- Solo se pueden crear usuarios; no hay desactivación, cambio de roles ni de contraseña.
- La documentación OpenAPI es pública; en producción se desactiva.

## Siguiente sesión
**SB-09 · Keycloak**: cuentas, login, refresh tokens y revocación en un servidor de identidad. Cambia el `JwtDecoder` (RS256 con
la clave pública de Keycloak) y el claim de los roles; la cadena de filtros y la matriz de permisos quedan igual.
