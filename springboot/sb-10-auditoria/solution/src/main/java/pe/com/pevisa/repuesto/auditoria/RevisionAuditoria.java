package pe.com.pevisa.repuesto.auditoria;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

import java.time.Instant;

/**
 * Una revisión de Envers: una fila por TRANSACCIÓN que modificó entidades auditadas.
 *
 * Envers trae una revisión por defecto con solo número y fecha. Esta agrega el usuario, que es lo que
 * responde la pregunta de la auditoría: quién cambió esto.
 */
@Entity
@Table(name = "revision_auditoria")
@RevisionEntity(UsuarioRevisionListener.class)
@Getter
@Setter
public class RevisionAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @RevisionNumber
    private Long id;

    @RevisionTimestamp
    @Column(name = "momento", nullable = false)
    private Instant momento;

    @Column(name = "usuario", nullable = false, length = 50)
    private String usuario;
}
