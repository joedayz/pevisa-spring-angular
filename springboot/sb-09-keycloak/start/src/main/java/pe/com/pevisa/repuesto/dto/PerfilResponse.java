package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Quién es el usuario autenticado, según su token")
public record PerfilResponse(
        @Schema(example = "ana.almacen") String username,
        @Schema(description = "Roles que trae el token (los vigentes al iniciar sesión)", example = "[\"ALMACEN\"]")
        List<String> roles
) {
}
