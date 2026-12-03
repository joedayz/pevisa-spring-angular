package pe.com.pevisa.repuesto.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test del CONTRATO publicado en /v3/api-docs.
 *
 * Angular genera su cliente a partir de este documento. Si alguien cambia un
 * controller o un DTO y el contrato cambia sin querer (un campo que deja de ser
 * obligatorio, una respuesta de error que desaparece), este test lo detecta en
 * el build, no cuando el frontend se rompe.
 *
 * Arranca la aplicación completa con el perfil "test" (H2, sin Postgres ni
 * Redis: la conexión a Redis es perezosa y no se usa en estas peticiones).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiContratoTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    @DisplayName("El documento OpenAPI se publica con título y versión")
    void publicaInfo() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("PEVISA Repuestos API"))
                .andExpect(jsonPath("$.info.version").value("v1"));
    }

    @Test
    @DisplayName("Están todos los endpoints de repuestos y pedidos")
    void incluyeEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/repuestos'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/paginado'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/stock-bajo'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/buscar'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/pedidos'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/pedidos/{numeroPedido}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/pedidos/repuesto/{codigo}/resumen'].get").exists());
    }

    @Test
    @DisplayName("Las validaciones de Bean Validation llegan al contrato como campos obligatorios")
    void requestTieneCamposObligatorios() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.RepuestoRequest.required").isArray())
                .andExpect(jsonPath("$.components.schemas.RepuestoRequest.required[?(@ == 'codigo')]").exists())
                .andExpect(jsonPath("$.components.schemas.RepuestoRequest.required[?(@ == 'precio')]").exists())
                .andExpect(jsonPath("$.components.schemas.RepuestoRequest.required[?(@ == 'stock')]").exists())
                .andExpect(jsonPath("$.components.schemas.RepuestoRequest.properties.codigo.maxLength").value(50));
    }

    @Test
    @DisplayName("El 404 se documenta con cuerpo problem+json (anotación compuesta)")
    void errorNoEncontradoDocumentado() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].get.responses['404'].content['application/problem+json']").exists());
    }

    @Test
    @DisplayName("El 400 de validación se documenta en POST y PUT")
    void errorValidacionDocumentado() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/repuestos'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].put.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos'].post.responses['201']").exists());
    }

    /**
     * Trampa de springdoc: en cuanto un método declara un @ApiResponse (por ejemplo el 404),
     * deja de generar la respuesta de éxito. El cliente de Angular queda sin tipo de retorno.
     * Este test recorre TODAS las operaciones, así que también cubre las que se agreguen después.
     */
    @Test
    @DisplayName("Toda operación documenta una respuesta de éxito (2xx)")
    @SuppressWarnings("unchecked")
    void todaOperacionTieneRespuestaExitosa() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Map<String, Map<String, Object>>> paths = (Map<String, Map<String, Map<String, Object>>>) doc.get("paths");

        Map<String, String> sinExito = new TreeMap<>();
        paths.forEach((ruta, operaciones) -> operaciones.forEach((metodo, op) -> {
            Map<String, Object> respuestas = (Map<String, Object>) op.get("responses");
            boolean hayExito = respuestas.keySet().stream().anyMatch(c -> c.startsWith("2"));
            if (!hayExito) sinExito.put(metodo.toUpperCase() + " " + ruta, respuestas.keySet().toString());
        }));

        assertThat(sinExito).as("operaciones sin respuesta 2xx (solo declaran errores)").isEmpty();
    }

    @Test
    @DisplayName("Las respuestas de éxito con cuerpo se documentan como application/json")
    @SuppressWarnings("unchecked")
    void exitoEsJson() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Map<String, Map<String, Object>>> paths = (Map<String, Map<String, Map<String, Object>>>) doc.get("paths");

        Map<String, String> incorrectas = new TreeMap<>();
        paths.forEach((ruta, operaciones) -> operaciones.forEach((metodo, op) -> {
            Map<String, Map<String, Object>> respuestas = (Map<String, Map<String, Object>>) op.get("responses");
            respuestas.forEach((codigo, resp) -> {
                Map<String, Object> contenido = (Map<String, Object>) resp.get("content");
                if (codigo.startsWith("2") && contenido != null && !contenido.containsKey("application/json")) {
                    incorrectas.put(metodo.toUpperCase() + " " + ruta + " " + codigo, contenido.keySet().toString());
                }
            });
        }));

        assertThat(incorrectas).isEmpty();
    }

    @Test
    @DisplayName("GET /repuestos/{id} devuelve el schema RepuestoResponse en el 200")
    void getPorIdDeclaraTipoDeRetorno() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/RepuestoResponse"));
    }

    private Map<String, Object> documento() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readValue(json, Map.class);
    }

    @Test
    @DisplayName("El grupo v1 publica su propio documento")
    void grupoV1() throws Exception {
        mockMvc.perform(get("/v3/api-docs/v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos']").exists());
    }

    @Test
    @DisplayName("Swagger UI responde")
    void swaggerUi() throws Exception {
        // /swagger-ui.html redirige a la página real de la UI
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }
}
