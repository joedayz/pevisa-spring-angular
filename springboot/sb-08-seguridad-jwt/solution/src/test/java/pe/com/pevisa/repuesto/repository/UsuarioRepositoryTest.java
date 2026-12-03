package pe.com.pevisa.repuesto.repository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import pe.com.pevisa.repuesto.exception.CodigoError;
import pe.com.pevisa.repuesto.exception.ConstraintBd;
import pe.com.pevisa.repuesto.model.Rol;
import pe.com.pevisa.repuesto.model.Usuario;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Con H2 y las migraciones reales de db/migration-test: tablas usuarios y usuario_roles de V6. */
@DataJpaTest
@ActiveProfiles("test")
class UsuarioRepositoryTest {

    @Autowired UsuarioRepository repositorio;
    @Autowired EntityManager em;

    private Usuario nuevo(String username, Rol... roles) {
        return Usuario.builder().username(username).passwordHash("{bcrypt}$2a$10$hash").nombre("Prueba")
                .roles(new HashSet<>(Set.of(roles))).build();
    }

    @Test
    @DisplayName("Un usuario se guarda con sus roles y se recupera con ellos")
    void guardaYRecuperaRoles() {
        Long id = repositorio.saveAndFlush(nuevo("ana.repo", Rol.ALMACEN, Rol.VENTAS)).getId();
        em.clear();   // fuerza a leer de la base, no del contexto de persistencia

        Usuario leido = repositorio.findByUsername("ana.repo").orElseThrow();

        assertThat(leido.getId()).isEqualTo(id);
        assertThat(leido.getRoles()).containsExactlyInAnyOrder(Rol.ALMACEN, Rol.VENTAS);
        assertThat(leido.isActivo()).isTrue();
        assertThat(leido.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Las filas de usuario_roles se borran junto con el usuario (ON DELETE CASCADE)")
    void borrarUsuarioBorraSusRoles() {
        Usuario u = repositorio.saveAndFlush(nuevo("borrar.me", Rol.CONSULTA));
        em.clear();

        repositorio.deleteById(u.getId());
        repositorio.flush();

        Number restantes = (Number) em.createNativeQuery("SELECT COUNT(*) FROM usuario_roles WHERE usuario_id = :id")
                .setParameter("id", u.getId()).getSingleResult();
        assertThat(restantes.longValue()).isZero();
    }

    @Test
    @DisplayName("username duplicado: la BD lo rechaza y ConstraintBd lo reconoce como USUARIO_DUPLICADO")
    void usernameDuplicado() {
        repositorio.saveAndFlush(nuevo("repetido", Rol.CONSULTA));
        em.clear();

        assertThatThrownBy(() -> repositorio.saveAndFlush(nuevo("repetido", Rol.CONSULTA)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(ConstraintBd.codigoPara(ex)).isEqualTo(CodigoError.USUARIO_DUPLICADO));
    }

    @Test
    @DisplayName("La BD rechaza un username con mayúsculas aunque la aplicación se olvide de normalizarlo")
    void usernameEnMayusculasRechazado() {
        assertThatThrownBy(() -> repositorio.saveAndFlush(nuevo("MAYUSCULAS", Rol.CONSULTA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("La BD rechaza un rol que no existe aunque se salte el enum de Java")
    void rolInvalidoRechazadoPorLaBd() {
        Usuario u = repositorio.saveAndFlush(nuevo("rol.malo", Rol.CONSULTA));

        assertThatThrownBy(() -> {
            em.createNativeQuery("INSERT INTO usuario_roles (usuario_id, rol) VALUES (:id, 'SUPERUSUARIO')")
                    .setParameter("id", u.getId()).executeUpdate();
            em.flush();
        }).hasMessageContaining("USUARIO_ROLES_ROL_CK");
    }

    @Test
    @DisplayName("existsByUsername y findByUsername distinguen los usuarios")
    void consultas() {
        repositorio.saveAndFlush(nuevo("existe.si", Rol.CONSULTA));

        assertThat(repositorio.existsByUsername("existe.si")).isTrue();
        assertThat(repositorio.existsByUsername("existe.no")).isFalse();
        assertThat(repositorio.findByUsername("existe.no")).isEmpty();
    }
}
