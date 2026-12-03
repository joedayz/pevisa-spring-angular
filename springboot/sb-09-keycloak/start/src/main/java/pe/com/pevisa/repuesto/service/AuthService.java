package pe.com.pevisa.repuesto.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import pe.com.pevisa.repuesto.dto.LoginRequest;
import pe.com.pevisa.repuesto.dto.TokenResponse;
import pe.com.pevisa.repuesto.exception.CredencialesInvalidasException;
import pe.com.pevisa.repuesto.seguridad.JwtService;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Pattern FORMATO_SEGURO_PARA_LOG = Pattern.compile("^[a-z0-9._-]{1,50}$");

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public TokenResponse login(LoginRequest request) {
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);

        Authentication autenticado;
        try {
            autenticado = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, request.getPassword()));
        } catch (AuthenticationException ex) {
            // La causa real (no existe, contraseña incorrecta, cuenta desactivada) queda SOLO en el log.
            // El cliente recibe siempre el mismo mensaje. El nombre se escribe únicamente si tiene
            // un formato inofensivo: un "usuario" con saltos de línea falsificaría líneas del log.
            log.warn("Login fallido usuario='{}' causa={}", paraLog(username), ex.getClass().getSimpleName());
            throw new CredencialesInvalidasException();
        }

        // Spring Security antepone "ROLE_" a los roles; el token los lleva sin prefijo.
        // Se copian SOLO las autoridades ROLE_*: Spring Security 7 agrega además autoridades de
        // factor (FACTOR_PASSWORD, que indica con qué se autenticó el usuario). No son roles y,
        // si se copiaran, terminarían dentro del token como un rol que no existe.
        List<String> roles = autenticado.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .sorted()
                .toList();

        JwtService.TokenEmitido token = jwtService.emitir(autenticado.getName(), roles);
        log.info("Login correcto usuario='{}'", autenticado.getName());
        return new TokenResponse(token.valor(), "Bearer", token.segundosDeVida());
    }

    private static String paraLog(String username) {
        return FORMATO_SEGURO_PARA_LOG.matcher(username).matches() ? username : "(formato inválido)";
    }
}
