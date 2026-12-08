package pe.com.pevisa.repuesto.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

import java.time.Duration;


@Configuration
@EnableCaching(proxyTargetClass = true)
public class RedisCacheConfig {

    public static final String REPUESTOS = "repuestos";
    public static final String REPUESTOS_POR_DIVISION = "repuestosPorDivision";
    public static final String RESUMEN_VENTAS = "resumenVentas";

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {

        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                // Llaves legibles en redis-cli: "pevisa:repuestos:1"
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                // Valores en JSON, no en bytes de Java: se pueden inspeccionar y
                // sobreviven a un cambio de versión de la clase.
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(valueSerializer()))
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
