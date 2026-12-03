package pe.com.pevisa.repuesto.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

import java.time.Duration;

/**
 * Configuración de la caché distribuida en Redis.
 *
 * ¿POR QUÉ REDIS Y NO UN MAPA EN MEMORIA?
 *   Con una sola instancia de la app, un ConcurrentHashMap alcanzaría.
 *   Con 3 instancias detrás de un balanceador, cada una tendría su propia caché:
 *   la instancia A actualiza un precio, la B sigue devolviendo el precio viejo.
 *   Redis es un único almacén compartido por todas las instancias.
 *
 * ¿QUÉ HACE @EnableCaching?
 *   Activa el procesamiento de @Cacheable, @CacheEvict y @CachePut.
 *   Spring envuelve cada bean que tenga esas anotaciones en un proxy.
 *   La llamada pasa primero por el proxy, que consulta la caché y solo
 *   ejecuta el método real si no encuentra el valor.
 *   Es el mismo mecanismo de proxy que ya usa @Transactional desde SB-02.
 */
@Configuration
@EnableCaching(proxyTargetClass = true)
public class RedisCacheConfig {

    /** Nombres de caché: constantes para no repetir strings en las anotaciones. */
    public static final String REPUESTOS = "repuestos";
    public static final String REPUESTOS_POR_DIVISION = "repuestosPorDivision";
    public static final String RESUMEN_VENTAS = "resumenVentas";

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {

        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                // Llaves legibles en redis-cli: "pevisa:repuestos:1"
                .serializeKeysWith(SerializationPair.fromSerializer(new StringRedisSerializer()))
                // Valores en JSON, no en bytes de Java: se pueden inspeccionar y
                // sobreviven a un cambio de versión de la clase.
                .serializeValuesWith(SerializationPair.fromSerializer(valueSerializer()))
                .computePrefixWith(nombre -> "pevisa:" + nombre + ":")
                // No cachear null: un "no encontrado" no debe quedar fijo en Redis.
                .disableCachingNullValues()
                // TTL por defecto. Toda entrada de caché debe poder caducar.
                .entryTtl(Duration.ofMinutes(5));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(base)
                // TTL distinto según qué tan rápido cambia el dato:
                .withCacheConfiguration(REPUESTOS,
                        base.entryTtl(Duration.ofMinutes(10)))
                .withCacheConfiguration(REPUESTOS_POR_DIVISION,
                        base.entryTtl(Duration.ofMinutes(5)))
                // El historial del legado cambia poco y la consulta es costosa.
                .withCacheConfiguration(RESUMEN_VENTAS,
                        base.entryTtl(Duration.ofMinutes(30)))
                // Si la transacción hace rollback, no se toca la caché.
                // Si hace commit, el evict se aplica después del commit.
                .transactionAware()
                .build();
    }

    /**
     * Serializador JSON para Jackson 3 (Spring Boot 4 / Spring Data Redis 4).
     *
     * Guarda el nombre de la clase junto al JSON ("@class") para poder
     * reconstruir el tipo exacto al leer. Eso abre la puerta a deserializar
     * clases arbitrarias si alguien escribe en Redis, por eso se restringe
     * con un validador: solo se aceptan tipos de nuestro paquete y de
     * java.util / java.time / java.math.
     *
     * Es público y estático para poder probarlo sin levantar Redis.
     */
    public static GenericJacksonJsonRedisSerializer valueSerializer() {
        PolymorphicTypeValidator validador = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("pe.com.pevisa.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .allowIfSubType("java.math.")
                .build();

        return GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(validador)
                .build();
    }
}
