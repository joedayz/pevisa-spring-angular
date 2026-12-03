package pe.com.pevisa.repuesto.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Spy;
import pe.com.pevisa.repuesto.mapper.RepuestoMapper;
import pe.com.pevisa.repuesto.mapper.RepuestoMapperImpl;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.exception.CodigoDuplicadoException;
import pe.com.pevisa.repuesto.exception.CodigoError;
import pe.com.pevisa.repuesto.exception.ConflictoVersionException;
import pe.com.pevisa.repuesto.exception.RepuestoNotFoundException;
import pe.com.pevisa.repuesto.model.Repuesto;
import pe.com.pevisa.repuesto.repository.jpa.RepuestoJpaRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RepuestoServiceTest {

    @Mock  RepuestoJpaRepository repositorio;
    // El mapper real (generado por MapStruct), no un mock: así el test comprueba el mapeo de verdad.
    @Spy   RepuestoMapper mapper = new RepuestoMapperImpl();
    @InjectMocks RepuestoService servicio;

    private Repuesto repuesto;

    @BeforeEach
    void setUp() {
        repuesto = Repuesto.builder()
                .id(1L).codigo("EMP-TOYOTA-001")
                .descripcion("Empaquetadura Toyota").division("EMPAQUETADURAS")
                .marca("Toyota")                        // nuevo en SB-04
                .precio(new BigDecimal("185.00")).stock(42)
                .build();
    }

    @Test
    @DisplayName("toResponse incluye el campo marca")
    void toResponse_incluyeMarca() {
        when(repositorio.findById(1L)).thenReturn(Optional.of(repuesto));
        RepuestoResponse r = servicio.buscarPorId(1L);
        assertThat(r.getMarca()).isEqualTo("Toyota");
    }

    @Test
    @DisplayName("crear persiste marca correctamente")
    void crear_persisteMarca() {
        when(repositorio.existsByCodigo("EMP-HONDA-002")).thenReturn(false);
        when(repositorio.save(any())).thenAnswer(inv -> {
            Repuesto r = inv.getArgument(0);
            r.setId(5L);
            return r;
        });

        RepuestoRequest req = new RepuestoRequest();
        req.setCodigo("EMP-HONDA-002"); req.setDescripcion("Empaquetadura Honda");
        req.setDivision("EMPAQUETADURAS"); req.setMarca("Honda");
        req.setPrecio(new BigDecimal("210.00")); req.setStock(10);

        RepuestoResponse resp = servicio.crear(req);
        assertThat(resp.getMarca()).isEqualTo("Honda");
    }

    @Test
    @DisplayName("buscarPorId lanza excepción si no existe")
    void buscarPorId_lanzaExcepcion() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.buscarPorId(99L))
                .isInstanceOf(RepuestoNotFoundException.class);
    }

    // ── SB-07: errores de negocio con significado propio ─────────────────────

    private RepuestoRequest request(String codigo, Long version) {
        RepuestoRequest req = new RepuestoRequest();
        req.setCodigo(codigo); req.setDescripcion("Descripción"); req.setDivision("BOSCH");
        req.setMarca("Bosch"); req.setPrecio(new BigDecimal("50.00")); req.setStock(10);
        req.setVersion(version);
        return req;
    }

    @Test
    @DisplayName("crear con código existente lanza CodigoDuplicadoException (antes era IllegalArgumentException, un 500)")
    void crear_codigoDuplicado() {
        when(repositorio.existsByCodigo("EMP-TOYOTA-001")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(request("EMP-TOYOTA-001", null)))
                .isInstanceOf(CodigoDuplicadoException.class)
                .extracting(e -> ((CodigoDuplicadoException) e).getCodigo())
                .isEqualTo(CodigoError.CODIGO_DUPLICADO);
        verify(repositorio, never()).save(any());
    }

    @Test
    @DisplayName("actualizar con una versión distinta a la vigente lanza ConflictoVersionException y no guarda")
    void actualizar_versionDesactualizada() {
        repuesto.setVersion(5L);
        when(repositorio.findById(1L)).thenReturn(Optional.of(repuesto));

        assertThatThrownBy(() -> servicio.actualizar(1L, request("EMP-TOYOTA-001", 3L)))
                .isInstanceOf(ConflictoVersionException.class)
                .hasMessageContaining("versión enviada: 3")
                .hasMessageContaining("versión actual: 5");
        verify(repositorio, never()).saveAndFlush(any());
        // y la entidad no fue modificada
        assertThat(repuesto.getCodigo()).isEqualTo("EMP-TOYOTA-001");
        assertThat(repuesto.getDivision()).isEqualTo("EMPAQUETADURAS");
    }

    @Test
    @DisplayName("actualizar con la versión vigente guarda con saveAndFlush y devuelve la versión nueva")
    void actualizar_versionVigente() {
        repuesto.setVersion(5L);
        when(repositorio.findById(1L)).thenReturn(Optional.of(repuesto));
        when(repositorio.saveAndFlush(any())).thenAnswer(inv -> {
            Repuesto r = inv.getArgument(0);
            r.setVersion(6L);   // lo que hace Hibernate al ejecutar el UPDATE en el flush
            return r;
        });

        RepuestoResponse resp = servicio.actualizar(1L, request("NUEVO-001", 5L));

        assertThat(resp.getCodigo()).isEqualTo("NUEVO-001");
        assertThat(resp.getVersion()).isEqualTo(6L);
    }

    @Test
    @DisplayName("actualizar sin enviar versión no verifica (el último en guardar gana)")
    void actualizar_sinVersion() {
        repuesto.setVersion(5L);
        when(repositorio.findById(1L)).thenReturn(Optional.of(repuesto));
        when(repositorio.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        RepuestoResponse resp = servicio.actualizar(1L, request("NUEVO-001", null));

        assertThat(resp.getCodigo()).isEqualTo("NUEVO-001");
    }

    @Test
    @DisplayName("actualizar un id inexistente lanza RepuestoNotFoundException")
    void actualizar_noExiste() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.actualizar(99L, request("X", null)))
                .isInstanceOf(RepuestoNotFoundException.class);
    }
}
