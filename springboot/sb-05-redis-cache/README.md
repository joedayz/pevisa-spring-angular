# SB-05 · Caché con Redis

**PEVISA Repuestos** · Spring Boot 4.1.2 · Java 25

## Qué aprenden en esta sesión

- Qué datos conviene cachear y cuáles no
- `@Cacheable`, `@CacheEvict` y `@Caching` sobre el Service existente
- Por qué la caché debe ser distribuida cuando hay más de una instancia
- `RedisCacheManager`: TTL por caché, prefijo de llaves, `transactionAware()`
- Serialización JSON con Jackson 3 (`GenericJacksonJsonRedisSerializer`) y su validador de tipos
- El proxy detrás de las anotaciones: primer vistazo a AOP y la regla de la autollamada
- Qué puede salir mal: datos viejos, Redis caído, estampida de caché, datos sensibles

## Qué cambia respecto a SB-04

| Archivo | Cambio |
|---------|--------|
| `config/RedisCacheConfig.java` | Nuevo. `CacheManager` con Redis, TTL por caché y serializador JSON |
| `service/RepuestoService.java` | `@Cacheable` en `buscarPorId` y `buscarPorDivision`; evict en `crear`, `actualizar`, `eliminar` |
| `service/PedidoService.java` | `@Cacheable` en `obtenerResumenVentas` (función de BD del legado) |
| `dto/RepuestoResponse`, `dto/ResumenVentasResponse` | `@NoArgsConstructor` y `@AllArgsConstructor` para poder leerlos desde Redis |
| `docker-compose.yml` | Servicio `redis` |
| `application.yml` | `spring.data.redis`, `spring.cache.type`, endpoint `caches` |

## Qué se cachea

| Método | TTL |
|--------|-----|
| `buscarPorId` | 10 min |
| `buscarPorDivision` | 5 min |
| `obtenerResumenVentas` (legado) | 30 min |

No se cachean `listar`, `listarPaginado` ni `buscarConStockBajo`. La guía explica por qué.

## Requisitos

- **Java 25**
- Docker Desktop

## Levantar

```bash
docker compose up -d
docker exec -it pevisa-redis redis-cli ping     # PONG
cd solution && mvn spring-boot:run
```

## Ver la caché en acción

```bash
curl -s http://localhost:8080/api/v1/repuestos/1    # log: CACHE MISS
curl -s http://localhost:8080/api/v1/repuestos/1    # sin log: salió de Redis

docker exec -it pevisa-redis redis-cli --scan --pattern 'pevisa:*'
docker exec -it pevisa-redis redis-cli ttl pevisa:repuestos:1
docker exec -it pevisa-redis redis-cli get pevisa:repuestos:1

curl -s http://localhost:8080/actuator/caches
```

## Tests (sin Docker)

```bash
mvn test
```

`ServiciosCacheTest` verifica cuántas veces se llega a la BD con un caché en memoria.
`RedisSerializationTest` verifica la ida y vuelta JSON de cada DTO cacheado.
La conexión real a Redis y el TTL se comprueban a mano con los comandos de arriba;
Testcontainers los automatiza en SB-11.

## Cómo usar este módulo

```
sb-05-redis-cache/
├── start/      ← con TODOs del 1 al 9
├── solution/   ← implementación completa
└── guia.html   ← abrir en el navegador durante la sesión
```

## Siguiente sesión

**SB-06 · DTOs, MapStruct y OpenAPI** — reemplazar `toResponse()` y `toModel()` escritos a mano
y documentar el contrato de la API.
