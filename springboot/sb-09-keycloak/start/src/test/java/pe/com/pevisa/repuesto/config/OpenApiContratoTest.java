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

import pe.com.pevisa.repuesto.exception.CodigoError;
import pe.com.pevisa.repuesto.model.Division;

import java.util.Arrays;
import java.util.List;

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

    // ══════════════════════════════════════════════════════════════════════
    // SB-07: los errores son parte del contrato
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("POST y PUT documentan el 409 con cuerpo problem+json")
    void conflictoDocumentado() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/repuestos'].post.responses['409'].content['application/problem+json']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].put.responses['409'].content['application/problem+json']").exists());
    }

    @Test
    @DisplayName("Los endpoints con parámetros validados documentan el 400")
    void validacionDeParametrosDocumentada() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/paginado'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/stock-bajo'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/buscar'].get.responses['400']").exists());
    }

    @Test
    @DisplayName("El schema Problema declara codigo, errores y errorId (no solo el mapa genérico de ProblemDetail)")
    void esquemaProblema() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.Problema.properties.codigo").exists())
                .andExpect(jsonPath("$.components.schemas.Problema.properties.errores").exists())
                .andExpect(jsonPath("$.components.schemas.Problema.properties.errorId").exists())
                .andExpect(jsonPath("$.components.schemas.Problema.required[?(@ == 'codigo')]").exists());
    }

    @Test
    @DisplayName("`codigo` se publica como enum con todos los códigos del catálogo")
    @SuppressWarnings("unchecked")
    void codigosComoEnum() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Object> schemas = (Map<String, Object>) ((Map<String, Object>) doc.get("components")).get("schemas");
        Map<String, Object> problema = (Map<String, Object>) schemas.get("Problema");
        Map<String, Object> props = (Map<String, Object>) problema.get("properties");
        Map<String, Object> codigo = (Map<String, Object>) props.get("codigo");

        List<String> publicados = (List<String>) codigo.get("enum");
        List<String> esperados = Arrays.stream(CodigoError.values()).map(Enum::name).toList();

        assertThat(publicados).containsExactlyInAnyOrderElementsOf(esperados);
    }

    @Test
    @DisplayName("Toda respuesta de error documentada usa el schema Problema")
    @SuppressWarnings("unchecked")
    void erroresUsanProblema() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Map<String, Map<String, Object>>> paths = (Map<String, Map<String, Map<String, Object>>>) doc.get("paths");

        Map<String, String> distintos = new TreeMap<>();
        paths.forEach((ruta, operaciones) -> operaciones.forEach((metodo, op) -> {
            Map<String, Map<String, Object>> respuestas = (Map<String, Map<String, Object>>) op.get("responses");
            respuestas.forEach((codigoHttp, resp) -> {
                if (codigoHttp.startsWith("4") || codigoHttp.startsWith("5")) {
                    Map<String, Object> contenido = (Map<String, Object>) resp.get("content");
                    Map<String, Object> pj = contenido == null ? null : (Map<String, Object>) contenido.get("application/problem+json");
                    Map<String, Object> schema = pj == null ? null : (Map<String, Object>) pj.get("schema");
                    String ref = schema == null ? "(sin schema)" : String.valueOf(schema.get("$ref"));
                    if (!"#/components/schemas/Problema".equals(ref)) {
                        distintos.put(metodo.toUpperCase() + " " + ruta + " " + codigoHttp, ref);
                    }
                }
            });
        }));

        assertThat(distintos).as("errores que no apuntan al schema Problema").isEmpty();
    }

    /**
     * Las divisiones permitidas están escritas a mano en @Schema(allowableValues) y también
     * en el enum Division, que es lo que valida. Este test impide que se desalineen: si
     * alguien agrega una división al enum y olvida el contrato, Angular seguiría
     * ofreciendo una lista incompleta.
     */
    @Test
    @DisplayName("Las divisiones del contrato coinciden con el enum Division que valida")
    @SuppressWarnings("unchecked")
    void divisionesDelContratoCoincidenConElEnum() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Object> schemas = (Map<String, Object>) ((Map<String, Object>) doc.get("components")).get("schemas");
        Map<String, Object> request = (Map<String, Object>) schemas.get("RepuestoRequest");
        Map<String, Object> division = (Map<String, Object>) ((Map<String, Object>) request.get("properties")).get("division");

        List<String> enContrato = (List<String>) division.get("enum");

        assertThat(enContrato).containsExactlyInAnyOrderElementsOf(
                Arrays.stream(Division.values()).map(Enum::name).toList());
    }

    @Test
    @DisplayName("version: la respuesta la incluye y la solicitud no la exige")
    void versionEnElContrato() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.RepuestoResponse.properties.version").exists())
                .andExpect(jsonPath("$.components.schemas.RepuestoRequest.properties.version").exists())
                .andExpect(jsonPath("$.components.schemas.RepuestoRequest.required[?(@ == 'version')]").doesNotExist());
    }

    // ══════════════════════════════════════════════════════════════════════
    // SB-08: la seguridad es parte del contrato
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("El contrato declara el esquema bearerAuth (HTTP Bearer JWT) y lo exige por defecto")
    void esquemaBearer() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray());
    }

    /**
     * La lista de endpoints públicos está escrita en DOS sitios que deben coincidir: SeguridadConfig
     * (quién entra sin token de verdad) y la anotación @Publico (lo que dice el contrato). Este test
     * impide que el contrato afirme "sin candado" en un endpoint que en realidad está protegido, o a la inversa.
     */
    @Test
    @DisplayName("El login es el único endpoint documentado como público")
    @SuppressWarnings("unchecked")
    void soloElLoginEsPublico() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Map<String, Map<String, Object>>> paths = (Map<String, Map<String, Map<String, Object>>>) doc.get("paths");

        List<String> publicos = new java.util.ArrayList<>();
        paths.forEach((ruta, operaciones) -> operaciones.forEach((metodo, op) -> {
            List<Object> seguridad = (List<Object>) op.get("security");
            if (seguridad != null && seguridad.isEmpty()) publicos.add(metodo.toUpperCase() + " " + ruta);
        }));

        assertThat(publicos).containsExactly("POST /api/v1/auth/login");
    }

    @Test
    @DisplayName("Todo endpoint protegido documenta el 401 con el esquema Problema")
    @SuppressWarnings("unchecked")
    void todoProtegidoTiene401() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Map<String, Map<String, Object>>> paths = (Map<String, Map<String, Map<String, Object>>>) doc.get("paths");

        Map<String, String> sin401 = new TreeMap<>();
        paths.forEach((ruta, operaciones) -> operaciones.forEach((metodo, op) -> {
            List<Object> seguridad = (List<Object>) op.get("security");
            boolean publico = seguridad != null && seguridad.isEmpty();
            Map<String, Object> respuestas = (Map<String, Object>) op.get("responses");
            if (!publico && !respuestas.containsKey("401")) sin401.put(metodo.toUpperCase() + " " + ruta, respuestas.keySet().toString());
        }));

        assertThat(sin401).as("endpoints protegidos sin respuesta 401 documentada").isEmpty();
    }

    @Test
    @DisplayName("Los endpoints con regla de rol documentan el 403; /auth/me (solo autenticado) no")
    void documentaElCuarentaYTres() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/repuestos'].get.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/repuestos/{id}'].delete.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/pedidos'].get.responses['403']").exists())   // la regla está en la CLASE
                .andExpect(jsonPath("$.paths['/api/v1/usuarios'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.responses['403']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['403']").doesNotExist());
    }

    @Test
    @DisplayName("Los códigos de seguridad se publican en el enum de `codigo`")
    @SuppressWarnings("unchecked")
    void codigosDeSeguridadEnElEnum() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Object> schemas = (Map<String, Object>) ((Map<String, Object>) doc.get("components")).get("schemas");
        Map<String, Object> codigo = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>) schemas.get("Problema")).get("properties")).get("codigo");

        assertThat((List<String>) codigo.get("enum"))
                .contains("NO_AUTENTICADO", "CREDENCIALES_INVALIDAS", "PROHIBIDO", "USUARIO_DUPLICADO", "CONTRASENA_INVALIDA");
    }

    @Test
    @DisplayName("El esquema de usuario no expone la contraseña ni su hash")
    @SuppressWarnings("unchecked")
    void usuarioNoExponeSecretos() throws Exception {
        Map<String, Object> doc = documento();
        Map<String, Object> schemas = (Map<String, Object>) ((Map<String, Object>) doc.get("components")).get("schemas");
        Map<String, Object> props = (Map<String, Object>) ((Map<String, Object>) schemas.get("UsuarioResponse")).get("properties");

        assertThat(props.keySet()).containsExactlyInAnyOrder("id", "username", "nombre", "activo", "roles");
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
