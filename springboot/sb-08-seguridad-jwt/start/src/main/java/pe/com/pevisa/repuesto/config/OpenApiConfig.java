package pe.com.pevisa.repuesto.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
/**
 * TODO 12: Agregar el esquema "bearerAuth" (HTTP, bearer, JWT) y exigirlo por defecto con addSecurityItem.
 *          Luego un OperationCustomizer que agregue 401 a todo endpoint no @Publico y 403 a los que tienen
 *          @PreAuthorize (en el método o en la clase). Pregunta: ¿por qué un customizer y no un @ApiResponse
 *          por método? (Recordar la trampa de SB-06.)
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
                        .description("Desarrollo local")));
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
