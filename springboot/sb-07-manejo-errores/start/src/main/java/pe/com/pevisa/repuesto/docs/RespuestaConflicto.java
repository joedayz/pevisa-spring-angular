package pe.com.pevisa.repuesto.docs;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "409",
        description = "Conflicto. El campo `codigo` indica la causa: CODIGO_DUPLICADO, CONFLICTO_VERSION o CONFLICTO_DATOS",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemaApi.class)))
public @interface RespuestaConflicto {
}
