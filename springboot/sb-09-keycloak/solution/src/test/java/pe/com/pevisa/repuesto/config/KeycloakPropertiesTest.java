package pe.com.pevisa.repuesto.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(JwtConfig.class);

    @Test
    @DisplayName("La API arranca aunque Keycloak no responda: las claves se descargan en la primera petición")
    void arrancaSinKeycloak() {
        runner.withPropertyValues(
                        "app.seguridad.keycloak.issuer-uri=http://127.0.0.1:1/realms/pevisa",
                        "app.seguridad.keycloak.jwk-set-uri=http://127.0.0.1:1/realms/pevisa/protocol/openid-connect/certs",
                        "app.seguridad.keycloak.audiencia=pevisa-api")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    assertThat(ctx).hasSingleBean(JwtDecoder.class);
                });
    }

    @Test
    @DisplayName("Sin issuer o sin audiencia la aplicación no arranca: validar a medias es peor que no arrancar")
    void configuracionIncompletaNoArranca() {
        runner.withPropertyValues("app.seguridad.keycloak.jwk-set-uri=http://x/certs", "app.seguridad.keycloak.audiencia=pevisa-api")
                .run(ctx -> assertThat(ctx).hasFailed());
        runner.withPropertyValues("app.seguridad.keycloak.issuer-uri=http://x/realms/pevisa", "app.seguridad.keycloak.jwk-set-uri=http://x/certs",
                        "app.seguridad.keycloak.audiencia=")
                .run(ctx -> assertThat(ctx).hasFailed());
    }
}
