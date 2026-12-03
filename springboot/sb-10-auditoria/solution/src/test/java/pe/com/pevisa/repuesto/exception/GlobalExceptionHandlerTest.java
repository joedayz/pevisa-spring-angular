package pe.com.pevisa.repuesto.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pe.com.pevisa.repuesto.config.SeguridadConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import pe.com.pevisa.repuesto.controller.PedidoController;
import pe.com.pevisa.repuesto.controller.RepuestoController;
import pe.com.pevisa.repuesto.model.Repuesto;
import pe.com.pevisa.repuesto.service.PedidoService;
import pe.com.pevisa.repuesto.service.RepuestoService;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Comprueba lo que el cliente RECIBE ante cada tipo de error: status, tipo de
 * contenido, `codigo` y, tan importante como eso, lo que NO debe aparecer
 * (SQL, nombres de clases, mensajes de drivers).
 *
 * @WebMvcTest levanta solo la capa web (controllers + @RestControllerAdvice); los
 * services son mocks que lanzan la excepción que se quiere provocar.
 */
@Import(SeguridadConfig.class)   // la seguridad REAL: así los tests ejercitan las mismas reglas que producción
@WithMockUser(roles = "ADMIN")          // autenticado con todos los permisos; los tests de roles están en SeguridadAutorizacionTest
@WebMvcTest(controllers = {RepuestoController.class, PedidoController.class})
class GlobalExceptionHandlerTest {

    @MockitoBean JwtDecoder jwtDecoder;   // requerido por oauth2ResourceServer; estos tests no validan tokens reales

    private static final String PROBLEM_JSON = "application/problem+json";

    @Autowired MockMvc mockMvc;
    @MockitoBean RepuestoService repuestoService;
    @MockitoBean pe.com.pevisa.repuesto.service.HistorialService historialService;   // SB-10
    @MockitoBean PedidoService pedidoService;

    private static final String BODY_VALIDO = """
            {"codigo":"EMP-001","descripcion":"Empaquetadura","division":"BOSCH",
             "marca":"Bosch","precio":50.00,"stock":10}""";

    // ══════════════════════════════════════════════════════════════════════
    // Errores de negocio
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("404 de negocio: problem+json con código, type, title e instance")
    void noEncontrado() throws Exception {
        when(repuestoService.buscarPorId(99L)).thenThrow(new RepuestoNotFoundException(99L));

        mockMvc.perform(get("/api/v1/repuestos/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").value("REPUESTO_NO_ENCONTRADO"))
                .andExpect(jsonPath("$.title").value("Repuesto no encontrado"))
                .andExpect(jsonPath("$.type").value("https://pevisa.com.pe/errores/repuesto-no-encontrado"))
                .andExpect(jsonPath("$.detail").value("No se encontró el repuesto con id: 99"))
                .andExpect(jsonPath("$.instance").value("/api/v1/repuestos/99"));
    }

