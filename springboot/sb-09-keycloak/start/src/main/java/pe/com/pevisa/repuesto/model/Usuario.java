package pe.com.pevisa.repuesto.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Cuenta de acceso. Vive en la base principal (Postgres), junto al catálogo.
 *
 * No usa @Data a propósito: @Data genera toString() con TODOS los campos, y el hash de la
 * contraseña terminaría en cualquier log que imprima el objeto. Aquí toString() lo excluye.
 */
/**
 * TODO 2: Esta entidad y todo lo que gestiona cuentas locales DESAPARECE en SB-09. Borrar:
 *   model/Usuario, repository/jpa/UsuarioRepository, mapper/UsuarioMapper,
 *   seguridad/{JwtService, UsuarioDetailsService, AdminInicial},
 *   service/{AuthService, UsuarioService}, controller/UsuarioController,
 *   config/{AutenticacionConfig, JwtProperties},
 *   dto/{LoginRequest, TokenResponse, CrearUsuarioRequest, UsuarioResponse},
 *   exception/{CredencialesInvalidasException, UsuarioDuplicadoException, ContrasenaInvalidaException}
 *   y sus tests. En CodigoError, quitar CREDENCIALES_INVALIDAS, USUARIO_DUPLICADO y CONTRASENA_INVALIDA.
 *
 * TODO 1 (antes que el 2): crear db/migration/V7__retirar_usuarios_locales.sql (y su copia en migration-test)
 *   con DROP TABLE usuario_roles y usuarios. NO borrar ni editar V6.
 *   Pregunta: ¿qué haría falta en un sistema real ANTES de desplegar esta migración?
 */
@Entity
@Table(name = "usuarios")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "passwordHash")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Siempre en minúsculas (lo exige el CHECK de V6). */
    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    /** Hash con prefijo de algoritmo, p. ej. "{bcrypt}$2a$10$...". Nunca la contraseña. */
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "activo", nullable = false)
    @Builder.Default
    private boolean activo = true;

    /**
     * Roles en la tabla usuario_roles. EAGER porque casi siempre se necesitan junto al usuario
     * (al autenticar) y son pocos; con una colección grande habría que cargarla aparte.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "usuario_roles", joinColumns = @JoinColumn(name = "usuario_id"))
    @Column(name = "rol", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Set<Rol> roles = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void antesDeInsertar() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void antesDeActualizar() {
        updatedAt = LocalDateTime.now();
    }
}
