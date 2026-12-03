package pe.com.pevisa.repuesto.auditoria;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.Advisor;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import pe.com.pevisa.repuesto.seguridad.TokensDePrueba;
import pe.com.pevisa.repuesto.service.RepuestoService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static pe.com.pevisa.repuesto.config.RedisCacheConfig.*;

/**
 * La auditoría de punta a punta, con la aplicación completa: la configuración JPA propia de DataSourceConfig,
 * Envers, Spring Data auditing, el aspecto y la seguridad. Con @DataJpaTest se probaría la configuración
 * automática de Spring Boot, no la nuestra (y una diferencia en el escaneo de entidades pasaría desapercibida).
 *
 * Se reemplazan dos beans: el decodificador JWT (tokens firmados con TokensDePrueba) y el CacheManager
 * (en memoria: las escrituras invalidan la caché y aquí no hay Redis).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class AuditoriaIntegracionTest {

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired RepuestoService repuestoService;

    @TestBean JwtDecoder jwtDecoder;
    @TestBean CacheManager cacheManager;

    static JwtDecoder jwtDecoder() {
        return TokensDePrueba.decodificador();
    }

    static CacheManager cacheManager() {
        return new ConcurrentMapCacheManager(REPUESTOS, REPUESTOS_POR_DIVISION, RESUMEN_VENTAS);
    }

    private final ObjectMapper json = new ObjectMapper();

    private static final String ANA = TokensDePrueba.firmar(TokensDePrueba.acceso("ana.almacen", "ALMACEN").build());
    private static final String ADMIN = TokensDePrueba.firmar(TokensDePrueba.acceso("admin.pevisa", "ADMIN").build());

    private String cuerpo(String codigo, String precio, int stock, Long version) {
        return """
                {"codigo":"%s","descripcion":"Empaquetadura de prueba","division":"BOSCH","marca":"Bosch",
                 "precio":%s,"stock":%d%s}""".formatted(codigo, precio, stock, version == null ? "" : ",\"version\":" + version);
    }

    private JsonNode crearComo(String token, String codigo) throws Exception {
        String r = mockMvc.perform(post("/api/v1/repuestos").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(codigo, "100.00", 10, null)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(r);
    }

    private JsonNode historial(long id) throws Exception {
        return json.readTree(mockMvc.perform(get("/api/v1/repuestos/" + id + "/historial").header("Authorization", "Bearer " + ADMIN))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private String codigo() {
        return "AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    // ══════════════════════════════════════════════════════════════════════
    // Quién creó y quién modificó (Spring Data JPA auditing)
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El autor sale del token: createdBy y updatedBy en la respuesta y en la base de datos")
    void autorDelToken() throws Exception {
        JsonNode creado = crearComo(ANA, codigo());
        long id = creado.get("id").asLong();

        assertThat(creado.get("createdBy").asText()).isEqualTo("ana.almacen");
        assertThat(creado.get("updatedBy").asText()).isEqualTo("ana.almacen");
        assertThat(creado.get("createdAt").isNull()).isFalse();
        assertThat(jdbc.queryForObject("SELECT created_by FROM repuestos WHERE id = ?", String.class, id)).isEqualTo("ana.almacen");
    }

    @Test
    @DisplayName("Al modificar cambia updatedBy; createdBy y createdAt se conservan")
    void modificarConservaAutorOriginal() throws Exception {
        JsonNode creado = crearComo(ANA, codigo());
        long id = creado.get("id").asLong();

        String r = mockMvc.perform(put("/api/v1/repuestos/" + id).header("Authorization", "Bearer " + ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(creado.get("codigo").asText(), "150.00", 7, 0L)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode actualizado = json.readTree(r);

        assertThat(actualizado.get("updatedBy").asText()).isEqualTo("admin.pevisa");
        assertThat(actualizado.get("createdBy").asText()).isEqualTo("ana.almacen");
        assertThat(actualizado.get("createdAt").asText()).isEqualTo(creado.get("createdAt").asText());
    }

    @Test
    @DisplayName("Los repuestos anteriores a V8 quedan marcados 'anterior-a-v8', no con un autor inventado")
    void filasAnteriores() {
        assertThat(jdbc.queryForObject("SELECT created_by FROM repuestos WHERE codigo = 'EMP-TOYOTA-001'", String.class))
                .isEqualTo("anterior-a-v8");
    }

    // ══════════════════════════════════════════════════════════════════════
    // Qué cambió (Envers)
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Historial: ALTA con todos los campos y MODIFICACION solo con los que cambiaron, cada una con su usuario")
    void historialAltaYModificacion() throws Exception {
        JsonNode creado = crearComo(ANA, codigo());
        long id = creado.get("id").asLong();
        mockMvc.perform(put("/api/v1/repuestos/" + id).header("Authorization", "Bearer " + ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(creado.get("codigo").asText(), "150.00", 7, 0L)))
                .andExpect(status().isOk());

        JsonNode h = historial(id);

        assertThat(h).hasSize(2);
        JsonNode alta = h.get(0);
        assertThat(alta.get("tipo").asText()).isEqualTo("ALTA");
        assertThat(alta.get("usuario").asText()).isEqualTo("ana.almacen");
        assertThat(alta.get("cambios")).hasSize(6);
        assertThat(alta.get("cambios").get(0).get("antes").isNull()).isTrue();

        JsonNode mod = h.get(1);
        assertThat(mod.get("tipo").asText()).isEqualTo("MODIFICACION");
        assertThat(mod.get("usuario").asText()).isEqualTo("admin.pevisa");
        assertThat(mod.get("revision").asLong()).isGreaterThan(alta.get("revision").asLong());
        // Solo precio y stock cambiaron; 100.00 → 150.00 y no "100.0" → "150.0"
        assertThat(mod.get("cambios")).hasSize(2);
        assertThat(mod.get("cambios").get(0).get("campo").asText()).isEqualTo("precio");
        assertThat(mod.get("cambios").get(0).get("antes").asText()).isEqualTo("100.00");
        assertThat(mod.get("cambios").get(0).get("despues").asText()).isEqualTo("150.00");
        assertThat(mod.get("cambios").get(1).get("campo").asText()).isEqualTo("stock");
    }

    @Test
    @DisplayName("Un PUT sin cambios reales no genera revisión: Envers solo registra lo que cambió")
    void putSinCambiosNoGeneraRevision() throws Exception {
        JsonNode creado = crearComo(ANA, codigo());
        long id = creado.get("id").asLong();
        mockMvc.perform(put("/api/v1/repuestos/" + id).header("Authorization", "Bearer " + ANA)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(creado.get("codigo").asText(), "100.00", 10, 0L)))
                .andExpect(status().isOk());

        assertThat(historial(id)).hasSize(1);
    }

    @Test
    @DisplayName("Un cambio rechazado (conflicto de versión) no deja rastro en el historial: la transacción se deshizo")
    void rechazadoNoDejaRevision() throws Exception {
        JsonNode creado = crearComo(ANA, codigo());
        long id = creado.get("id").asLong();

        mockMvc.perform(put("/api/v1/repuestos/" + id).header("Authorization", "Bearer " + ANA)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo(creado.get("codigo").asText(), "999.00", 1, 41L)))
                .andExpect(status().isConflict());

        assertThat(historial(id)).hasSize(1);
    }

    @Test
    @DisplayName("Tras eliminar, el historial sobrevive y termina en una BAJA con su usuario")
    void bajaConservaHistorial() throws Exception {
        long id = crearComo(ANA, codigo()).get("id").asLong();
        mockMvc.perform(delete("/api/v1/repuestos/" + id).header("Authorization", "Bearer " + ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/repuestos/" + id).header("Authorization", "Bearer " + ADMIN)).andExpect(status().isNotFound());
        JsonNode h = historial(id);

        assertThat(h).hasSize(2);
        assertThat(h.get(1).get("tipo").asText()).isEqualTo("BAJA");
        assertThat(h.get(1).get("usuario").asText()).isEqualTo("admin.pevisa");
        // store_data_at_delete: la fila de baja conserva los últimos valores
        assertThat(jdbc.queryForObject("SELECT codigo FROM repuestos_aud WHERE id = ? AND revtype = 2", String.class, id)).startsWith("AUD-");
    }

    @Test
    @DisplayName("Repuesto que nunca existió: 404. Repuesto anterior a V8, sin cambios: lista vacía")
    void historialSinRevisiones() throws Exception {
        mockMvc.perform(get("/api/v1/repuestos/999999/historial").header("Authorization", "Bearer " + ADMIN))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("REPUESTO_NO_ENCONTRADO"));

        Long semilla = jdbc.queryForObject("SELECT id FROM repuestos WHERE codigo = 'FIL-BOSCH-001'", Long.class);
        assertThat(historial(semilla)).isEmpty();
    }

    @Test
    @DisplayName("El historial es solo para ADMIN: ALMACEN, que hizo los cambios, no puede verlo")
    void historialSoloAdmin() throws Exception {
        long id = crearComo(ANA, codigo()).get("id").asLong();

        mockMvc.perform(get("/api/v1/repuestos/" + id + "/historial").header("Authorization", "Bearer " + ANA))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("PROHIBIDO"));
    }

    // ══════════════════════════════════════════════════════════════════════
    // Qué se intentó (el aspecto)
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El aspecto registra la operación exitosa con acción, usuario, id y duración")
    void aspectoRegistraExito(CapturedOutput salida) throws Exception {
        long id = crearComo(ANA, codigo()).get("id").asLong();

        assertThat(salida.getAll()).containsPattern(
                "pevisa\\.auditoria\\s*: accion=REPUESTO_CREADO usuario=ana\\.almacen id=" + id + " resultado=OK duracion_ms=\\d+");
    }

    @Test
    @DisplayName("El aspecto registra también los intentos RECHAZADOS, con su código; Envers no los ve")
    void aspectoRegistraRechazos(CapturedOutput salida) throws Exception {
        JsonNode creado = crearComo(ANA, codigo());
        long id = creado.get("id").asLong();
        mockMvc.perform(put("/api/v1/repuestos/" + id).header("Authorization", "Bearer " + ANA)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo(creado.get("codigo").asText(), "1.00", 1, 41L)));

        assertThat(salida.getAll()).containsPattern(
                "accion=REPUESTO_ACTUALIZADO usuario=ana\\.almacen id=" + id + " resultado=RECHAZADO codigo=CONFLICTO_VERSION");
    }

    @Test
    @DisplayName("El aspecto no escribe el cuerpo de la petición en el registro")
    void aspectoNoRegistraDatos(CapturedOutput salida) throws Exception {
        crearComo(ANA, codigo());

        String lineas = salida.getAll().lines().filter(l -> l.contains("pevisa.auditoria")).reduce("", String::concat);
        assertThat(lineas).isNotEmpty().doesNotContain("Empaquetadura de prueba").doesNotContain("100.00");
    }

    @Test
    @DisplayName("Las lecturas no se auditan: solo lo marcado con @Auditada")
    void lecturasNoSeAuditan(CapturedOutput salida) throws Exception {
        mockMvc.perform(get("/api/v1/repuestos").header("Authorization", "Bearer " + ANA)).andExpect(status().isOk());

        assertThat(salida.getAll()).doesNotContain("pevisa.auditoria");
    }

    @Test
    @DisplayName("Orden en el proxy real: el aspecto de auditoría envuelve a la transacción (es más externo)")
    void aspectoPorFueraDeLaTransaccion() {
        assertThat(AopUtils.isAopProxy(repuestoService)).isTrue();
        List<Advisor> advisors = Arrays.asList(((Advised) repuestoService).getAdvisors());

        int auditoria = indice(advisors, a -> a.getAdvice().toString().contains("AuditoriaAspect"));
        int transaccion = indice(advisors, a -> a.getAdvice() instanceof TransactionInterceptor);

        assertThat(auditoria).as("advisor de auditoría").isGreaterThanOrEqualTo(0);
        assertThat(transaccion).as("advisor de transacción").isGreaterThanOrEqualTo(0);
        assertThat(auditoria).as("la auditoría va antes (más afuera) que la transacción").isLessThan(transaccion);
    }

    private static int indice(List<Advisor> advisors, java.util.function.Predicate<Advisor> p) {
        for (int i = 0; i < advisors.size(); i++) if (p.test(advisors.get(i))) return i;
        return -1;
    }
}
