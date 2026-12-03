package pe.com.pevisa.repuesto.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.pevisa.repuesto.dto.CrearUsuarioRequest;
import pe.com.pevisa.repuesto.dto.UsuarioResponse;
import pe.com.pevisa.repuesto.exception.ContrasenaInvalidaException;
import pe.com.pevisa.repuesto.exception.UsuarioDuplicadoException;
import pe.com.pevisa.repuesto.mapper.UsuarioMapper;
import pe.com.pevisa.repuesto.model.Usuario;
import pe.com.pevisa.repuesto.repository.jpa.UsuarioRepository;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {

    static final int LARGO_MINIMO = 12;
    static final int BYTES_MAXIMOS = 72;   // límite de BCrypt

    private final UsuarioRepository repositorio;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioMapper mapper;

    @Transactional
    public UsuarioResponse crear(CrearUsuarioRequest request) {
        String username = request.getUsername().trim().toLowerCase(Locale.ROOT);
        validarContrasena(request.getPassword());

        // Pre-chequeo para dar un mensaje claro. La garantía real es la constraint
        // usuarios_username_uq: GlobalExceptionHandler traduce esa violación al mismo 409.
        if (repositorio.existsByUsername(username)) {
            throw new UsuarioDuplicadoException(username);
        }

        Usuario usuario = Usuario.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .nombre(request.getNombre().trim())
                .roles(new HashSet<>(request.getRoles()))
                .build();

        Usuario guardado = repositorio.save(usuario);
        log.info("Usuario creado username='{}' roles={}", guardado.getUsername(), guardado.getRoles());
        return mapper.toResponse(guardado);
    }

    /**
     * Política de contraseñas: largo mínimo de 12 y máximo de 72 bytes. Se prioriza el LARGO sobre
     * reglas de composición ("una mayúscula y un símbolo"), que empujan a contraseñas predecibles
     * como "Contrasena1!" sin hacerlas más difíciles de adivinar.
     * Esta validación es la garantía; las anotaciones del DTO solo dan un mensaje por campo.
     */
    void validarContrasena(String contrasena) {
        if (contrasena == null || contrasena.length() < LARGO_MINIMO) {
            throw new ContrasenaInvalidaException("La contraseña debe tener al menos " + LARGO_MINIMO + " caracteres.");
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > BYTES_MAXIMOS) {
            throw new ContrasenaInvalidaException(
                    "La contraseña no puede superar " + BYTES_MAXIMOS + " bytes (los caracteres con acento ocupan más de uno).");
        }
    }
}
