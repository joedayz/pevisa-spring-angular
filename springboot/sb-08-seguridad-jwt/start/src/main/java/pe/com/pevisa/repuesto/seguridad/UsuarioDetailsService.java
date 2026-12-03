package pe.com.pevisa.repuesto.seguridad;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * TODO 3: Anotar con @Service e implementar loadUserByUsername:
 *   - normalizar el nombre (trim + minúsculas) y buscarlo con UsuarioRepository
 *   - si no existe, UsernameNotFoundException
 *   - devolver User.withUsername(...).password(hash).roles(...).disabled(!activo).build()
 *   Pregunta: .roles("ADMIN") produce la autoridad "ROLE_ADMIN". ¿Por qué importa el prefijo?
 */
public class UsuarioDetailsService implements UserDetailsService {

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        throw new UsernameNotFoundException("TODO 3");
    }
}
