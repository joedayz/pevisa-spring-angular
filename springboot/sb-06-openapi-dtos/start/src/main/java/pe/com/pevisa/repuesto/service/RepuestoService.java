package pe.com.pevisa.repuesto.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static pe.com.pevisa.repuesto.config.RedisCacheConfig.REPUESTOS;
import static pe.com.pevisa.repuesto.config.RedisCacheConfig.REPUESTOS_POR_DIVISION;

import pe.com.pevisa.repuesto.dto.PageResponse;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.exception.RepuestoNotFoundException;
import pe.com.pevisa.repuesto.model.Repuesto;
import pe.com.pevisa.repuesto.repository.jpa.RepuestoJpaRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * CAMBIOS en SB-05 (solo anotaciones; la lógica no cambia):
 *
 *   @Cacheable  en buscarPorId y buscarPorDivision
 *               → la primera llamada ejecuta el método y guarda el resultado
 *                 en Redis; las siguientes lo devuelven sin tocar Postgres.
 *   @CacheEvict en crear, actualizar y eliminar
 *               → cuando el dato cambia, se borra de Redis para no servir
 *                 información vieja.
 *
 * Todo lo que está dentro del método solo corre cuando NO hay dato en caché.
 * Por eso el log "CACHE MISS" sirve para ver cuándo se golpea la BD.
 *
 * LÍMITE DEL PROXY: la caché funciona cuando otro bean llama a este servicio
 * (Controller → Service). Si un método de esta clase llama a otro método
 * propio con this.buscarPorId(...), la llamada no pasa por el proxy y la
 * caché se ignora. Es la misma regla que ya vimos con @Transactional.
 *
 * Qué NO se cachea y por qué:
 *   - listar() y listarPaginado(): la clave depende de página, tamaño y orden,
 *     y cualquier escritura invalida todas las combinaciones.
 *   - buscarConStockBajo(): el stock cambia con cada venta; un dato de hace
 *     5 minutos puede ser incorrecto para quien reabastece.
 */
/**
 * TODO 7: Inyectar RepuestoMapper (campo final; @RequiredArgsConstructor ya genera el constructor).
 *         Reemplazar toResponse(), toModel() y los cinco setX() de actualizar() por el mapper
 *         y borrar los métodos privados toResponse(), toModel() y calcularEstado().
 *         Los tests existentes deben seguir pasando. En RepuestoServiceTest hará falta
 *         un @Spy RepuestoMapper mapper = new RepuestoMapperImpl().
 *         Pregunta: ¿por qué buscarPorDivision() sigue envolviendo el resultado en new ArrayList<>(...)?
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RepuestoService {

    private final RepuestoJpaRepository repositorio;

    public List<RepuestoResponse> listar() {
        return repositorio.findAll().stream().map(this::toResponse).toList();
    }

    @Cacheable(cacheNames = REPUESTOS, key = "#id")
    public RepuestoResponse buscarPorId(Long id) {
        log.info("CACHE MISS: consultando Postgres, repuesto id={}", id);
        return repositorio.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new RepuestoNotFoundException(id));
    }

    // La llave va en mayúsculas porque la consulta ignora mayúsculas:
    // "bosch" y "BOSCH" deben compartir la misma entrada.
    // Se devuelve un ArrayList (no el List inmutable de toList()) porque
    // Jackson no sabe reconstruir ImmutableCollections al leer desde Redis.
    @Cacheable(cacheNames = REPUESTOS_POR_DIVISION, key = "#division.toUpperCase()")
    public List<RepuestoResponse> buscarPorDivision(String division) {
        log.info("CACHE MISS: consultando Postgres, división={}", division);
        return new ArrayList<>(repositorio.findByDivisionIgnoreCase(division).stream()
                .map(this::toResponse).toList());
    }

    public PageResponse<RepuestoResponse> listarPaginado(int pagina, int tamano, String ordenarPor) {
        PageRequest pageRequest = PageRequest.of(pagina, tamano, Sort.by(ordenarPor));
        Page<Repuesto> page = repositorio.findAll(pageRequest);
        return PageResponse.<RepuestoResponse>builder()
                .contenido(page.getContent().stream().map(this::toResponse).toList())
                .paginaActual(page.getNumber())
                .totalPaginas(page.getTotalPages())
                .totalElementos(page.getTotalElements())
                .tamanioPagina(page.getSize())
                .ultima(page.isLast())
                .build();
    }

    public List<RepuestoResponse> buscarConStockBajo(int umbral) {
        return repositorio.findRepuestosConStockBajo(umbral).stream()
                .map(this::toResponse).toList();
    }

    public List<RepuestoResponse> buscar(String termino) {
        return repositorio.buscarEnDescripcion(termino).stream()
                .map(this::toResponse).toList();
    }

    // Un repuesto nuevo puede aparecer en una lista de división ya cacheada.
    @CacheEvict(cacheNames = REPUESTOS_POR_DIVISION, allEntries = true)
    @Transactional
    public RepuestoResponse crear(RepuestoRequest request) {
        if (repositorio.existsByCodigo(request.getCodigo())) {
            throw new IllegalArgumentException(
                    "Ya existe un repuesto con el código: " + request.getCodigo());
        }
        return toResponse(repositorio.save(toModel(request)));
    }

    // Se borra la entrada por id y todas las listas por división
    // (el repuesto pudo cambiar de división).
    @Caching(evict = {
            @CacheEvict(cacheNames = REPUESTOS, key = "#id"),
            @CacheEvict(cacheNames = REPUESTOS_POR_DIVISION, allEntries = true)
    })
    @Transactional
    public RepuestoResponse actualizar(Long id, RepuestoRequest request) {
        Repuesto existente = repositorio.findById(id)
                .orElseThrow(() -> new RepuestoNotFoundException(id));
        existente.setCodigo(request.getCodigo());
        existente.setDescripcion(request.getDescripcion());
        existente.setDivision(request.getDivision());
        existente.setMarca(request.getMarca());
        existente.setPrecio(request.getPrecio());
        existente.setStock(request.getStock());
        return toResponse(repositorio.save(existente));
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = REPUESTOS, key = "#id"),
            @CacheEvict(cacheNames = REPUESTOS_POR_DIVISION, allEntries = true)
    })
    @Transactional
    public void eliminar(Long id) {
        if (!repositorio.existsById(id)) throw new RepuestoNotFoundException(id);
        repositorio.deleteById(id);
    }

    private RepuestoResponse toResponse(Repuesto r) {
        return RepuestoResponse.builder()
                .id(r.getId()).codigo(r.getCodigo())
                .descripcion(r.getDescripcion()).division(r.getDivision())
                .marca(r.getMarca())                // nuevo
                .precio(r.getPrecio()).stock(r.getStock())
                .estadoStock(calcularEstado(r.getStock()))
                .createdAt(r.getCreatedAt()).updatedAt(r.getUpdatedAt())
                .build();
    }

    private Repuesto toModel(RepuestoRequest req) {
        return Repuesto.builder()
                .codigo(req.getCodigo()).descripcion(req.getDescripcion())
                .division(req.getDivision()).marca(req.getMarca())   // nuevo
                .precio(req.getPrecio()).stock(req.getStock())
                .build();
    }

    private String calcularEstado(int stock) {
        if (stock == 0) return "AGOTADO";
        if (stock < 10) return "BAJO";
        if (stock < 50) return "NORMAL";
        return "ALTO";
    }
}