    @Test
    @DisplayName("Un pedido inexistente tiene su propio código, distinto al del repuesto")
    void pedidoNoEncontrado() throws Exception {
        when(pedidoService.buscarPorNumero("XXX")).thenThrow(new PedidoNotFoundException("XXX"));

        mockMvc.perform(get("/api/v1/pedidos/XXX"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PEDIDO_NO_ENCONTRADO"))
                .andExpect(jsonPath("$.title").value("Pedido no encontrado"));
    }

    @Test
    @DisplayName("Código duplicado: 409 CODIGO_DUPLICADO")
    void codigoDuplicado() throws Exception {
        when(repuestoService.crear(any())).thenThrow(new CodigoDuplicadoException("EMP-001"));

        mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content(BODY_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("CODIGO_DUPLICADO"))
                .andExpect(jsonPath("$.detail").value("Ya existe un repuesto con el código: EMP-001"));
    }

    @Test
    @DisplayName("Versión desactualizada: 409 CONFLICTO_VERSION, distinguible del código duplicado")
    void conflictoVersion() throws Exception {
        when(repuestoService.actualizar(any(), any())).thenThrow(new ConflictoVersionException(1L, 3L, 5L));

        mockMvc.perform(put("/api/v1/repuestos/1").contentType(MediaType.APPLICATION_JSON).content(BODY_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICTO_VERSION"));
    }

    // ══════════════════════════════════════════════════════════════════════
    // Base de datos y concurrencia
    // ══════════════════════════════════════════════════════════════════════

    private DataIntegrityViolationException violacion(String constraint) {
        var causa = new org.hibernate.exception.ConstraintViolationException(
                "could not execute statement", new SQLException("ERROR: duplicate key value violates unique constraint"),
                "insert into repuestos (codigo, descripcion) values (?, ?)",
                org.hibernate.exception.ConstraintViolationException.ConstraintKind.UNIQUE, constraint);
        return new DataIntegrityViolationException("could not execute statement", causa);
    }

    @Test
    @DisplayName("UNIQUE de código violado en la BD (carrera entre dos POST): 409 CODIGO_DUPLICADO sin exponer el SQL")
    void uniqueViolado() throws Exception {
        when(repuestoService.crear(any())).thenThrow(violacion("repuestos_codigo_uq"));

        MvcResult r = mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content(BODY_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CODIGO_DUPLICADO"))
                .andReturn();

        assertThat(r.getResponse().getContentAsString())
                .doesNotContainIgnoringCase("insert into")
                .doesNotContainIgnoringCase("violates")
                .doesNotContain("repuestos_codigo_uq");
    }

    @Test
    @DisplayName("Otra constraint violada: 409 CONFLICTO_DATOS genérico")
    void otraConstraint() throws Exception {
        when(repuestoService.crear(any())).thenThrow(violacion("repuestos_division_ck"));

        mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content(BODY_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICTO_DATOS"));
    }

    @Test
    @DisplayName("Bloqueo optimista de Hibernate: 409 CONFLICTO_VERSION")
    void bloqueoOptimista() throws Exception {
        when(repuestoService.actualizar(any(), any()))
                .thenThrow(new ObjectOptimisticLockingFailureException(Repuesto.class, 1L));

        mockMvc.perform(put("/api/v1/repuestos/1").contentType(MediaType.APPLICATION_JSON).content(BODY_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICTO_VERSION"));
    }

    // ══════════════════════════════════════════════════════════════════════
    // Validación
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Cuerpo inválido: 400 con TODOS los campos que fallaron, no solo el primero")
    void validacionListaTodosLosCampos() throws Exception {
        String invalido = """
                {"codigo":"","descripcion":"x","division":"ZZZ","marca":"Bosch","precio":-5,"stock":-1}""";

        mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errores[*].campo", hasItems("codigo", "division", "precio", "stock")))
                .andExpect(jsonPath("$.errores[?(@.campo=='division')].mensaje",
                        hasItem(startsWith("debe ser una de: EMPAQUETADURAS"))))
                // Todos los mensajes en español: sin el texto por defecto de Hibernate Validator.
                // (Esto lo detectó la prueba contra el servidor real, no la suite: faltaban los message=.)
                .andExpect(jsonPath("$.errores[?(@.campo=='precio')].mensaje", hasItem("El precio debe ser mayor a cero")))
                .andExpect(jsonPath("$.errores[?(@.campo=='stock')].mensaje", hasItem("El stock no puede ser negativo")))
                .andExpect(jsonPath("$.errores[*].mensaje", not(hasItem(containsString("must be")))));
    }

    @Test
    @DisplayName("Los límites de longitud también responden en español")
    void longitudesEnEspanol() throws Exception {
        String largo = "x".repeat(51);
        String body = "{\"codigo\":\"" + largo + "\",\"descripcion\":\"d\",\"division\":\"BOSCH\",\"marca\":\"m\",\"precio\":1,\"stock\":1}";

        mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo=='codigo')].mensaje", hasItem("El código no puede superar 50 caracteres")));
    }

    @Test
    @DisplayName("Un campo en blanco da un solo mensaje, no dos (@NotBlank y @DivisionValida no se pisan)")
    void campoEnBlancoUnSoloMensaje() throws Exception {
        String sinDivision = """
                {"codigo":"A","descripcion":"d","division":"","marca":"m","precio":1,"stock":1}""";

        mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content(sinDivision))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo=='division')]", hasSize(1)))
                .andExpect(jsonPath("$.errores[?(@.campo=='division')].mensaje", hasItem("La división es obligatoria")));
    }

    @Test
    @DisplayName("Parámetros de consulta fuera de rango: 400 con el nombre del parámetro")
    void parametrosFueraDeRango() throws Exception {
        mockMvc.perform(get("/api/v1/repuestos/paginado?pagina=-1&tamano=0&ordenarPor=secreto"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errores[*].campo", hasItems("pagina", "tamano", "ordenarPor")));
    }

    @Test
    @DisplayName("tamano por encima de 100 se rechaza: evita pedir 'toda la tabla' de un golpe")
    void tamanoMaximo() throws Exception {
        mockMvc.perform(get("/api/v1/repuestos/paginado?tamano=101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[?(@.campo=='tamano')].mensaje", hasItem("no puede superar 100")));
    }

    @Test
    @DisplayName("Parámetro obligatorio en blanco: 400 VALIDACION_FALLIDA")
    void parametroEnBlanco() throws Exception {
        // queryParam y no "?q=%20" en la URL: get(String) trata la cadena como plantilla de URI
        // y codificaría el % de nuevo, enviando el texto literal "%20" en lugar de un espacio.
        mockMvc.perform(get("/api/v1/repuestos/buscar").queryParam("q", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errores[0].campo").value("q"));
    }

    // ══════════════════════════════════════════════════════════════════════
    // Solicitudes mal formadas y errores de protocolo
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("JSON mal formado: 400 SOLICITUD_ILEGIBLE sin detalles del parser")
    void jsonMalFormado() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content("{ \"codigo\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_ILEGIBLE"))
                .andReturn();

        assertThat(r.getResponse().getContentAsString())
                .doesNotContain("tools.jackson")
                .doesNotContain("com.fasterxml")
                .doesNotContain("Unexpected end-of-input");
    }

    @Test
    @DisplayName("Tipo de dato incorrecto en el JSON (texto donde va un número): 400 SOLICITUD_ILEGIBLE")
    void tipoIncorrectoEnJson() throws Exception {
        String body = """
                {"codigo":"A","descripcion":"d","division":"BOSCH","marca":"m","precio":1,"stock":"muchos"}""";

        mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_ILEGIBLE"));
    }

    @Test
    @DisplayName("Id con formato inválido: 400 PARAMETRO_INVALIDO, sin repetir el valor recibido en detail")
    void idConFormatoInvalido() throws Exception {
        mockMvc.perform(get("/api/v1/repuestos/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"))
                .andExpect(jsonPath("$.errores[0].campo").value("id"))
                // El detalle no repite lo que el cliente envió. (`instance` sí trae la ruta: es lo que pide RFC 7807.)
                .andExpect(jsonPath("$.detail", not(containsString("abc"))))
                .andExpect(jsonPath("$.errores[0].mensaje", not(containsString("abc"))));
    }

    @Test
    @DisplayName("Parámetro obligatorio ausente (error de Spring MVC): también trae `codigo`")
    void parametroAusente() throws Exception {
        mockMvc.perform(get("/api/v1/repuestos/buscar"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.title").value("Solicitud inválida"));
    }

    @Test
    @DisplayName("Ruta inexistente: 404 RECURSO_NO_ENCONTRADO")
    void rutaInexistente() throws Exception {
        mockMvc.perform(get("/api/v1/nada"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    @DisplayName("Método HTTP no permitido: 405 METODO_NO_PERMITIDO")
    void metodoNoPermitido() throws Exception {
        mockMvc.perform(patch("/api/v1/repuestos/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.codigo").value("METODO_NO_PERMITIDO"));
    }

    @Test
    @DisplayName("Tipo de contenido no soportado: 415 TIPO_CONTENIDO_NO_SOPORTADO")
    void tipoContenidoNoSoportado() throws Exception {
        mockMvc.perform(post("/api/v1/repuestos").contentType(MediaType.TEXT_PLAIN).content("hola"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.codigo").value("TIPO_CONTENIDO_NO_SOPORTADO"));
    }

    // ══════════════════════════════════════════════════════════════════════
    // Error técnico
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Error inesperado: 500 genérico con errorId; el mensaje interno NO llega al cliente")
    void errorInesperadoNoFiltraDetalles() throws Exception {
        when(repuestoService.buscarPorId(1L)).thenThrow(
                new IllegalStateException("fallo conectando a jdbc:postgresql://db-interna:5432/pevisa password=s3cr3t"));

        MvcResult r = mockMvc.perform(get("/api/v1/repuestos/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.errorId", matchesPattern("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")))
                .andReturn();

        assertThat(r.getResponse().getContentAsString())
                .doesNotContain("jdbc")
                .doesNotContain("s3cr3t")
                .doesNotContain("db-interna")
                .doesNotContain("IllegalStateException");
    }

    @Test
    @DisplayName("Cada error inesperado recibe un errorId distinto")
    void errorIdEsUnico() throws Exception {
        when(repuestoService.buscarPorId(1L)).thenThrow(new RuntimeException("boom"));

        String uno = mockMvc.perform(get("/api/v1/repuestos/1")).andReturn().getResponse().getContentAsString();
        String dos = mockMvc.perform(get("/api/v1/repuestos/1")).andReturn().getResponse().getContentAsString();

        assertThat(uno).isNotEqualTo(dos);
    }

    @Test
    @DisplayName("Toda respuesta de error de esta suite incluye `codigo` y es problem+json")
    void todaRespuestaDeErrorTieneCodigo() throws Exception {
        // Recorre un error de cada familia y exige el mismo contrato mínimo.
        when(repuestoService.buscarPorId(2L)).thenThrow(new RepuestoNotFoundException(2L));
        when(repuestoService.buscarPorId(3L)).thenThrow(new RuntimeException("x"));

        for (String ruta : new String[]{"/api/v1/repuestos/2", "/api/v1/repuestos/3", "/api/v1/repuestos/abc",
                "/api/v1/repuestos/buscar", "/api/v1/nada", "/api/v1/repuestos/paginado?tamano=0"}) {
            mockMvc.perform(get(ruta))
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                    .andExpect(jsonPath("$.codigo", notNullValue()))
                    .andExpect(jsonPath("$.title", notNullValue()))
                    .andExpect(jsonPath("$.type", startsWith("https://pevisa.com.pe/errores/")));
        }
    }
}
