package pe.com.pevisa.repuesto.seguridad;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import pe.com.pevisa.repuesto.config.JwtProperties;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

/**
 * Emite los tokens de acceso.
 *
 * Contenido del token (claims):
 *   iss    quién lo emitió; el decodificador rechaza tokens de otro emisor
 *   sub    el username
 *   iat    cuándo se emitió
 *   exp    cuándo vence
 *   jti    identificador único del token (permitiría revocarlo individualmente)
 *   roles  los roles AL MOMENTO DE EMITIR
 *
 * El token va firmado, no cifrado: cualquiera puede LEERLO (es base64). Por eso no lleva
 * contraseñas ni datos personales; la firma solo garantiza que nadie lo modificó.
 */
@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtEncoder encoder;
    private final JwtProperties propiedades;

    public record TokenEmitido(String valor, Instant expiraEn, long segundosDeVida) {
    }

    public TokenEmitido emitir(String username, Collection<String> roles) {
        Instant ahora = Instant.now();
        Instant vence = ahora.plus(propiedades.expiracion());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(propiedades.emisor())
                .subject(username)
                .issuedAt(ahora)
                .expiresAt(vence)
                .id(UUID.randomUUID().toString())
                .claim("roles", roles)
                .build();

        // El algoritmo se fija en la cabecera y el decodificador solo acepta ese (ver JwtConfig).
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenEmitido(token, vence, propiedades.expiracion().toSeconds());
    }
}
