package pe.com.pevisa.repuesto.seguridad;

import java.time.Instant;
import java.util.Collection;

/**
 * TODO 6: @Service que emite el token. Claims: iss, sub, iat, exp, jti (UUID) y "roles".
 *         Cabecera: JwsHeader.with(MacAlgorithm.HS256).
 *         Pregunta: el token está firmado, no cifrado. ¿Qué NO debe ir nunca dentro?
 *         Pegar un token en jwt.io (o decodificar el base64 del medio) y comprobarlo.
 */
public class JwtService {

    public record TokenEmitido(String valor, Instant expiraEn, long segundosDeVida) {
    }

    public TokenEmitido emitir(String username, Collection<String> roles) {
        throw new UnsupportedOperationException("TODO 6");
    }
}
