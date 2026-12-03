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

import pe.com.pevisa.repuesto.auditoria.Auditada;
import pe.com.pevisa.repuesto.dto.PageResponse;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.exception.CodigoDuplicadoException;
import pe.com.pevisa.repuesto.exception.ConflictoVersionException;
import pe.com.pevisa.repuesto.exception.RepuestoNotFoundException;
import pe.com.pevisa.repuesto.mapper.RepuestoMapper;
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
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RepuestoService {

    private final RepuestoJpaRepository repositorio;
    private final RepuestoMapper mapper;   // SB-06: reemplaza toResponse()/toModel()

    public List<RepuestoResponse> listar() {
        return mapper.toResponseList(repositorio.findAll());
    }

    @Cacheable(cacheNames = REPUESTOS, key = "#id")
    public RepuestoResponse buscarPorId(Long id) {
        log.info("CACHE MISS: consultando Postgres, repuesto id={}", id);
        return repositorio.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new RepuestoNotFoundException(id));
    }

    // La llave va en mayúsculas porque la consulta ignora mayúsculas:
    // "bosch" y "BOSCH" deben compartir la misma entrada.
    // Se devuelve un ArrayList (no el List inmutable de toList()) porque
    // Jackson no sabe reconstruir ImmutableCollections al leer desde Redis.
    @Cacheable(cacheNames = REPUESTOS_POR_DIVISION, key = "#division.toUpperCase()")
    public List<RepuestoResponse> buscarPorDivision(String division) {
        log.info("CACHE MISS: consultando Postgres, división={}", division);
        return new ArrayList<>(mapper.toResponseList(repositorio.findByDivisionIgnoreCase(division)));
    }

    public PageResponse<RepuestoResponse> listarPaginado(int pagina, int tamano, String ordenarPor) {
        PageRequest pageRequest = PageRequest.of(pagina, tamano, Sort.by(ordenarPor));
        Page<Repuesto> page = repositorio.findAll(pageRequest);
        return PageResponse.<RepuestoResponse>builder()
                .contenido(mapper.toResponseList(page.getContent()))
                .paginaActual(page.getNumber())
                .totalPaginas(page.getTotalPages())
                .totalElementos(page.getTotalElements())
                .tamanioPagina(page.getSize())
                .ultima(page.isLast())
                .build();
    }

    public List<RepuestoResponse> buscarConStockBajo(int umbral) {
        return mapper.toResponseList(repositorio.findRepuestosConStockBajo(umbral));
    }

    public List<RepuestoResponse> buscar(String termino) {
        return mapper.toResponseList(repositorio.buscarEnDescripcion(termino));
    }

    // Un repuesto nuevo puede aparecer en una lista de división ya cacheada.
    @CacheEvict(cacheNames = REPUESTOS_POR_DIVISION, allEntries = true)
    @Auditada(accion = "REPUESTO_CREADO")
    @Transactional
    public RepuestoResponse crear(RepuestoRequest request) {
        // Pre-chequeo: da un mensaje claro en el caso normal. La garantía real es la
        // constraint repuestos_codigo_uq: si dos peticiones pasan este chequeo a la vez,
        // la segunda choca con el UNIQUE y GlobalExceptionHandler también responde 409.
        if (repositorio.existsByCodigo(request.getCodigo())) {
            throw new CodigoDuplicadoException(request.getCodigo());
        }
        return mapper.toResponse(repositorio.save(mapper.toEntity(request)));
    }

    // Se borra la entrada por id y todas las listas por división
    // (el repuesto pudo cambiar de división).
    @Caching(evict = {
            @CacheEvict(cacheNames = REPUESTOS, key = "#id"),
            @CacheEvict(cacheNames = REPUESTOS_POR_DIVISION, allEntries = true)
    })
    @Auditada(accion = "REPUESTO_ACTUALIZADO")
    @Transactional
    public RepuestoResponse actualizar(Long id, RepuestoRequest request) {
        Repuesto existente = repositorio.findById(id)
                .orElseThrow(() -> new RepuestoNotFoundException(id));
        // Control de versión explícito: si el cliente envía la versión que leyó y ya no
        // es la vigente, alguien más modificó el repuesto. Se rechaza antes de pisarlo.
        // @Version en la entidad cubre el caso restante: dos PUT simultáneos que
        // leyeron la misma versión dentro del servidor.
        if (request.getVersion() != null && !request.getVersion().equals(existente.getVersion())) {
            throw new ConflictoVersionException(id, request.getVersion(), existente.getVersion());
        }

        mapper.actualizarEntidad(request, existente);

        // saveAndFlush y no save: el UPDATE se ejecuta aquí, así (1) un código duplicado o
        // un conflicto de versión se detectan DENTRO del método y no al hacer commit, y
        // (2) la respuesta ya trae la versión incrementada. Con save() la versión se
        // incrementa al hacer commit, la respuesta devolvería la anterior y el siguiente
        // PUT del cliente sería rechazado con 409 sin motivo.
        return mapper.toResponse(repositorio.saveAndFlush(existente));
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = REPUESTOS, key = "#id"),
            @CacheEvict(cacheNames = REPUESTOS_POR_DIVISION, allEntries = true)
    })
    @Auditada(accion = "REPUESTO_ELIMINADO")
    @Transactional
    public void eliminar(Long id) {
        if (!repositorio.existsById(id)) throw new RepuestoNotFoundException(id);
        repositorio.deleteById(id);
    }
}
