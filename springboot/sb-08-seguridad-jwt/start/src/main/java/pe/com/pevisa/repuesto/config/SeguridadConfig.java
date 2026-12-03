package pe.com.pevisa.repuesto.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * ⚠ CADENA PROVISIONAL: DEJA TODO ABIERTO, incluido POST /api/v1/usuarios.
 *
 * Está aquí solo para que el proyecto arranque y los tests de SB-07 pasen desde el primer momento.
 * Sin ninguna SecurityFilterChain, Spring Boot bloquearía todo con una contraseña generada en el log.
 *
 * TODO 9: reemplazarla por la cadena real. @EnableMethodSecurity y @EnableConfigurationProperties(CorsProperties.class).
 *   - csrf deshabilitado (pregunta: ¿por qué es seguro aquí? ¿cuándo dejaría de serlo?)
 *   - sesión STATELESS
 *   - permitAll: POST /api/v1/auth/login, /actuator/health, /actuator/info y la documentación OpenAPI
 *   - /actuator/** -> hasRole("ADMIN");  anyRequest().authenticated()  (denegar por defecto)
 *   - oauth2ResourceServer(jwt) con un JwtAuthenticationConverter: claim "roles", prefijo "ROLE_"
 *   - authenticationEntryPoint y accessDeniedHandler -> ManejadorErroresSeguridad, en oauth2ResourceServer
 *     Y en exceptionHandling. Pregunta: ¿por qué un 401 del filtro no llega a @RestControllerAdvice?
 *   - CorsConfigurationSource con los orígenes de CorsProperties, nunca "*". Inyectarlo con
 *     @Qualifier("corsConfigurationSource"). Pregunta: ¿qué error da sin el @Qualifier?
 *
 * TODO 10: en GlobalExceptionHandler, manejar AuthenticationException (401 NO_AUTENTICADO, con el encabezado
 *          WWW-Authenticate: Bearer y SIN el motivo de la validación) y AccessDeniedException (403 PROHIBIDO).
 *
 * Cuando la cadena real esté, los tests de capa web necesitan @Import(SeguridadConfig.class), @WithMockUser
 * y @MockitoBean JwtDecoder (ver GlobalExceptionHandlerTest).
 */
@Configuration
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        http.csrf(c -> c.disable())
            .authorizeHttpRequests(a -> a.anyRequest().permitAll());
        return http.build();
    }
}
