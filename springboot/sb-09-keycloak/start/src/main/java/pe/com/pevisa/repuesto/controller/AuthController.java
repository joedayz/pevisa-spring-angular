package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import pe.com.pevisa.repuesto.docs.RespuestaValidacion;
import pe.com.pevisa.repuesto.dto.LoginRequest;
import pe.com.pevisa.repuesto.dto.PerfilResponse;
import pe.com.pevisa.repuesto.dto.TokenResponse;
import pe.com.pevisa.repuesto.seguridad.Publico;
import pe.com.pevisa.repuesto.service.AuthService;

import java.util.List;

/**
 * TODO 8: Quitar POST /login y el AuthService. Dejar solo GET /me, recibiendo JwtAuthenticationToken y armando los
 *         roles desde getAuthorities() (filtrando ROLE_), no desde el claim crudo.
 *         Pregunta: ¿por qué es mejor leer las autoridades ya convertidas?
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "Inicio de sesión y datos del usuario autenticado")
public class AuthController {

    private final AuthService servicio;

    @Operation(summary = "Iniciar sesión",
            description = "Devuelve un JWT de corta duración. Un usuario inexistente, una contraseña incorrecta y una cuenta "
                    + "desactivada responden exactamente igual (401 CREDENCIALES_INVALIDAS), para no revelar qué usuarios existen.")
    @ApiResponse(responseCode = "200", description = "Sesión iniciada")
    @ApiResponse(responseCode = "401", description = "Usuario o contraseña incorrectos (CREDENCIALES_INVALIDAS)",
            content = @io.swagger.v3.oas.annotations.media.Content(mediaType = "application/problem+json",
                    schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = pe.com.pevisa.repuesto.docs.ProblemaApi.class)))
    @RespuestaValidacion
    @Publico
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return servicio.login(request);
    }

    @Operation(summary = "Quién soy",
            description = "Devuelve el usuario y los roles que trae el token. No consulta la base de datos.")
    @ApiResponse(responseCode = "200", description = "El perfil según el token")
    @GetMapping("/me")
    public PerfilResponse me(@AuthenticationPrincipal Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new PerfilResponse(jwt.getSubject(), roles == null ? List.of() : roles);
    }
}
