package pe.com.pevisa.repuesto.repository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import pe.com.pevisa.repuesto.exception.CodigoError;
import pe.com.pevisa.repuesto.exception.ConstraintBd;
import pe.com.pevisa.repuesto.model.Repuesto;
import pe.com.pevisa.repuesto.repository.jpa.RepuestoJpaRepository;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lo que los mocks no pueden demostrar: el comportamiento REAL de Hibernate y de la
 * base de datos ante un conflicto. Usa H2 con las migraciones de db/migration-test
 * (las mismas constraints con nombre y la columna `version` de V5).
 */
@DataJpaTest
// SB-10: las fechas y el autor los llena la auditoría de Spring Data; @DataJpaTest no carga AuditoriaConfig.
@org.springframework.context.annotation.Import(pe.com.pevisa.repuesto.auditoria.AuditoriaConfig.class)
@ActiveProfiles("test")
class RepuestoConcurrenciaYConstraintsTest {

    @Autowired RepuestoJpaRepository repositorio;
    @Autowired EntityManager em;

    private Repuesto nuevo(String codigo) {
        return Repuesto.builder().codigo(codigo).descripcion("desc").division("BOSCH").marca("Bosch")
                .precio(new BigDecimal("10.00")).stock(5).build();
    }

    // ══════════════════════════════════════════════════════════════════════
    // Bloqueo optimista
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("V5: las filas existentes quedan con versión 0 gracias al DEFAULT de la migración")
    void migracionDejaVersionCero() {
        Repuesto semilla = repositorio.findByCodigo("EMP-TOYOTA-001").orElseThrow();
        assertThat(semilla.getVersion()).isEqualTo(0L);
    }

    @Test
    @DisplayName("Un repuesto nuevo nace con versión 0 y cada UPDATE la incrementa en 1")
    void versionSeIncrementaEnCadaUpdate() {
        Repuesto r = repositorio.saveAndFlush(nuevo("VER-001"));
        assertThat(r.getVersion()).isEqualTo(0L);

        r.setStock(99);
        Repuesto actualizado = repositorio.saveAndFlush(r);

        // Con save() sin flush, esta versión aún sería 0 y la respuesta de la API sería engañosa.
        assertThat(actualizado.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Actualización perdida: dos usuarios leen la misma versión, el segundo en guardar es rechazado")
    void segundaActualizacionConVersionVieja() {
        Long id = repositorio.saveAndFlush(nuevo("LOCK-001")).getId();
        em.clear();

        Repuesto lecturaDeAna = repositorio.findById(id).orElseThrow();   // versión 0
        em.clear();
        Repuesto lecturaDeLuis = repositorio.findById(id).orElseThrow();  // versión 0
        em.clear();

        lecturaDeAna.setPrecio(new BigDecimal("20.00"));
        repositorio.saveAndFlush(lecturaDeAna);                            // la base pasa a versión 1
        em.clear();

        lecturaDeLuis.setStock(1);                                         // todavía cree que está en versión 0
        assertThatThrownBy(() -> repositorio.saveAndFlush(lecturaDeLuis))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        // El cambio de Ana sobrevive: no se perdió.
        em.clear();
        Repuesto enBase = repositorio.findById(id).orElseThrow();
        assertThat(enBase.getPrecio()).isEqualByComparingTo("20.00");
        assertThat(enBase.getStock()).isEqualTo(5);
    }

    // ══════════════════════════════════════════════════════════════════════
    // Constraints con nombre → errores de negocio
    // ══════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Un código duplicado hace que la BD rechace el INSERT y ConstraintBd lo reconoce como CODIGO_DUPLICADO")
    void codigoDuplicadoEsReconocido() {
        repositorio.saveAndFlush(nuevo("DUP-001"));
        em.clear();

        assertThatThrownBy(() -> repositorio.saveAndFlush(nuevo("DUP-001")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> {
                    assertThat(ConstraintBd.nombre(ex)).hasValueSatisfying(n -> assertThat(n).contains("repuestos_codigo_uq"));
                    assertThat(ConstraintBd.codigoPara(ex)).isEqualTo(CodigoError.CODIGO_DUPLICADO);
                });
    }

    @Test
    @DisplayName("Una constraint distinta (stock negativo) se traduce a CONFLICTO_DATOS, no a CODIGO_DUPLICADO")
    void otraConstraintNoEsCodigoDuplicado() {
        Repuesto invalido = nuevo("CK-001");
        invalido.setStock(-1);   // viola repuestos_stock_ck; Bean Validation no corre aquí (va directo al repositorio)

        assertThatThrownBy(() -> repositorio.saveAndFlush(invalido))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(ConstraintBd.codigoPara(ex)).isEqualTo(CodigoError.CONFLICTO_DATOS));
    }
}
