package pe.com.pevisa.repuesto.config;

/**
 * TODO 5: @Configuration + @EnableConfigurationProperties(JwtProperties.class), con dos beans:
 *   - JwtEncoder:  new NimbusJwtEncoder(new ImmutableSecret<>(clave))
 *   - JwtDecoder:  NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build()
 *                  y setJwtValidator(JwtValidators.createDefaultWithIssuer(emisor))
 *   La clave: new SecretKeySpec(secreto.getBytes(UTF_8), "HmacSHA256").
 *
 *   Pregunta: con HS256 el mismo secreto firma y verifica. Si otro microservicio necesitara validar
 *   nuestros tokens, ¿qué problema habría? ¿Qué cambia en SB-09 con Keycloak?
 *   Probar: quitar el validador de emisor y ver qué test de tokensMalos deja de fallar.
 */
public class JwtConfig {
}
