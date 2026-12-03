package pe.com.pevisa.repuesto.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Cuenta de acceso. Vive en la base principal (Postgres), junto al catálogo.
 *
 * LEER (TODO 2): no usa @Data a propósito: @Data genera toString() con TODOS los campos, y el hash de la
 * contraseña terminaría en cualquier log que imprima el objeto. Aquí toString() lo excluye.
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
