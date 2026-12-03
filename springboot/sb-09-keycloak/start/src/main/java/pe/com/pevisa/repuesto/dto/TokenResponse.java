package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Token de acceso emitido tras un login correcto")
public record TokenResponse(
        @Schema(description = "JWT. Se envía en cada petición como 'Authorization: Bearer <token>'")
        String accessToken,
        @Schema(description = "Siempre 'Bearer'", example = "Bearer")
        String tokenType,
        @Schema(description = "Segundos hasta que vence", example = "1800")
        long expiresIn
) {
}
