package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import pe.com.pevisa.repuesto.model.Rol;

import java.util.Set;

/** Nunca incluye la contraseña ni su hash. */
@Schema(description = "Cuenta de usuario")
public record UsuarioResponse(
        @Schema(example = "3") Long id,
        @Schema(example = "ana.almacen") String username,
        @Schema(example = "Ana Quispe") String nombre,
        boolean activo,
        Set<Rol> roles
) {
}
