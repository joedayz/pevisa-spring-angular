package pe.com.pevisa.repuesto.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.com.pevisa.repuesto.dto.PerfilResponse;

import java.util.List;

/**
 * SB-09: solo queda "quién soy". El login, el refresh y el logout son de Keycloak:
 *   login    Angular redirige a Keycloak (Authorization Code + PKCE, ANG-02)
 *   refresh  Angular pide un token nuevo a Keycloak con el refresh token
 *   logout   Angular cierra la sesión en Keycloak
 * Esta API nunca ve una contraseña.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Datos del usuario autenticado. El inicio de sesión es en Keycloak.")
public class AuthController {

    @Operation(summary = "Quién soy",
            description = "Usuario y roles de negocio según el token de Keycloak. No consulta la base de datos ni a Keycloak.")
    @ApiResponse(responseCode = "200", description = "El perfil según el token")
    @GetMapping("/me")
    public PerfilResponse me(JwtAuthenticationToken autenticacion) {
        // Los roles se leen de las autoridades YA convertidas (no del claim crudo): así /me muestra
        // exactamente lo que decide los permisos, sin los roles técnicos que KeycloakRolesConverter descarta.
        List<String> roles = autenticacion.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .sorted()
                .toList();
        return new PerfilResponse(autenticacion.getName(), roles);
    }
}
