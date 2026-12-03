package pe.com.pevisa.repuesto.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.mapper.PedidoMapperImpl;
import pe.com.pevisa.repuesto.mapper.RepuestoMapperImpl;
import pe.com.pevisa.repuesto.model.Pedido;
import pe.com.pevisa.repuesto.model.Repuesto;
import pe.com.pevisa.repuesto.repository.jdbc.PedidoLegadoRepository;
import pe.com.pevisa.repuesto.repository.jpa.RepuestoJpaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static pe.com.pevisa.repuesto.config.RedisCacheConfig.*;

/**
 * Prueba el COMPORTAMIENTO de la caché, no a Redis.
 *
 * Se usa un ConcurrentMapCacheManager en lugar de Redis: las anotaciones
 * @Cacheable y @CacheEvict funcionan igual con cualquier CacheManager.
 * La pregunta que responde cada test es "¿cuántas veces se llegó a la BD?".
 *
 * Qué NO prueba: la conexión a Redis ni la serialización
 * (esa parte la cubre RedisSerializationTest y la prueba manual con Docker).
 */
@SpringJUnitConfig(ServiciosCacheTest.Config.class)
class ServiciosCacheTest {

    @Configuration
    @EnableCaching(proxyTargetClass = true)
    @Import({RepuestoService.class, PedidoService.class, RepuestoMapperImpl.class, PedidoMapperImpl.class})
    static class Config {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager(REPUESTOS, REPUESTOS_POR_DIVISION, RESUMEN_VENTAS);
        }
    }

    @MockitoBean RepuestoJpaRepository repuestoRepo;
    @MockitoBean PedidoLegadoRepository pedidoRepo;

    @Autowired RepuestoService repuestoService;
    @Autowired PedidoService pedidoService;
    @Autowired CacheManager cacheManager;

    @BeforeEach
    void limpiarCaches() {
        cacheManager.getCacheNames().forEach(n -> cacheManager.getCache(n).clear());
    }

    private Repuesto repuesto(long id, String codigo, String division) {
        return Repuesto.builder().id(id).codigo(codigo).descripcion("desc").division(division)
                .marca("Marca").precio(new BigDecimal("10.00")).stock(20).build();
    }

    private RepuestoRequest request(String codigo, String division) {
        RepuestoRequest r = new RepuestoRequest();
        r.setCodigo(codigo); r.setDescripcion("desc"); r.setDivision(division);
        r.setMarca("Marca"); r.setPrecio(new BigDecimal("10.00")); r.setStock(20);
        return r;
    }

    @Test
    @DisplayName("buscarPorId: la segunda llamada sale de la caché y no toca la BD")
    void buscarPorId_seCachea() {
        when(repuestoRepo.findById(1L)).thenReturn(Optional.of(repuesto(1, "EMP-001", "BOSCH")));

        repuestoService.buscarPorId(1L);
        repuestoService.buscarPorId(1L);
        repuestoService.buscarPorId(1L);

        verify(repuestoRepo, times(1)).findById(1L);
    }

    @Test
    @DisplayName("buscarPorId: ids distintos son entradas distintas")
    void buscarPorId_llavePorId() {
        when(repuestoRepo.findById(1L)).thenReturn(Optional.of(repuesto(1, "A", "BOSCH")));
        when(repuestoRepo.findById(2L)).thenReturn(Optional.of(repuesto(2, "B", "BOSCH")));

        repuestoService.buscarPorId(1L);
        repuestoService.buscarPorId(2L);
        repuestoService.buscarPorId(1L);

        verify(repuestoRepo, times(1)).findById(1L);
        verify(repuestoRepo, times(1)).findById(2L);
    }

    @Test
    @DisplayName("buscarPorId: un 'no encontrado' no queda en la caché")
    void buscarPorId_noCacheaErrores() {
        when(repuestoRepo.findById(99L)).thenReturn(Optional.empty());

        for (int i = 0; i < 2; i++) {
            try { repuestoService.buscarPorId(99L); } catch (RuntimeException esperado) { }
        }

        verify(repuestoRepo, times(2)).findById(99L);
    }

    @Test
    @DisplayName("actualizar invalida la entrada: la siguiente lectura vuelve a la BD")
    void actualizar_invalidaCache() {
        Repuesto r = repuesto(1, "EMP-001", "BOSCH");
        when(repuestoRepo.findById(1L)).thenReturn(Optional.of(r));
        when(repuestoRepo.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        repuestoService.buscarPorId(1L);              // llena la caché
        repuestoService.actualizar(1L, request("EMP-001", "BOSCH")); // findById #2 interno
        repuestoService.buscarPorId(1L);              // debe volver a la BD

        // 1 (primera lectura) + 1 (dentro de actualizar) + 1 (lectura tras invalidar)
        verify(repuestoRepo, times(3)).findById(1L);
    }

    @Test
    @DisplayName("eliminar invalida la entrada")
    void eliminar_invalidaCache() {
        when(repuestoRepo.findById(1L)).thenReturn(Optional.of(repuesto(1, "EMP-001", "BOSCH")));
        when(repuestoRepo.existsById(1L)).thenReturn(true);

        repuestoService.buscarPorId(1L);
        repuestoService.eliminar(1L);
        repuestoService.buscarPorId(1L);

        verify(repuestoRepo, times(2)).findById(1L);
    }

    @Test
    @DisplayName("buscarPorDivision: 'bosch' y 'BOSCH' comparten la misma entrada")
    void buscarPorDivision_ignoraMayusculas() {
        when(repuestoRepo.findByDivisionIgnoreCase(any()))
                .thenReturn(List.of(repuesto(1, "A", "BOSCH")));

        repuestoService.buscarPorDivision("bosch");
        repuestoService.buscarPorDivision("BOSCH");
        repuestoService.buscarPorDivision("Bosch");

        verify(repuestoRepo, times(1)).findByDivisionIgnoreCase(any());
    }

    @Test
    @DisplayName("crear invalida las listas por división")
    void crear_invalidaListasPorDivision() {
        when(repuestoRepo.findByDivisionIgnoreCase("BOSCH"))
                .thenReturn(List.of(repuesto(1, "A", "BOSCH")));
        when(repuestoRepo.existsByCodigo("NUEVO")).thenReturn(false);
        when(repuestoRepo.save(any())).thenAnswer(inv -> {
            Repuesto r = inv.getArgument(0); r.setId(2L); return r;
        });

        repuestoService.buscarPorDivision("BOSCH");   // llena la caché
        repuestoService.crear(request("NUEVO", "BOSCH"));
        repuestoService.buscarPorDivision("BOSCH");   // debe consultar de nuevo

        verify(repuestoRepo, times(2)).findByDivisionIgnoreCase("BOSCH");
    }

    @Test
    @DisplayName("buscarConStockBajo NO se cachea: el stock cambia con cada venta")
    void stockBajo_noSeCachea() {
        when(repuestoRepo.findRepuestosConStockBajo(10)).thenReturn(List.of());

        repuestoService.buscarConStockBajo(10);
        repuestoService.buscarConStockBajo(10);

        verify(repuestoRepo, times(2)).findRepuestosConStockBajo(10);
    }

    @Test
    @DisplayName("resumen de ventas del legado: la función de BD se ejecuta una sola vez")
    void resumenVentas_seCachea() {
        when(pedidoRepo.resumenVentas("EMP-TOYOTA-001")).thenReturn(Optional.empty());

        pedidoService.obtenerResumenVentas("EMP-TOYOTA-001");
        pedidoService.obtenerResumenVentas("EMP-TOYOTA-001");

        verify(pedidoRepo, times(1)).resumenVentas("EMP-TOYOTA-001");
    }

    @Test
    @DisplayName("el resto de consultas del legado no se cachean")
    void otrasConsultasLegado_noSeCachean() {
        when(pedidoRepo.findByCodigoRepuesto("X")).thenReturn(List.<Pedido>of());

        pedidoService.buscarPorRepuesto("X");
        pedidoService.buscarPorRepuesto("X");

        verify(pedidoRepo, times(2)).findByCodigoRepuesto("X");
    }
}
