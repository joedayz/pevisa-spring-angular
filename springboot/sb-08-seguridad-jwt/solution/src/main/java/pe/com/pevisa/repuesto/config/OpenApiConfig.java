package pe.com.pevisa.repuesto.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import pe.com.pevisa.repuesto.seguridad.Publico;

import java.util.List;

/**
 * Metadatos del contrato OpenAPI.
 *
 * springdoc lee los controllers al arrancar y construye el documento
 * OpenAPI 3 por reflexión. Esta clase solo agrega lo que el código no dice:
 * título, descripción, contacto y servidores.
 *
 *   /v3/api-docs           → el contrato en JSON (lo consume Angular)
 *   /v3/api-docs.yaml      → el mismo contrato en YAML
 *   /swagger-ui.html       → interfaz para probar la API desde el navegador
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI pevisaOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PEVISA Repuestos API")
                        .version("v1")
                        .description("""
                                Catálogo de repuestos e historial de pedidos de PEVISA.

                                Los errores se devuelven como `application/problem+json` (RFC 7807).
                                """)
                        .contact(new Contact().name("Equipo de TI PEVISA")))
                .servers(List.of(new Server()
                        .url("http://localhost:8080")
                        .description("Desarrollo local")))
                // El esquema de seguridad: "Authorization: Bearer <JWT>". Swagger UI muestra el botón
                // "Authorize" y el generador de Angular sabe que debe enviar el token.
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                // Por defecto TODO endpoint exige el token. Los públicos lo quitan (ver el customizer).
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    /**
     * Agrega a CADA operación protegida las respuestas 401 y 403, sin repetir anotaciones.
     *
     *   401  todo endpoint que no sea @Publico
     *   403  los que tienen una regla de rol (@PreAuthorize, directa o a través de @PuedeLeerCatalogo, etc.)
     *
     * Es un personalizador y no una anotación por método porque es una regla transversal: con una
     * anotación habría que acordarse de ponerla en cada endpoint nuevo. A diferencia de las
     * anotaciones @ApiResponse, esto NO elimina la respuesta de éxito generada (ver la trampa de SB-06).
     * Los endpoints @Publico quedan sin candado.
     */
    @Bean
    public OperationCustomizer respuestasDeSeguridad() {
        return (operacion, metodo) -> {
            if (AnnotatedElementUtils.hasAnnotation(metodo.getMethod(), Publico.class)) {
                operacion.setSecurity(List.of());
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

    /**
     * Un grupo por versión de la API.
     *
     * Hoy solo existe v1. Cuando salga /api/v2 se agrega un segundo grupo y
     * ambos contratos quedan publicados a la vez: los clientes viejos siguen
     * leyendo el de v1 mientras migran.
     *
     *   /v3/api-docs/v1
     */
    @Bean
    public GroupedOpenApi apiV1() {
        return GroupedOpenApi.builder()
                .group("v1")
                .pathsToMatch("/api/v1/**")
                .build();
    }
}
