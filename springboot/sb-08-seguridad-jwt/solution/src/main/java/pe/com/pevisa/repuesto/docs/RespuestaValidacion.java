package pe.com.pevisa.repuesto.docs;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Anotación compuesta: documenta el 400 de validación (cuerpo, parámetros de ruta y de consulta).
 *
 * OJO: en cuanto un método declara cualquier @ApiResponse, springdoc deja de generar
 * por su cuenta la respuesta de éxito. Hay que declarar el 200, 201 o 204 a mano.
 * OpenApiContratoTest comprueba que ninguna operación se quede sin respuesta 2xx.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "400", description = "La solicitud no cumple las validaciones; `errores` lista cada campo o parámetro inválido",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemaApi.class)))
public @interface RespuestaValidacion {
}
