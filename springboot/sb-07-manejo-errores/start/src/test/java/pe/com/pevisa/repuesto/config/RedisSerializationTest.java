package pe.com.pevisa.repuesto.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.dto.ResumenVentasResponse;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba lo que viaja a Redis: que cada DTO cacheado se escribe como JSON
 * y se lee de vuelta idéntico. No necesita Redis ni Spring.
 *
 * Si alguien quita el constructor sin argumentos de un DTO, o agrega un campo
 * con un tipo que Jackson no sabe reconstruir, este test falla en el build y
 * no en producción con la primera lectura desde la caché.
 */
class RedisSerializationTest {

    private final GenericJacksonJsonRedisSerializer serializer = RedisCacheConfig.valueSerializer();

    private RepuestoResponse ejemplo() {
        return RepuestoResponse.builder()
                .id(7L).codigo("EMP-TOYOTA-001").descripcion("Empaquetadura Toyota")
                .division("EMPAQUETADURAS").marca("Toyota")
                .precio(new BigDecimal("185.00")).stock(42).estadoStock("NORMAL")
                .createdAt(LocalDateTime.of(2025, 3, 10, 14, 30, 5))
                .updatedAt(LocalDateTime.of(2025, 3, 11, 9, 0, 0))
                .build();
    }

    @Test
    @DisplayName("RepuestoResponse: ida y vuelta conserva todos los campos")
    void repuestoResponse_roundTrip() {
        byte[] bytes = serializer.serialize(ejemplo());
        Object leido = serializer.deserialize(bytes);

        assertThat(leido).isInstanceOf(RepuestoResponse.class).isEqualTo(ejemplo());
    }

    @Test
    @DisplayName("El valor en Redis es JSON legible con el tipo incluido")
    void formatoEnRedis_esJsonLegible() {
        String json = new String(serializer.serialize(ejemplo()), StandardCharsets.UTF_8);

        assertThat(json)
                .contains("pe.com.pevisa.repuesto.dto.RepuestoResponse")
                .contains("EMP-TOYOTA-001")
                .contains("185.00");
    }

    @Test
    @DisplayName("Lista de RepuestoResponse (caché por división): ida y vuelta")
    void listaPorDivision_roundTrip() {
        List<RepuestoResponse> lista = new ArrayList<>(List.of(ejemplo(), ejemplo()));

        Object leido = serializer.deserialize(serializer.serialize(lista));

        assertThat(leido).isInstanceOf(List.class);
        assertThat((List<?>) leido).hasSize(2).allSatisfy(e ->
                assertThat(e).isInstanceOf(RepuestoResponse.class).isEqualTo(ejemplo()));
    }

    @Test
    @DisplayName("ResumenVentasResponse (caché del legado): ida y vuelta")
    void resumenVentas_roundTrip() {
        ResumenVentasResponse resumen = ResumenVentasResponse.builder()
                .codigoRepuesto("EMP-TOYOTA-001").totalUnidades(30L)
                .totalIngresos(new BigDecimal("5550.00")).numPedidos(2L).build();

        assertThat(serializer.deserialize(serializer.serialize(resumen))).isEqualTo(resumen);
    }
}
