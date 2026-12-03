package pe.com.pevisa.repuesto.seguridad;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pe.com.pevisa.repuesto.dto.CrearUsuarioRequest;
import pe.com.pevisa.repuesto.dto.LoginRequest;
import pe.com.pevisa.repuesto.model.Usuario;

import static org.assertj.core.api.Assertions.assertThat;

/** Un toString() con todos los campos termina en un log. Los objetos con secretos no deben imprimirlos. */
class ToStringSeguroTest {

    @Test
    @DisplayName("LoginRequest no imprime la contraseña")
    void login() {
        LoginRequest r = new LoginRequest();
        r.setUsername("ana");
        r.setPassword("Clave-Secreta-1");
        assertThat(r.toString()).contains("ana").doesNotContain("Clave-Secreta-1");
    }

    @Test
    @DisplayName("CrearUsuarioRequest no imprime la contraseña")
    void crear() {
        CrearUsuarioRequest r = new CrearUsuarioRequest();
        r.setUsername("ana");
        r.setPassword("Clave-Secreta-1");
        assertThat(r.toString()).doesNotContain("Clave-Secreta-1");
    }

    @Test
    @DisplayName("Usuario no imprime el hash de la contraseña")
    void usuario() {
        Usuario u = Usuario.builder().username("ana").passwordHash("{bcrypt}$2a$10$hashmuysecreto").nombre("Ana").build();
        assertThat(u.toString()).contains("ana").doesNotContain("hashmuysecreto").doesNotContain("bcrypt");
    }
}
