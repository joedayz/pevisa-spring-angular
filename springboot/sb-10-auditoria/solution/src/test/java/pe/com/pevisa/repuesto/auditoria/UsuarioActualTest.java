package pe.com.pevisa.repuesto.auditoria;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

class UsuarioActualTest {

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Sin autenticación (un proceso programado, una migración): 'sistema'")
    void sinAutenticacion() {
        assertThat(UsuarioActual.nombre()).isEqualTo("sistema");
    }

    @Test
    @DisplayName("Usuario anónimo: 'sistema', nunca 'anonymousUser'")
    void anonimo() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("k", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertThat(UsuarioActual.nombre()).isEqualTo("sistema");
    }

    @Test
    @DisplayName("Usuario autenticado: su nombre")
    void autenticado() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("ana.almacen", null, AuthorityUtils.NO_AUTHORITIES));
        assertThat(UsuarioActual.nombre()).isEqualTo("ana.almacen");
    }
}
