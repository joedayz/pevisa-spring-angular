package pe.com.pevisa.repuesto.config;

import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;

/**
 * TODO 1: Anotar la clase con @Configuration y @EnableCaching(proxyTargetClass = true).
 *         Pregunta: ¿qué crea Spring al ver @EnableCaching? ¿por qué una clase
 *         sin interfaces necesita proxyTargetClass?
 *
 * TODO 2: Crear el bean CacheManager (RedisCacheManager) con:
 *         - llaves con StringRedisSerializer
 *         - valores con valueSerializer()
 *         - prefijo "pevisa:" + nombre + ":"  (computePrefixWith)
 *         - disableCachingNullValues()
 *         - TTL por defecto de 5 minutos (entryTtl)
 *         - TTL propio: REPUESTOS 10 min, REPUESTOS_POR_DIVISION 5 min, RESUMEN_VENTAS 30 min
 *         - .transactionAware()
 *         Pregunta: ¿qué problema evita transactionAware()?
 *
 * TODO 3: Completar valueSerializer() con GenericJacksonJsonRedisSerializer.builder()
 *         y enableDefaultTyping(validador). El validador solo debe aceptar
 *         pe.com.pevisa., java.util., java.time. y java.math.
 *         Pregunta: ¿qué riesgo hay si se acepta cualquier clase?
 */
public class RedisCacheConfig {

    public static final String REPUESTOS = "repuestos";
    public static final String REPUESTOS_POR_DIVISION = "repuestosPorDivision";
    public static final String RESUMEN_VENTAS = "resumenVentas";

    // TODO 2
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        return null;
    }

    // TODO 3
    public static GenericJacksonJsonRedisSerializer valueSerializer() {
        return null;
    }
}
