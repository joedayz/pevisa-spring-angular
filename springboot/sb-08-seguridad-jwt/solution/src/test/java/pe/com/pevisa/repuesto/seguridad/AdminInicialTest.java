package pe.com.pevisa.repuesto.seguridad;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.com.pevisa.repuesto.dto.CrearUsuarioRequest;
import pe.com.pevisa.repuesto.model.Rol;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;
import pe.com.pevisa.repuesto.service.UsuarioService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminInicialTest {

    @Mock UsuarioRepository repositorio;
    @Mock UsuarioService usuarioService;

    private AdminInicial con(String usuario, String password) {
        return new AdminInicial(repositorio, usuarioService, new AdminInicial.Propiedades(usuario, password));
    }

    @Test
    @DisplayName("Sin usuarios y con variables definidas: crea un ADMIN")
    void creaAdmin() {
        when(repositorio.count()).thenReturn(0L);

        con("jefe", "clave-del-jefe-123").run(null);

        ArgumentCaptor<CrearUsuarioRequest> r = ArgumentCaptor.forClass(CrearUsuarioRequest.class);
        verify(usuarioService).crear(r.capture());
        assertThat(r.getValue().getUsername()).isEqualTo("jefe");
        assertThat(r.getValue().getRoles()).containsExactly(Rol.ADMIN);
    }

    @Test
    @DisplayName("Si ya hay usuarios no hace nada, aunque las variables sigan definidas")
    void noPisaUsuariosExistentes() {
        when(repositorio.count()).thenReturn(3L);

        con("jefe", "clave-del-jefe-123").run(null);

        verifyNoInteractions(usuarioService);
    }

    @Test
    @DisplayName("Sin variables no crea nada ni falla el arranque")
    void sinVariables() {
        when(repositorio.count()).thenReturn(0L);

        con("", "").run(null);
        con(null, null).run(null);
        con("jefe", "   ").run(null);

        verify(usuarioService, never()).crear(any());
    }
}
