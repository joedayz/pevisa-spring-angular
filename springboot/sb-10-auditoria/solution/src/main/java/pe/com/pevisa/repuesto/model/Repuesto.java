package pe.com.pevisa.repuesto.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CAMBIO en SB-04:
 *   + columna "marca" agregada en V3__agregar_columna_marca.sql
 *
 * Con ddl-auto: validate, Hibernate compara esta entidad contra
 * el schema real de Postgres al arrancar la app.
 * Si falta la columna "marca" en la BD, arranca con:
 *   SchemaManagementException: Schema-validation: missing column [marca]
 *
 * El orden correcto es:
 *   1. Crear V3 con el ALTER TABLE
 *   2. Agregar el campo en la entidad Java
 *   3. Deploy — Flyway corre V3 primero, luego Hibernate valida y pasa.
 *
 * Nunca al revés: si agregas el campo Java antes de la migración,
 * la validación falla en el deploy anterior al tuyo.
 */
@Entity
@Table(name = "repuestos")
// SB-10: Spring Data JPA llena autor y fechas; Envers guarda cada versión en repuestos_aud.
@EntityListeners(AuditingEntityListener.class)
@Audited
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Repuesto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true, length = 50)
    private String codigo;

    @Column(name = "descripcion", nullable = false, length = 200)
    private String descripcion;

    @Column(name = "division", nullable = false, length = 50)
    private String division;

    /** Nuevo en V3 — la marca del fabricante */
    @Column(name = "marca", nullable = false, length = 100)
    private String marca;

    @Column(name = "precio", nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    @Column(name = "stock", nullable = false)
    private Integer stock;

    /**
     * Bloqueo optimista (V5). Hibernate agrega "AND version = ?" a cada UPDATE y
     * suma 1 al guardar; si otra transacción ya cambió la fila, el UPDATE no
     * afecta ninguna fila y se lanza OptimisticLockingFailureException.
     * Nadie lo asigna a mano: no va en el builder ni en los DTOs de entrada.
     * SB-10: @NotAudited, porque cambia en cada guardado y no dice nada de negocio.
     */
    @Version
    @NotAudited
    @Column(name = "version", nullable = false)
    private Long version;

    // ── Autoría (SB-10) ─────────────────────────────────────────────────────
    // No se auditan en repuestos_aud: quién y cuándo de cada versión ya están en revision_auditoria.

    @CreatedBy
    @NotAudited
    @Column(name = "created_by", nullable = false, updatable = false, length = 50)
    private String createdBy;

    @CreatedDate
    @NotAudited
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedBy
    @NotAudited
    @Column(name = "updated_by", nullable = false, length = 50)
    private String updatedBy;

    // En Postgres, el trigger de V4 también fija updated_at: si alguien cambia la fila con SQL directo,
    // la fecha se actualiza igual. El autor, en cambio, solo lo conoce la aplicación.
    @LastModifiedDate
    @NotAudited
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
