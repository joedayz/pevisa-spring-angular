package pe.com.pevisa.repuesto.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.model.Repuesto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test unitario del mapper: sin Spring, sin base de datos.
 * RepuestoMapperImpl es una clase Java normal generada en compilación.
 */
class RepuestoMapperTest {

    private final RepuestoMapper mapper = new RepuestoMapperImpl();

    private Repuesto entidad(int stock) {
        return Repuesto.builder()
                .id(7L).codigo("EMP-TOYOTA-001").descripcion("Empaquetadura Toyota")
                .division("EMPAQUETADURAS").marca("Toyota")
                .precio(new BigDecimal("185.00")).stock(stock)
                .createdAt(LocalDateTime.of(2025, 3, 10, 14, 30))
                .updatedAt(LocalDateTime.of(2025, 3, 11, 9, 0))
                .build();
    }

    private RepuestoRequest request() {
        RepuestoRequest r = new RepuestoRequest();
        r.setCodigo("NUEVO-001"); r.setDescripcion("Descripción nueva"); r.setDivision("BOSCH");
        r.setMarca("Bosch"); r.setPrecio(new BigDecimal("99.90")); r.setStock(5);
        return r;
    }

    @Test
    @DisplayName("toResponse copia todos los campos de la entidad")
    void toResponse_copiaCampos() {
        RepuestoResponse r = mapper.toResponse(entidad(42));

        assertThat(r.getId()).isEqualTo(7L);
        assertThat(r.getCodigo()).isEqualTo("EMP-TOYOTA-001");
        assertThat(r.getDescripcion()).isEqualTo("Empaquetadura Toyota");
        assertThat(r.getDivision()).isEqualTo("EMPAQUETADURAS");
        assertThat(r.getMarca()).isEqualTo("Toyota");
        assertThat(r.getPrecio()).isEqualByComparingTo("185.00");
        assertThat(r.getStock()).isEqualTo(42);
        assertThat(r.getCreatedAt()).isEqualTo(LocalDateTime.of(2025, 3, 10, 14, 30));
        assertThat(r.getUpdatedAt()).isEqualTo(LocalDateTime.of(2025, 3, 11, 9, 0));
    }

    @ParameterizedTest(name = "stock {0} -> {1}")
    @DisplayName("estadoStock se calcula en los límites de cada tramo")
    @CsvSource({"0,AGOTADO", "1,BAJO", "9,BAJO", "10,NORMAL", "49,NORMAL", "50,ALTO", "500,ALTO"})
    void estadoStock_limites(int stock, String esperado) {
        assertThat(mapper.toResponse(entidad(stock)).getEstadoStock()).isEqualTo(esperado);
    }

    @Test
    @DisplayName("toEntity no toma id ni fechas: los asigna la base de datos y el ciclo de vida JPA")
    void toEntity_ignoraCamposGenerados() {
        Repuesto e = mapper.toEntity(request());

        assertThat(e.getId()).isNull();
        assertThat(e.getCreatedAt()).isNull();
        assertThat(e.getUpdatedAt()).isNull();
        assertThat(e.getCodigo()).isEqualTo("NUEVO-001");
        assertThat(e.getMarca()).isEqualTo("Bosch");
        assertThat(e.getPrecio()).isEqualByComparingTo("99.90");
        assertThat(e.getStock()).isEqualTo(5);
    }

    @Test
    @DisplayName("actualizarEntidad reemplaza los datos pero conserva id y fecha de creación")
    void actualizarEntidad_conservaIdentidad() {
        Repuesto existente = entidad(42);

        mapper.actualizarEntidad(request(), existente);

        assertThat(existente.getId()).isEqualTo(7L);
        assertThat(existente.getCreatedAt()).isEqualTo(LocalDateTime.of(2025, 3, 10, 14, 30));
        assertThat(existente.getCodigo()).isEqualTo("NUEVO-001");
        assertThat(existente.getDivision()).isEqualTo("BOSCH");
        assertThat(existente.getStock()).isEqualTo(5);
    }

    @Test
    @DisplayName("toResponseList mapea cada elemento y respeta el orden")
    void toResponseList_mantieneOrden() {
        List<RepuestoResponse> lista = mapper.toResponseList(List.of(entidad(0), entidad(100)));

        assertThat(lista).extracting(RepuestoResponse::getEstadoStock).containsExactly("AGOTADO", "ALTO");
    }

    @Test
    @DisplayName("null entra, null sale")
    void nulos() {
        assertThat(mapper.toResponse(null)).isNull();
        assertThat(mapper.toResponseList(null)).isNull();
    }
}
