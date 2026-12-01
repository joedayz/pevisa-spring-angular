package pe.com.pevisa.repuesto.config;

/**
 * TODO 10: Anotar con @Configuration y crear dos beans:
 *   - OpenAPI pevisaOpenAPI(): Info con título "PEVISA Repuestos API", versión "v1",
 *     descripción y contacto, más un Server para http://localhost:8080.
 *   - GroupedOpenApi apiV1(): grupo "v1" con pathsToMatch("/api/v1/**").
 *
 *   Pregunta: ¿para qué sirve publicar un grupo por versión cuando solo existe v1?
 *   Después abrir http://localhost:8080/swagger-ui.html y /v3/api-docs.
 */
public class OpenApiConfig {
}
