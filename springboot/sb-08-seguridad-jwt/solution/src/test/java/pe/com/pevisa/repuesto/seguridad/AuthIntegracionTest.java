package pe.com.pevisa.repuesto.seguridad;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pe.com.pevisa.repuesto.config.JwtProperties;
import pe.com.pevisa.repuesto.model.Rol;
import pe.com.pevisa.repuesto.model.Usuario;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * La seguridad de punta a punta, con la aplicación completa y H2: el login consulta la tabla de usuarios,
 * se emite un token real y ese token pasa por el decodificador y los filtros reales. Nada de esto está mockeado.
 *
 * Los tests usan solo endpoints que no tocan Redis (listar no se cachea).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class AuthIntegracionTest {

    private static final String CLAVE = "una-clave-larga-123";

    @Autowired MockMvc mockMvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtDecoder decoder;
    @Autowired JwtEncoder encoderJwt;
    @Autowired JwtProperties propiedades;

    private final ObjectMapper json = new ObjectMapper();

    // ── utilidades ─────────────────────────────────────────────────────────

    private String unico(String base) {
        return base + "." + UUID.randomUUID().toString().substring(0, 8);
    }

    private Usuario crearUsuario(String username, String clave, boolean activo, Rol... roles) {
        return usuarios.save(Usuario.builder()
                .username(username).passwordHash(encoder.encode(clave)).nombre("Prueba " + username)
                .activo(activo).roles(new HashSet<>(Arrays.asList(roles))).build());
    }

    private MvcResult login(String username, String clave) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username", username, "password", clave)))).andReturn();
    }

    @SuppressWarnings("unchecked")
    private String tokenDe(String username, String clave) throws Exception {
        MvcResult r = login(username, clave);
        assertThat(r.getResponse().getStatus()).as("login de " + username).isEqualTo(200);
        return (String) json.readValue(r.getResponse().getContentAsString(), Map.class).get("accessToken");
    }

    private String tokenAdmin() throws Exception {
        String admin = unico("admin");
        crearUsuario(admin, CLAVE, true, Rol.ADMIN);
        return tokenDe(admin, CLAVE);
    }

    private MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    private static String b64(String texto) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(texto.getBytes(StandardCharsets.UTF_8));
    }

    private JwtClaimsSet.Builder claimsValidos(String sub) {
        Instant ahora = Instant.now();
        return JwtClaimsSet.builder().issuer(propiedades.emisor()).subject(sub)
                .issuedAt(ahora).expiresAt(ahora.plusSeconds(600)).claim("roles", List.of("ADMIN"));
    }

    private String firmar(JwtEncoder e, JwtClaimsSet claims) {
        return e.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    // ══════════════════════════════════════════════════════════════════════
    // Login
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Login correcto: el token trae usuario, roles, emisor y una vida de 30 minutos")
    @SuppressWarnings("unchecked")
    void loginCorrecto() throws Exception {
        String ana = unico("ana");
        crearUsuario(ana, CLAVE, true, Rol.ALMACEN, Rol.VENTAS);

        MvcResult r = login(ana, CLAVE);

        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        Map<String, Object> cuerpo = json.readValue(r.getResponse().getContentAsString(), Map.class);
        assertThat(cuerpo.get("tokenType")).isEqualTo("Bearer");
        assertThat(((Number) cuerpo.get("expiresIn")).longValue()).isEqualTo(1800L);

        Jwt jwt = decoder.decode((String) cuerpo.get("accessToken"));
        assertThat(jwt.getSubject()).isEqualTo(ana);
        // getClaimAsString y no getIssuer(): getIssuer() exige que "iss" sea una URL, como lo es el de Keycloak (SB-09)
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("pevisa-repuestos");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ALMACEN", "VENTAS");
        assertThat(jwt.getExpiresAt().getEpochSecond() - jwt.getIssuedAt().getEpochSecond()).isEqualTo(1800L);
        assertThat(jwt.getId()).isNotBlank();
        // El token no contiene la contraseña ni su hash
        assertThat(jwt.getClaims().toString()).doesNotContain(CLAVE).doesNotContain("bcrypt");
    }

    @Test
    @DisplayName("El usuario no distingue mayúsculas: 'ANA' entra como 'ana'")
    void usuarioSinDistinguirMayusculas() throws Exception {
        String ana = unico("ana");
        crearUsuario(ana, CLAVE, true, Rol.CONSULTA);

        assertThat(login(ana.toUpperCase(), CLAVE).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Usuario inexistente, contraseña incorrecta y cuenta desactivada responden EXACTAMENTE igual")
    void noSeRevelaQueUsuariosExisten() throws Exception {
        String existente = unico("existente");
        String desactivado = unico("desactivado");
        crearUsuario(existente, CLAVE, true, Rol.CONSULTA);
        crearUsuario(desactivado, CLAVE, false, Rol.CONSULTA);

        MvcResult inexistente = login(unico("fantasma"), CLAVE);
        MvcResult claveMala = login(existente, "otra-clave-incorrecta");
        MvcResult inactivo = login(desactivado, CLAVE);

        for (MvcResult r : List.of(inexistente, claveMala, inactivo)) {
            assertThat(r.getResponse().getStatus()).isEqualTo(401);
            assertThat(r.getResponse().getContentAsString()).contains("\"codigo\":\"CREDENCIALES_INVALIDAS\"");
        }
        // Mismo cuerpo, byte por byte: no hay ninguna pista de cuál fue la causa
        assertThat(claveMala.getResponse().getContentAsString()).isEqualTo(inexistente.getResponse().getContentAsString());
        assertThat(inactivo.getResponse().getContentAsString()).isEqualTo(inexistente.getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Una contraseña de 500 caracteres da 401, no un error 500")
    void contrasenaEnormeNoRompe() throws Exception {
        String ana = unico("ana");
        crearUsuario(ana, CLAVE, true, Rol.CONSULTA);

        assertThat(login(ana, "x".repeat(500)).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("Login sin usuario ni contraseña: 400 de validación")
    void loginVacio() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errores[*].campo", hasItems("username", "password")));
    }

    // ══════════════════════════════════════════════════════════════════════
    // Lo que NO debe aparecer en los logs
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("La contraseña nunca se escribe en el log, ni en un login fallido")
    void contrasenaNoVaAlLog(CapturedOutput salida) throws Exception {
        String secreta = "Clave-Muy-Secreta-98765";
        login(unico("fantasma"), secreta);

        assertThat(salida.getAll()).contains("Login fallido").doesNotContain(secreta);
    }

    @Test
    @DisplayName("Un 'usuario' con saltos de línea no puede falsificar líneas del log")
    void inyeccionEnElLog(CapturedOutput salida) throws Exception {
        login("ana\nINFO FALSIFICADO: Login correcto usuario='admin'", CLAVE);

        assertThat(salida.getAll()).contains("(formato inválido)").doesNotContain("INFO FALSIFICADO");
    }

    // ══════════════════════════════════════════════════════════════════════
    // Usar el token
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El token de un login real abre un endpoint protegido; sin él, 401")
    void tokenAbreEndpoints() throws Exception {
        String ana = unico("ana");
        crearUsuario(ana, CLAVE, true, Rol.CONSULTA);
        String token = tokenDe(ana, CLAVE);

        mockMvc.perform(conToken(get("/api/v1/repuestos"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").exists());

        mockMvc.perform(get("/api/v1/repuestos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    @DisplayName("/auth/me devuelve el usuario y los roles tal como están en el token")
    void me() throws Exception {
        String ana = unico("ana");
        crearUsuario(ana, CLAVE, true, Rol.ALMACEN);

        mockMvc.perform(conToken(get("/api/v1/auth/me"), tokenDe(ana, CLAVE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(ana))
                .andExpect(jsonPath("$.roles[0]").value("ALMACEN"));
    }

    @Test
    @DisplayName("Los roles del token gobiernan el acceso real: CONSULTA lee, pero no escribe ni ve pedidos")
    void rolesGobiernanElAcceso() throws Exception {
        String consulta = unico("consulta");
        crearUsuario(consulta, CLAVE, true, Rol.CONSULTA);
        String token = tokenDe(consulta, CLAVE);

        mockMvc.perform(conToken(get("/api/v1/repuestos"), token)).andExpect(status().isOk());
        mockMvc.perform(conToken(post("/api/v1/repuestos"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"X\",\"descripcion\":\"d\",\"division\":\"BOSCH\",\"marca\":\"m\",\"precio\":1,\"stock\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("PROHIBIDO"));
        mockMvc.perform(conToken(get("/api/v1/pedidos"), token)).andExpect(status().isForbidden());
        mockMvc.perform(conToken(get("/api/v1/auth/me"), token)).andExpect(status().isOk());
    }

    // ══════════════════════════════════════════════════════════════════════
    // Ataques contra el token
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Tokens falsificados, adulterados, vencidos o de otro emisor: todos 401")
    @SuppressWarnings("unchecked")
    void tokensMalos() throws Exception {
        String ana = unico("ana");
        crearUsuario(ana, CLAVE, true, Rol.CONSULTA);
        String valido = tokenDe(ana, CLAVE);
        String[] partes = valido.split("\\.");
        Instant ahora = Instant.now();

        // Firmado con OTRA clave: el atacante no conoce JWT_SECRET
        var otraClave = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec("otra-clave-distinta-de-32-caracteres-o-mas!".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        // "alg":"none": un token SIN firma. Un decodificador que acepta el algoritmo que declara el token lo daría por bueno
        String sinFirma = b64("{\"alg\":\"none\",\"typ\":\"JWT\"}") + "."
                + b64("{\"sub\":\"" + ana + "\",\"iss\":\"" + propiedades.emisor() + "\",\"roles\":[\"ADMIN\"],\"exp\":"
                + (ahora.getEpochSecond() + 600) + "}") + ".";
        // Cuerpo adulterado: el atacante se sube a ADMIN y reutiliza la firma original
        String adulterado = partes[0] + "." + b64("{\"sub\":\"" + ana + "\",\"iss\":\"" + propiedades.emisor()
                + "\",\"roles\":[\"ADMIN\"],\"exp\":" + (ahora.getEpochSecond() + 600) + "}") + "." + partes[2];

        Map<String, String> casos = new LinkedHashMap<>();
        casos.put("firmado con otra clave", firmar(otraClave, claimsValidos(ana).build()));
        casos.put("alg none (sin firma)", sinFirma);
        casos.put("payload adulterado con la firma original", adulterado);
        casos.put("vencido hace una hora", firmar(encoderJwt, JwtClaimsSet.builder().issuer(propiedades.emisor()).subject(ana)
                .issuedAt(ahora.minusSeconds(7200)).expiresAt(ahora.minusSeconds(3600)).claim("roles", List.of("ADMIN")).build()));
        casos.put("emisor distinto", firmar(encoderJwt, claimsValidos(ana).issuer("otro-sistema").build()));
        casos.put("basura", "esto.no.es-un-jwt");
        casos.put("vacío", "");

        SoftAssertions todos = new SoftAssertions();
        casos.forEach((nombre, token) -> {
            try {
                MvcResult r = mockMvc.perform(conToken(get("/api/v1/repuestos"), token)).andReturn();
                todos.assertThat(r.getResponse().getStatus()).as(nombre).isEqualTo(401);
                todos.assertThat(r.getResponse().getContentAsString()).as(nombre + " (cuerpo)")
                        .contains("\"codigo\":\"NO_AUTENTICADO\"")
                        // No se filtra el motivo del rechazo
                        .doesNotContainIgnoringCase("signature").doesNotContainIgnoringCase("expired")
                        .doesNotContainIgnoringCase("issuer").doesNotContainIgnoringCase("alg");
            } catch (Exception e) {
                todos.fail(nombre + ": " + e);
            }
        });
        todos.assertAll();
    }

    @Test
    @DisplayName("El token válido de esta misma prueba SÍ entra (control: los rechazos no son un efecto de otra cosa)")
    void controlPositivo() throws Exception {
        String ana = unico("ana");
        crearUsuario(ana, CLAVE, true, Rol.CONSULTA);
        String propio = firmar(encoderJwt, claimsValidos(ana).claim("roles", List.of("CONSULTA")).build());

        mockMvc.perform(conToken(get("/api/v1/repuestos"), propio)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/repuestos").header("Authorization", propio)).andExpect(status().isUnauthorized()); // sin "Bearer "
    }

    @Test
    @DisplayName("LÍMITE CONOCIDO: un token sigue valiendo hasta que vence aunque se desactive la cuenta")
    void tokenSobreviveALaDesactivacion() throws Exception {
        String ana = unico("ana");
        Usuario u = crearUsuario(ana, CLAVE, true, Rol.CONSULTA);
        String token = tokenDe(ana, CLAVE);

        u.setActivo(false);
        usuarios.save(u);

        // Ya no puede iniciar sesión...
        assertThat(login(ana, CLAVE).getResponse().getStatus()).isEqualTo(401);
        // ...pero el token emitido antes sigue abriendo puertas hasta su vencimiento (30 min).
        // Es el precio de un token que se valida sin consultar la base. Se mitiga con vida corta,
        // y se resuelve con refresh tokens + revocación (ver la guía).
        mockMvc.perform(conToken(get("/api/v1/repuestos"), token)).andExpect(status().isOk());
    }

    // ══════════════════════════════════════════════════════════════════════
    // Gestión de usuarios
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Un admin crea un usuario: el hash queda en la BD, nunca la contraseña, y la respuesta no la incluye")
    void adminCreaUsuario() throws Exception {
        String nuevo = unico("nuevo");
        String clave = "clave-del-nuevo-usuario";
        String cuerpo = json.writeValueAsString(Map.of("username", nuevo.toUpperCase(), "password", clave,
                "nombre", "Nuevo Usuario", "roles", List.of("VENTAS")));

        MvcResult r = mockMvc.perform(conToken(post("/api/v1/usuarios"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(nuevo))                       // normalizado a minúsculas
                .andExpect(jsonPath("$.roles[0]").value("VENTAS"))
                .andExpect(jsonPath("$.activo").value(true))
                .andReturn();

        assertThat(r.getResponse().getContentAsString()).doesNotContainIgnoringCase("password").doesNotContain("bcrypt").doesNotContain(clave);

        Usuario enBd = usuarios.findByUsername(nuevo).orElseThrow();
        assertThat(enBd.getPasswordHash()).startsWith("{bcrypt}").doesNotContain(clave);
        assertThat(encoder.matches(clave, enBd.getPasswordHash())).isTrue();
        assertThat(enBd.toString()).doesNotContain(enBd.getPasswordHash());

        // Y el nuevo usuario puede iniciar sesión
        assertThat(login(nuevo, clave).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Un usuario que no es admin no puede crear usuarios")
    void noAdminNoCreaUsuarios() throws Exception {
        String almacen = unico("almacen");
        crearUsuario(almacen, CLAVE, true, Rol.ALMACEN);

        mockMvc.perform(conToken(post("/api/v1/usuarios"), tokenDe(almacen, CLAVE)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"otro.usuario\",\"password\":\"clave-larga-123\",\"nombre\":\"Otro\",\"roles\":[\"ADMIN\"]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Usuario duplicado: 409 USUARIO_DUPLICADO, sin importar mayúsculas")
    void usuarioDuplicado() throws Exception {
        String existente = unico("repetido");
        crearUsuario(existente, CLAVE, true, Rol.CONSULTA);

        mockMvc.perform(conToken(post("/api/v1/usuarios"), tokenAdmin()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", existente.toUpperCase(), "password", CLAVE,
                                "nombre", "Repetido", "roles", List.of("CONSULTA")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("USUARIO_DUPLICADO"));
    }

    @Test
    @DisplayName("Contraseña inválida: corta (400 de validación) o de más de 72 bytes (400 CONTRASENA_INVALIDA, no un 500)")
    void politicaDeContrasenas() throws Exception {
        String admin = tokenAdmin();

        mockMvc.perform(conToken(post("/api/v1/usuarios"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"clave.corta\",\"password\":\"corta\",\"nombre\":\"x\",\"roles\":[\"CONSULTA\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errores[0].campo").value("password"));

        // 40 caracteres "ñ" = 80 bytes: pasa @Size(max=72) pero BCrypt lo rechazaría con una excepción
        mockMvc.perform(conToken(post("/api/v1/usuarios"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", "clave.bytes", "password", "ñ".repeat(40),
                                "nombre", "x", "roles", List.of("CONSULTA")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CONTRASENA_INVALIDA"));
    }

    @Test
    @DisplayName("Un rol que no existe se rechaza con 400")
    void rolInexistente() throws Exception {
        mockMvc.perform(conToken(post("/api/v1/usuarios"), tokenAdmin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rol.malo\",\"password\":\"clave-larga-123\",\"nombre\":\"x\",\"roles\":[\"SUPERUSUARIO\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_ILEGIBLE"));
    }

    // ══════════════════════════════════════════════════════════════════════
    // CORS y actuator
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("CORS: Angular en localhost:4200 puede hacer el preflight sin token; otro origen no")
    void cors() throws Exception {
        mockMvc.perform(options("/api/v1/repuestos")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"))
                .andExpect(header().string("Access-Control-Allow-Headers", containsStringIgnoringCase("authorization")));

        mockMvc.perform(options("/api/v1/repuestos")
                        .header("Origin", "https://sitio-malicioso.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    @DisplayName("Actuator: solo health es público, y sin detalles; el resto exige ADMIN")
    void actuator() throws Exception {
        String consulta = unico("consulta");
        crearUsuario(consulta, CLAVE, true, Rol.CONSULTA);

        // health responde sin token y NO incluye detalles internos (el estado puede ser DOWN: aquí no hay Redis)
        MvcResult anonimo = mockMvc.perform(get("/actuator/health")).andReturn();
        assertThat(anonimo.getResponse().getContentAsString()).doesNotContain("components").doesNotContain("jdbc");

        mockMvc.perform(get("/actuator/flyway")).andExpect(status().isUnauthorized());
        mockMvc.perform(conToken(get("/actuator/flyway"), tokenDe(consulta, CLAVE))).andExpect(status().isForbidden());
        mockMvc.perform(conToken(get("/actuator/flyway"), tokenAdmin())).andExpect(status().isOk());

        // Un ADMIN sí ve los detalles de health
        MvcResult admin = mockMvc.perform(conToken(get("/actuator/health"), tokenAdmin())).andReturn();
        assertThat(admin.getResponse().getContentAsString()).contains("components");
    }
}
