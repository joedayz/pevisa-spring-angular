package pe.com.pevisa.repuesto.docs;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Anotación compuesta: documenta el 409.
 *
 * Un 409 puede tener tres causas distintas y el cliente las distingue por `codigo`:
 * CODIGO_DUPLICADO, CONFLICTO_VERSION o CONFLICTO_DATOS.
 *
 * OJO: igual que las otras, declarar este @ApiResponse obliga a declarar a mano
 * la respuesta de éxito del método.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "409",
        description = "Conflicto. El campo `codigo` indica la causa: CODIGO_DUPLICADO, CONFLICTO_VERSION o CONFLICTO_DATOS",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemaApi.class)))
public @interface RespuestaConflicto {
}
