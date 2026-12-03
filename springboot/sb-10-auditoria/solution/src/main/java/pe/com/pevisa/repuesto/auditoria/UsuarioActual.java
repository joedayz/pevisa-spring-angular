package pe.com.pevisa.repuesto.auditoria;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Quién está haciendo la operación, según el token de la petición en curso.
 *
 * Un solo lugar para las tres piezas de auditoría (Spring Data JPA, Envers y el aspecto), para
 * que las tres registren exactamente el mismo nombre. Desde SB-09 ese nombre es preferred_username.
 *
 * Fuera de una petición autenticada (un proceso programado, una migración de datos) devuelve SISTEMA:
 * un autor vacío no se puede auditar, y uno inventado sería peor.
 */
public final class UsuarioActual {

    public static final String SISTEMA = "sistema";

    private UsuarioActual() {
    }

    public static String nombre() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken || a.getName() == null) {
            return SISTEMA;
        }
        return a.getName();
    }
}
