package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;
import pe.com.pevisa.repuesto.model.Rol;

import java.util.Set;

@Data
@ToString(exclude = "password")
@Schema(description = "Datos para crear una cuenta")
public class CrearUsuarioRequest {

    @NotBlank(message = "El usuario es obligatorio")
    @Size(min = 3, max = 50, message = "El usuario debe tener entre 3 y 50 caracteres")
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "Solo puede tener letras, números, punto, guion y guion bajo")
    @Schema(description = "Se guarda en minúsculas", example = "ana.almacen")
    private String username;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 12, max = 72, message = "La contraseña debe tener entre 12 y 72 caracteres")
    @Schema(description = "Entre 12 y 72 caracteres y como máximo 72 bytes (los acentos ocupan 2)", format = "password")
    private String password;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar 100 caracteres")
    @Schema(example = "Ana Quispe")
    private String nombre;

    @NotEmpty(message = "Debe tener al menos un rol")
    @Schema(description = "Roles de la cuenta", example = "[\"ALMACEN\"]")
    private Set<Rol> roles;
}
