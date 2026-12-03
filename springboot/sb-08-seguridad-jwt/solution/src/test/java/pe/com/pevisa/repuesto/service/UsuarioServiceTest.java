package pe.com.pevisa.repuesto.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.com.pevisa.repuesto.dto.CrearUsuarioRequest;
import pe.com.pevisa.repuesto.dto.UsuarioResponse;
import pe.com.pevisa.repuesto.exception.ContrasenaInvalidaException;
import pe.com.pevisa.repuesto.exception.UsuarioDuplicadoException;
import pe.com.pevisa.repuesto.mapper.UsuarioMapperImpl;
import pe.com.pevisa.repuesto.model.Rol;
import pe.com.pevisa.repuesto.model.Usuario;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock UsuarioRepository repositorio;
    // El codificador y el mapper son REALES: así se prueba el hash y que la respuesta no filtra nada.
    final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    UsuarioService servicio;

    @BeforeEach
    void setUp() {
        servicio = new UsuarioService(repositorio, encoder, new UsuarioMapperImpl());
    }

    private CrearUsuarioRequest request(String usuario, String clave) {
        CrearUsuarioRequest r = new CrearUsuarioRequest();
        r.setUsername(usuario);
        r.setPassword(clave);
        r.setNombre("  Ana Quispe  ");
        r.setRoles(Set.of(Rol.ALMACEN));
        return r;
    }

    @Test
    @DisplayName("Crear: guarda el usuario normalizado y con la contraseña CIFRADA")
    void creaConHash() {
        when(repositorio.existsByUsername("ana.quispe")).thenReturn(false);
        when(repositorio.save(any())).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(7L);
            return u;
        });

        UsuarioResponse r = servicio.crear(request("  Ana.Quispe ", "una-clave-larga-123"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(repositorio).save(guardado.capture());
        Usuario u = guardado.getValue();
        assertThat(u.getUsername()).isEqualTo("ana.quispe");
        assertThat(u.getNombre()).isEqualTo("Ana Quispe");
        assertThat(u.getPasswordHash()).startsWith("{bcrypt}").doesNotContain("una-clave-larga-123");
        assertThat(encoder.matches("una-clave-larga-123", u.getPasswordHash())).isTrue();
        assertThat(u.isActivo()).isTrue();

        assertThat(r.id()).isEqualTo(7L);
        assertThat(r.roles()).containsExactly(Rol.ALMACEN);
        assertThat(r.toString()).doesNotContain("bcrypt").doesNotContain("una-clave");
    }

    @Test
    @DisplayName("Dos usuarios con la misma contraseña tienen hashes distintos (sal por usuario)")
    void hashesDistintos() {
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));

        servicio.crear(request("uno.uno", "la-misma-clave-123"));
        servicio.crear(request("dos.dos", "la-misma-clave-123"));

        ArgumentCaptor<Usuario> guardados = ArgumentCaptor.forClass(Usuario.class);
        verify(repositorio, times(2)).save(guardados.capture());
        assertThat(guardados.getAllValues().get(0).getPasswordHash())
                .isNotEqualTo(guardados.getAllValues().get(1).getPasswordHash());
    }

    @Test
    @DisplayName("Un nombre de usuario existente (sin importar mayúsculas) lanza UsuarioDuplicadoException")
    void duplicado() {
        when(repositorio.existsByUsername("ana.quispe")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(request("ANA.QUISPE", "una-clave-larga-123")))
                .isInstanceOf(UsuarioDuplicadoException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    @DisplayName("Política: 11 caracteres no alcanzan, 12 sí")
    void largoMinimo() {
        assertThatThrownBy(() -> servicio.crear(request("ana", "x".repeat(11))))
                .isInstanceOf(ContrasenaInvalidaException.class).hasMessageContaining("al menos 12");

        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
        assertThat(servicio.crear(request("ana", "x".repeat(12)))).isNotNull();
    }

    @Test
    @DisplayName("Política: el límite es de 72 BYTES, no de caracteres (BCrypt lo exige)")
    void limiteEnBytes() {
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(servicio.crear(request("ana", "a".repeat(72)))).isNotNull();                      // 72 bytes: ok
        assertThatThrownBy(() -> servicio.crear(request("ana", "a".repeat(73))))                      // 73 bytes
                .isInstanceOf(ContrasenaInvalidaException.class).hasMessageContaining("72 bytes");
        assertThatThrownBy(() -> servicio.crear(request("ana", "ñ".repeat(40))))                      // 40 caracteres = 80 bytes
                .isInstanceOf(ContrasenaInvalidaException.class);
    }

    @Test
    @DisplayName("Con una contraseña inválida no se toca la base de datos")
    void invalidaNoGuarda() {
        assertThatThrownBy(() -> servicio.crear(request("ana", "corta"))).isInstanceOf(ContrasenaInvalidaException.class);
        verifyNoInteractions(repositorio);
    }
}
