package pe.com.pevisa.repuesto.seguridad;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import pe.com.pevisa.repuesto.dto.CrearUsuarioRequest;
import pe.com.pevisa.repuesto.model.Rol;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;
import pe.com.pevisa.repuesto.service.UsuarioService;

import java.util.Set;

/**
 * Crea el primer administrador al arrancar, si la tabla de usuarios está vacía.
 *
 * Es el problema del "huevo y la gallina": solo un ADMIN puede crear usuarios, pero al empezar no
 * hay ninguno. Se resuelve con variables de entorno (ADMIN_USUARIO y ADMIN_PASSWORD) en vez de
 * una migración con un usuario fijo, porque una contraseña escrita en el repositorio llegaría a producción.
 *
 * Solo actúa cuando NO hay ningún usuario: después de eso, las variables se ignoran (y conviene quitarlas).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(AdminInicial.Propiedades.class)
public class AdminInicial implements ApplicationRunner {

    @ConfigurationProperties(prefix = "app.seguridad.admin-inicial")
    public record Propiedades(String usuario, String password) {
    }

    private final UsuarioRepository repositorio;
    private final UsuarioService usuarioService;
    private final Propiedades propiedades;

    @Override
    public void run(ApplicationArguments args) {
        if (repositorio.count() > 0) {
            return;
        }
        if (vacio(propiedades.usuario()) || vacio(propiedades.password())) {
            log.warn("No hay usuarios y no se definió ADMIN_USUARIO / ADMIN_PASSWORD: nadie podrá iniciar sesión. "
                    + "Defina ambas variables y reinicie.");
            return;
        }

        CrearUsuarioRequest request = new CrearUsuarioRequest();
        request.setUsername(propiedades.usuario());
        request.setPassword(propiedades.password());
        request.setNombre("Administrador inicial");
        request.setRoles(Set.of(Rol.ADMIN));
        usuarioService.crear(request);
        log.info("Administrador inicial creado: '{}'. Quite ADMIN_PASSWORD del entorno.", propiedades.usuario());
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }
}
