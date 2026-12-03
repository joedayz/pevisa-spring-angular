package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;

@Data
@ToString(exclude = "password")   // la contraseña nunca debe terminar en un log
@Schema(description = "Credenciales para iniciar sesión")
public class LoginRequest {

    @NotBlank(message = "El usuario es obligatorio")
    @Schema(description = "Nombre de usuario (no distingue mayúsculas)", example = "ana.almacen")
    private String username;

    // Sin @Size: una contraseña muy larga debe fallar como "incorrecta", no con un error distinto
    // que sirva de pista sobre la política de contraseñas a quien está probando.
    @NotBlank(message = "La contraseña es obligatoria")
    @Schema(description = "Contraseña", example = "una-clave-larga-y-unica", format = "password")
    private String password;
}
