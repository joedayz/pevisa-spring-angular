package pe.com.pevisa.repuesto.seguridad;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.pevisa.repuesto.model.Rol;
import pe.com.pevisa.repuesto.model.Usuario;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;

import java.util.Locale;

/**
 * Le dice a Spring Security cómo buscar a un usuario: aquí, en nuestra tabla `usuarios`.
 *
 * Es la única pieza que cambia entre "base de datos propia" (esta sesión) y "Keycloak"
 * (SB-09): con Keycloak desaparece, porque quien guarda las cuentas es el servidor de identidad.
 */
@Service
@RequiredArgsConstructor
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository repositorio;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Usuario u = repositorio.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("usuario no existe"));

        return User.withUsername(u.getUsername())
                .password(u.getPasswordHash())
                .roles(u.getRoles().stream().map(Rol::name).toArray(String[]::new))   // agrega el prefijo ROLE_
                .disabled(!u.isActivo())
                .build();
    }
}
