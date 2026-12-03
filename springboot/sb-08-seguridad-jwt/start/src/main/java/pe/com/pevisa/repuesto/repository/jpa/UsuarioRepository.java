package pe.com.pevisa.repuesto.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.com.pevisa.repuesto.model.Usuario;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsername(String username);

    boolean existsByUsername(String username);
}
