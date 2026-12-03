package pe.com.pevisa.repuesto.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;
import pe.com.pevisa.repuesto.seguridad.ManejadorErroresSeguridad;

import java.time.Duration;
import java.util.List;

/**
 * La cadena de filtros de seguridad: quién entra, con qué credencial y cómo se responde al fallar.
 *
 * Se separa de JwtConfig y AutenticacionConfig para poder probar las reglas de autorización de
 * los controllers (@WebMvcTest) sin arrastrar la base de datos de usuarios ni las claves.
 */
/**
 * TODO 6: Ajustar la cadena de filtros para Keycloak.
 *   - Quitar el permitAll de POST /api/v1/auth/login: el login es de Keycloak.
 *   - JwtAuthenticationConverter con new KeycloakRolesConverter() y setPrincipalClaimName("preferred_username").
 *     Pregunta: ¿qué mostraría /auth/me si se usara "sub"?
 *   - (Después de la prueba del paso 9 de la guía) agregar en oauth2ResourceServer un withObjectPostProcessor
 *     sobre BearerTokenAuthenticationFilter que instale un AuthenticationEntryPointFailureHandler con
 *     setRethrowAuthenticationServiceException(false). Pregunta: ¿qué responde la API sin esto si Keycloak está caído?
 */
@Configuration
@EnableMethodSecurity   // activa @PreAuthorize (y con él las anotaciones @PuedeLeerCatalogo, @SoloAdmin…)
@EnableConfigurationProperties(CorsProperties.class)
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http,
                                       ManejadorErroresSeguridad manejadorErrores,
                                       JwtAuthenticationConverter convertidor,
                                       // Spring MVC registra su propio CorsConfigurationSource (mvcHandlerMappingIntrospector);
                                       // sin el @Qualifier hay dos candidatos y la aplicación no arranca.
                                       @Qualifier("corsConfigurationSource") CorsConfigurationSource cors) throws Exception {
        http
                // CSRF protege a las aplicaciones que se autentican con una COOKIE de sesión: el
                // navegador la envía solo, y un sitio malicioso podría aprovecharlo. Esta API usa
                // el encabezado Authorization, que el navegador NO adjunta automáticamente, así
                // que ese ataque no aplica. Si algún día se pasara a cookies, hay que reactivarlo.
                .csrf(csrf -> csrf.disable())
                .cors(c -> c.configurationSource(cors))
                // Sin sesión en el servidor: cada petición trae su token. Eso permite varias
                // instancias detrás de un balanceador sin sesiones compartidas.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        // Denegar por defecto: lo que no esté listado aquí exige estar autenticado.
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        // La documentación es pública en desarrollo. En producción se desactiva
                        // (springdoc.api-docs.enabled=false) en lugar de dejarla abierta.
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        // El resto de actuator (flyway, caches…) expone información interna.
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                // Esta aplicación es un "resource server": no emite sesiones, solo valida el JWT
                // que llega en "Authorization: Bearer ...".
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(convertidor))
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores));
        return http.build();
    }

    /** Los fallos de seguridad del filtro se formatean con GlobalExceptionHandler. */
    @Bean
    public ManejadorErroresSeguridad manejadorErroresSeguridad(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        return new ManejadorErroresSeguridad(resolver);
    }

    /**
     * Traduce el claim "roles" del token a las autoridades de Spring Security.
     * "roles": ["ADMIN"] se convierte en la autoridad ROLE_ADMIN, que es lo que busca
     * hasRole('ADMIN'). Por defecto Spring leería el claim "scope", que no usamos.
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName("roles");
        autoridades.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(autoridades);
        return convertidor;
    }

    /**
     * CORS: qué páginas web pueden llamar a la API desde un navegador.
     * Lista explícita de orígenes, métodos y encabezados. Un "*" permitiría que cualquier
     * sitio ejecute llamadas a la API con el token de un usuario que lo tenga a mano.
     * allowCredentials=false: el token viaja en un encabezado, no en una cookie.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties propiedades) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(propiedades.origenesPermitidos());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("WWW-Authenticate"));
        config.setAllowCredentials(false);
        config.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", config);
        return fuente;
    }
}
