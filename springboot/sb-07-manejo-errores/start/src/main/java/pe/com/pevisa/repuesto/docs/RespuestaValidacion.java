package pe.com.pevisa.repuesto.docs;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.ProblemDetail;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Anotación compuesta: documenta el 400 de Bean Validation con cuerpo ProblemDetail.
 *
 * OJO: en cuanto un método declara cualquier @ApiResponse, springdoc deja de generar
 * por su cuenta la respuesta de éxito. Hay que declarar el 200, 201 o 204 a mano.
 * OpenApiContratoTest comprueba que ninguna operación se quede sin respuesta 2xx.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "400", description = "El cuerpo no cumple las validaciones; el detalle lista cada campo inválido",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemDetail.class)))
public @interface RespuestaValidacion {
}
