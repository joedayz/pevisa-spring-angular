package pe.com.pevisa.repuesto.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import pe.com.pevisa.repuesto.dto.LoginRequest;
import pe.com.pevisa.repuesto.dto.TokenResponse;
import pe.com.pevisa.repuesto.exception.CredencialesInvalidasException;
import pe.com.pevisa.repuesto.seguridad.JwtService;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock AuthenticationManager authenticationManager;
    @Mock JwtService jwtService;
    @InjectMocks AuthService servicio;

    private LoginRequest request(String usuario, String clave) {
        LoginRequest r = new LoginRequest();
        r.setUsername(usuario);
        r.setPassword(clave);
        return r;
    }

    private Authentication autenticado(String nombre, String... autoridades) {
        return UsernamePasswordAuthenticationToken.authenticated(nombre, null,
                java.util.Arrays.stream(autoridades).map(SimpleGrantedAuthority::new).toList());
    }

    @Test
    @DisplayName("Login correcto: el token lleva los roles sin prefijo y ordenados")
    @SuppressWarnings("unchecked")
    void tokenConRoles() {
        when(authenticationManager.authenticate(any())).thenReturn(autenticado("ana", "ROLE_VENTAS", "ROLE_ALMACEN"));
        when(jwtService.emitir(anyString(), anyCollection()))
                .thenReturn(new JwtService.TokenEmitido("el.token.jwt", Instant.now(), 1800));

        TokenResponse r = servicio.login(request("ana", "clave"));

        ArgumentCaptor<Collection<String>> roles = ArgumentCaptor.forClass(Collection.class);
        verify(jwtService).emitir(org.mockito.ArgumentMatchers.eq("ana"), roles.capture());
        assertThat(roles.getValue()).containsExactly("ALMACEN", "VENTAS");
        assertThat(r.accessToken()).isEqualTo("el.token.jwt");
        assertThat(r.tokenType()).isEqualTo("Bearer");
        assertThat(r.expiresIn()).isEqualTo(1800);
    }

    @Test
    @DisplayName("Las autoridades de factor de Spring Security 7 (FACTOR_PASSWORD) no entran al token como roles")
    @SuppressWarnings("unchecked")
    void factoresNoSonRoles() {
        when(authenticationManager.authenticate(any()))
                .thenReturn(autenticado("ana", "ROLE_CONSULTA", "FACTOR_PASSWORD"));
        when(jwtService.emitir(anyString(), anyCollection()))
                .thenReturn(new JwtService.TokenEmitido("t", Instant.now(), 1800));

        servicio.login(request("ana", "clave"));

        ArgumentCaptor<Collection<String>> roles = ArgumentCaptor.forClass(Collection.class);
        verify(jwtService).emitir(anyString(), roles.capture());
        assertThat(roles.getValue()).containsExactly("CONSULTA");
    }

    @Test
    @DisplayName("El usuario se normaliza (espacios y mayúsculas) antes de autenticar")
    void normalizaUsuario() {
        when(authenticationManager.authenticate(any())).thenReturn(autenticado("ana", "ROLE_CONSULTA"));
        when(jwtService.emitir(anyString(), anyCollection())).thenReturn(new JwtService.TokenEmitido("t", Instant.now(), 1));

        servicio.login(request("  ANA  ", "clave"));

        ArgumentCaptor<Authentication> enviado = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(enviado.capture());
        assertThat(enviado.getValue().getName()).isEqualTo("ana");
    }

    static Stream<AuthenticationException> fallos() {
        return Stream.of(
                new BadCredentialsException("contraseña incorrecta"),
                new UsernameNotFoundException("no existe"),
                new DisabledException("cuenta desactivada"),
                new LockedException("cuenta bloqueada"),
                new AccountExpiredException("cuenta vencida"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fallos")
    @DisplayName("Cualquier fallo de autenticación se convierte en la MISMA excepción, con el mismo mensaje")
    void todosLosFallosSonIguales(AuthenticationException causa) {
        when(authenticationManager.authenticate(any())).thenThrow(causa);

        assertThatThrownBy(() -> servicio.login(request("ana", "clave")))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Usuario o contraseña incorrectos.")
                // la causa real no viaja en la excepción que llega al cliente
                .hasNoCause();
        verifyNoInteractions(jwtService);
    }
}
