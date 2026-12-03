package pe.com.pevisa.repuesto.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.model.Repuesto;

import java.util.List;

/**
 * Mapper entre la entidad JPA y los DTOs de la API.
 *
 * REEMPLAZA a los métodos toResponse() y toModel() escritos a mano en
 * RepuestoService (SB-01 a SB-05).
 *
 * MapStruct genera la implementación (RepuestoMapperImpl) EN COMPILACIÓN:
 * es código Java normal y corriente, sin reflexión y sin proxies. Se puede
 * abrir en target/generated-sources/annotations para ver qué hace.
 *
 * Qué ganamos frente al mapeo manual:
 *   - Si se agrega un campo al DTO y la entidad no lo tiene, la compilación
 *     avisa (ver unmappedTargetPolicy en el pom). El mapeo manual lo dejaba
 *     en null sin avisar: en SB-04 agregar "marca" exigió tocar 3 métodos.
 *   - Una sola línea por regla especial; el resto se mapea por nombre.
 *
 * componentModel = "spring": el mapper es un bean y se inyecta por constructor.
 */
@Mapper(componentModel = "spring")
public interface RepuestoMapper {

    // El estado se calcula a partir del stock; no existe en la entidad.
    @Mapping(target = "estadoStock", source = "stock", qualifiedByName = "estadoStock")
    RepuestoResponse toResponse(Repuesto repuesto);

    List<RepuestoResponse> toResponseList(List<Repuesto> repuestos);

    // Los campos que genera la base de datos o la auditoría no vienen del cliente.
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)   // la maneja Hibernate (@Version)
    @Mapping(target = "createdBy", ignore = true)  // los llena Spring Data JPA con el usuario del token
    @Mapping(target = "updatedBy", ignore = true)
    Repuesto toEntity(RepuestoRequest request);

    /**
     * Copia los campos del request sobre una entidad ya cargada (@MappingTarget).
     * Reemplaza los cinco setX() de actualizar(). La entidad sigue "managed"
     * dentro de la transacción, así que Hibernate detecta los cambios (dirty checking).
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)   // la maneja Hibernate (@Version)
    @Mapping(target = "createdBy", ignore = true)  // los llena Spring Data JPA con el usuario del token
    @Mapping(target = "updatedBy", ignore = true)
    void actualizarEntidad(RepuestoRequest request, @MappingTarget Repuesto repuesto);

    /**
     * Regla de negocio de SB-01, sin cambios. Pasó del Service al mapper porque
     * es un dato derivado solo para la respuesta. Si otros casos de uso empiezan
     * a necesitarla, se extrae a una clase de dominio.
     * Se prueba directamente en RepuestoMapperTest.
     */
    @Named("estadoStock")
    default String calcularEstado(Integer stock) {
        if (stock == null || stock == 0) return "AGOTADO";
        if (stock < 10) return "BAJO";
        if (stock < 50) return "NORMAL";
        return "ALTO";
    }
}
