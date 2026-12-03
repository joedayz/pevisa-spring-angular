package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.com.pevisa.repuesto.docs.RespuestaConflicto;
import pe.com.pevisa.repuesto.docs.RespuestaValidacion;
import pe.com.pevisa.repuesto.dto.CrearUsuarioRequest;
import pe.com.pevisa.repuesto.dto.UsuarioResponse;
import pe.com.pevisa.repuesto.seguridad.SoloAdmin;
import pe.com.pevisa.repuesto.service.UsuarioService;

@RestController
@RequestMapping("/api/v1/usuarios")
@RequiredArgsConstructor
@Tag(name = "Usuarios", description = "Gestión de cuentas (solo administración)")
public class UsuarioController {

    private final UsuarioService servicio;

    @Operation(summary = "Crear un usuario",
            description = "La contraseña se guarda como hash BCrypt; la respuesta nunca la incluye. "
                    + "Dos casos de contraseña inválida: menos de 12 caracteres o más de 72 bytes.")
    @ApiResponse(responseCode = "201", description = "Usuario creado")
    @RespuestaValidacion
    @RespuestaConflicto
    @SoloAdmin
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crear(@Valid @RequestBody CrearUsuarioRequest request) {
        return servicio.crear(request);
    }
}
