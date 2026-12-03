package pe.com.pevisa.repuesto.docs;

import io.swagger.v3.oas.annotations.media.Schema;
import pe.com.pevisa.repuesto.exception.CodigoError;
import pe.com.pevisa.repuesto.exception.ErrorCampo;

import java.util.List;

/**
 * Describe en el contrato OpenAPI el cuerpo de TODA respuesta de error.
 *
 * Esta clase NO se usa en tiempo de ejecución: el cuerpo real es el ProblemDetail
 * de Spring con propiedades adicionales. ProblemDetail, visto por springdoc, solo
 * tiene un mapa genérico "properties", y el cliente de Angular no sabría que
 * existen `codigo` ni `errores`. Con este record el contrato los declara.
 * GlobalExceptionHandlerTest comprueba que el JSON real tiene estos mismos campos.
 */
@Schema(name = "Problema", description = "Cuerpo de todo error (RFC 7807, application/problem+json) con extensiones de PEVISA")
public record ProblemaApi(
        @Schema(description = "URI que identifica el tipo de error", example = "https://pevisa.com.pe/errores/repuesto-no-encontrado")
        String type,
        @Schema(description = "Resumen corto, igual para todos los errores del mismo tipo", example = "Repuesto no encontrado")
        String title,
        @Schema(description = "Status HTTP", example = "404")
        int status,
        @Schema(description = "Explicación para una persona. No usar para tomar decisiones en código: puede cambiar de redacción.",
                example = "No se encontró el repuesto con id: 99")
        String detail,
        @Schema(description = "Ruta de la petición que falló", example = "/api/v1/repuestos/99")
        String instance,
        @Schema(description = "Código estable del error. Es lo que el cliente debe usar para decidir qué hacer.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        CodigoError codigo,
        @Schema(description = "Solo en errores 500. Identificador para que soporte encuentre la causa en el log del servidor.",
                example = "6f1c2a9e-8f4b-4b53-9a52-3f2f8f6d7c10", nullable = true)
        String errorId,
        @Schema(description = "Solo en errores de validación (400): cada campo o parámetro inválido.", nullable = true)
        List<ErrorCampo> errores
) {
}
