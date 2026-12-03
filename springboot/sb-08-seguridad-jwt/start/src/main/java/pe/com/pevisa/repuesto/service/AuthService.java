package pe.com.pevisa.repuesto.service;

import pe.com.pevisa.repuesto.dto.LoginRequest;
import pe.com.pevisa.repuesto.dto.TokenResponse;

/**
 * TODO 7: @Service con login():
 *   - normalizar el usuario y llamar a authenticationManager.authenticate(...)
 *   - CUALQUIER AuthenticationException -> CredencialesInvalidasException (mismo mensaje siempre).
 *     La causa real va solo al log. Pregunta: ¿qué averigua un atacante si el mensaje cambia según la causa?
 *   - Copiar al token SOLO las autoridades que empiezan con "ROLE_", sin el prefijo.
 *     Pista: imprimir autenticado.getAuthorities() la primera vez. ¿Qué aparece además de los roles?
 *   - No escribir en el log un usuario con saltos de línea (falsificaría líneas del log).
 */
public class AuthService {

    public TokenResponse login(LoginRequest request) {
        throw new UnsupportedOperationException("TODO 7");
    }
}
