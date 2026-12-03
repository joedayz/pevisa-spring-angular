package pe.com.pevisa.repuesto.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;
import pe.com.pevisa.repuesto.seguridad.KeycloakRolesConverter;
import pe.com.pevisa.repuesto.seguridad.ManejadorErroresSeguridad;

import java.time.Duration;
import java.util.List;

/**
 * La cadena de filtros de seguridad: quién entra, con qué credencial y cómo se responde al fallar.
 *
 * Se separa de JwtConfig y AutenticacionConfig para poder probar las reglas de autorización de
 * los controllers (@WebMvcTest) sin arrastrar la base de datos de usuarios ni las claves.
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
                        // SB-09: ya no hay POST /auth/login. El login ocurre en Keycloak; la API no ve contraseñas.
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
                        .withObjectPostProcessor(entregarFallosAlManejador(manejadorErrores))
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores));
        return http.build();
    }

    /**
     * SB-09, encontrado en la prueba real: si Keycloak no responde al buscar las claves, Spring Security
     * lanza AuthenticationServiceException y, por defecto, la VUELVE A LANZAR en lugar de entregarla al
     * entry point. La petición terminaba en el /error del contenedor, sin token, y salía un 401
     * "inicie sesión nuevamente" con instance "/error": falso y engañoso. Con esto, el fallo llega a
     * ManejadorErroresSeguridad y GlobalExceptionHandler lo traduce a 503.
     */
    private static ObjectPostProcessor<BearerTokenAuthenticationFilter> entregarFallosAlManejador(
            ManejadorErroresSeguridad manejador) {
        return new ObjectPostProcessor<>() {
            @Override
            public <O extends BearerTokenAuthenticationFilter> O postProcess(O filtro) {
                AuthenticationEntryPointFailureHandler fallos = new AuthenticationEntryPointFailureHandler(manejador);
                fallos.setRethrowAuthenticationServiceException(false);
                filtro.setAuthenticationFailureHandler(fallos);
                return filtro;
            }
        };
    }

    /** Los fallos de seguridad del filtro se formatean con GlobalExceptionHandler. */
    @Bean
    public ManejadorErroresSeguridad manejadorErroresSeguridad(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        return new ManejadorErroresSeguridad(resolver);
    }

    /**
     * SB-09: los roles vienen de realm_access.roles (KeycloakRolesConverter) y el nombre del usuario de
     * preferred_username. En Keycloak, "sub" es un UUID: sirve como identificador estable, pero
     * "c1f0...-..." no le dice nada a quien lee un log.
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());
        convertidor.setPrincipalClaimName("preferred_username");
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
