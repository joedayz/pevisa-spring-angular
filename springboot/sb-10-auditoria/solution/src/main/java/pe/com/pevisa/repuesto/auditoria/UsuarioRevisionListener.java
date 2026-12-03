package pe.com.pevisa.repuesto.auditoria;

import org.hibernate.envers.RevisionListener;

/**
 * Envers llama a este listener al crear cada revisión. Lo instancia Hibernate, no Spring, así que no
 * puede inyectar beans: por eso UsuarioActual lee el SecurityContext de forma estática.
 */
public class UsuarioRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revision) {
        ((RevisionAuditoria) revision).setUsuario(UsuarioActual.nombre());
    }
}
