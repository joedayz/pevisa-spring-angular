package pe.com.pevisa.repuesto.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.com.pevisa.repuesto.auditoria.RevisionAuditoria;
import pe.com.pevisa.repuesto.dto.CambioRepuestoResponse;
import pe.com.pevisa.repuesto.dto.CambioRepuestoResponse.CampoCambiado;
import pe.com.pevisa.repuesto.exception.RepuestoNotFoundException;
import pe.com.pevisa.repuesto.model.Repuesto;
import pe.com.pevisa.repuesto.repository.jpa.RepuestoJpaRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Lee el historial que Envers guarda en repuestos_aud y lo traduce a "quién cambió qué".
 *
 * Envers guarda versiones COMPLETAS (una foto del repuesto por revisión), no diferencias. Las diferencias
 * se calculan aquí comparando cada versión con la anterior.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HistorialService {

    /** Campos de negocio que se comparan, en el orden en que se muestran. */
    private static final Map<String, Function<Repuesto, Object>> CAMPOS = new LinkedHashMap<>();
    static {
        CAMPOS.put("codigo", Repuesto::getCodigo);
        CAMPOS.put("descripcion", Repuesto::getDescripcion);
        CAMPOS.put("division", Repuesto::getDivision);
        CAMPOS.put("marca", Repuesto::getMarca);
        CAMPOS.put("precio", Repuesto::getPrecio);
        CAMPOS.put("stock", Repuesto::getStock);
    }

    @PersistenceContext
    private EntityManager em;

    private final RepuestoJpaRepository repositorio;

    public List<CambioRepuestoResponse> historial(Long id) {
        @SuppressWarnings("unchecked")
        List<Object[]> revisiones = AuditReaderFactory.get(em).createQuery()
                // false: devolver [entidad, revisión, tipo] y no solo la entidad; true: incluir las bajas
                .forRevisionsOfEntity(Repuesto.class, false, true)
                .add(AuditEntity.id().eq(id))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();

        // Sin historial: o el repuesto no existe, o es anterior a V8 (los datos semilla no tienen revisiones).
        if (revisiones.isEmpty() && !repositorio.existsById(id)) {
            throw new RepuestoNotFoundException(id);
        }

        List<CambioRepuestoResponse> resultado = new ArrayList<>();
        Repuesto anterior = null;
        for (Object[] fila : revisiones) {
            Repuesto version = (Repuesto) fila[0];
            RevisionAuditoria revision = (RevisionAuditoria) fila[1];
            RevisionType tipo = (RevisionType) fila[2];

            resultado.add(new CambioRepuestoResponse(revision.getId(), revision.getMomento(), revision.getUsuario(),
                    nombre(tipo), tipo == RevisionType.DEL ? List.of() : diferencias(anterior, version)));
            anterior = version;
        }
        return resultado;
    }

    private static List<CampoCambiado> diferencias(Repuesto antes, Repuesto despues) {
        List<CampoCambiado> cambios = new ArrayList<>();
        CAMPOS.forEach((campo, valor) -> {
            Object a = antes == null ? null : valor.apply(antes);
            Object d = valor.apply(despues);
            if (!iguales(a, d)) cambios.add(new CampoCambiado(campo, texto(a), texto(d)));
        });
        return cambios;
    }

    /** BigDecimal con compareTo: 185.0 y 185.00 son el mismo precio aunque equals() diga que no. */
    private static boolean iguales(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) return x.compareTo(y) == 0;
        return Objects.equals(a, b);
    }

    private static String texto(Object v) {
        if (v == null) return null;
        return v instanceof BigDecimal b ? b.toPlainString() : v.toString();
    }

    private static String nombre(RevisionType tipo) {
        return switch (tipo) {
            case ADD -> "ALTA";
            case MOD -> "MODIFICACION";
            case DEL -> "BAJA";
        };
    }
}
