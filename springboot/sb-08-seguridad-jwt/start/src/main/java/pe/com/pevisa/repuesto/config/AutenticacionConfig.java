package pe.com.pevisa.repuesto.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AutenticacionConfig {

    /**
     * Listo: DelegatingPasswordEncoder (BCrypt con prefijo {bcrypt}).
     * Pregunta: ¿qué ventaja da el prefijo el día que haya que cambiar de algoritmo?
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    // TODO 4: bean AuthenticationManager:
    //   new ProviderManager(proveedor) con proveedor = new DaoAuthenticationProvider(userDetailsService)
    //   y proveedor.setPasswordEncoder(encoder).
    //   Pregunta: ¿qué hace DaoAuthenticationProvider cuando el usuario NO existe, y por qué?
}
