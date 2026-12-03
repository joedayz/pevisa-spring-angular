package pe.com.pevisa.repuesto.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Autenticación con usuario y contraseña contra nuestra tabla `usuarios`. Solo se usa en el login:
 * después, cada petición se autentica con el JWT y no vuelve a tocar la base de datos.
 */
@Configuration
public class AutenticacionConfig {

    /**
     * DelegatingPasswordEncoder: cifra con BCrypt y guarda el hash con el prefijo del algoritmo
     * ("{bcrypt}$2a$10$..."). Al verificar, lee el prefijo y usa el algoritmo que corresponda.
     * Si mañana hay que pasar a otro algoritmo, los hashes viejos siguen funcionando y se
     * actualizan al siguiente login; no hay que migrar toda la tabla de golpe.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * DaoAuthenticationProvider: busca al usuario con el UserDetailsService y compara la contraseña
     * con el hash. Incluye una defensa contra ataques de tiempo: si el usuario no existe, igualmente
     * gasta el mismo tiempo en un hash de relleno, para que medir la demora no revele qué usuarios existen.
     */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService usuarios, PasswordEncoder encoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
        proveedor.setPasswordEncoder(encoder);
        return new ProviderManager(proveedor);
    }
}
