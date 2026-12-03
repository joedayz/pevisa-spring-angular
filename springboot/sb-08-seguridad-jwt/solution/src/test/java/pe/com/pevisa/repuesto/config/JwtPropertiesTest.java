package pe.com.pevisa.repuesto.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La aplicación no debe arrancar con un secreto ausente o débil. Falla al iniciar, con un mensaje
 * que dice qué variable falta, en vez de arrancar "funcionando" con un secreto adivinable.
 */
class JwtPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(JwtConfig.class);

    private static final String SECRETO_OK = "un-secreto-de-al-menos-32-caracteres-ok";

    @Test
    @DisplayName("Con secreto, emisor y expiración válidos el contexto arranca y crea el codificador y el decodificador")
    void arrancaConConfiguracionValida() {
        runner.withPropertyValues("app.seguridad.jwt.secreto=" + SECRETO_OK,
                        "app.seguridad.jwt.emisor=pevisa", "app.seguridad.jwt.expiracion=15m")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    assertThat(ctx).hasSingleBean(JwtEncoder.class).hasSingleBean(JwtDecoder.class);
                    assertThat(ctx.getBean(JwtProperties.class).expiracion().toMinutes()).isEqualTo(15);
                });
    }

    @Test
    @DisplayName("Sin secreto (JWT_SECRET sin definir) la aplicación no arranca y el mensaje nombra la variable")
    void sinSecretoNoArranca() {
        runner.withPropertyValues("app.seguridad.jwt.secreto=", "app.seguridad.jwt.emisor=pevisa", "app.seguridad.jwt.expiracion=15m")
                .run(ctx -> {
                    assertThat(ctx).hasFailed();
                    assertThat(rootMessage(ctx.getStartupFailure())).contains("JWT_SECRET");
                });
    }

    @Test
    @DisplayName("Un secreto de 31 caracteres (menos de 256 bits) no arranca")
    void secretoCortoNoArranca() {
        runner.withPropertyValues("app.seguridad.jwt.secreto=" + "x".repeat(31), "app.seguridad.jwt.emisor=pevisa", "app.seguridad.jwt.expiracion=15m")
                .run(ctx -> {
                    assertThat(ctx).hasFailed();
                    assertThat(rootMessage(ctx.getStartupFailure())).contains("al menos 32 caracteres");
                });
    }

    @Test
    @DisplayName("El secreto de exactamente 32 caracteres es aceptado")
    void secretoDe32() {
        runner.withPropertyValues("app.seguridad.jwt.secreto=" + "x".repeat(32), "app.seguridad.jwt.emisor=pevisa", "app.seguridad.jwt.expiracion=15m")
                .run(ctx -> assertThat(ctx).hasNotFailed());
    }

    @Test
    @DisplayName("Sin expiración tampoco arranca: un token sin vencimiento claro es un riesgo")
    void sinExpiracionNoArranca() {
        runner.withPropertyValues("app.seguridad.jwt.secreto=" + SECRETO_OK, "app.seguridad.jwt.emisor=pevisa")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    private static String rootMessage(Throwable t) {
        StringBuilder todo = new StringBuilder();
        for (Throwable e = t; e != null; e = e.getCause()) todo.append(e.getMessage()).append(" | ");
        return todo.toString();
    }
}
