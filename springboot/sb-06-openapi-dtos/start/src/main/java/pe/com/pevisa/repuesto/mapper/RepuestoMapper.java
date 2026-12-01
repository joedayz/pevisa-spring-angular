package pe.com.pevisa.repuesto.mapper;

import pe.com.pevisa.repuesto.dto.RepuestoRequest;
import pe.com.pevisa.repuesto.dto.RepuestoResponse;
import pe.com.pevisa.repuesto.model.Repuesto;

import java.util.List;

/**
 * TODO 1: Anotar la interfaz con @Mapper(componentModel = "spring").
 *         Compilar y abrir target/generated-sources/annotations/.../RepuestoMapperImpl.java.
 *         Pregunta: ¿qué diferencia hay entre este código generado y el que escribimos a mano
 *         en toResponse()? ¿hay reflexión?
 *
 * TODO 2: toResponse(): el campo estadoStock no existe en la entidad.
 *         Agregar @Mapping(target = "estadoStock", source = "stock", qualifiedByName = "estadoStock").
 *         Al compilar, el pom usa unmappedTargetPolicy=ERROR: si olvidas un campo, no compila.
 *
 * TODO 3: toEntity(): id, createdAt y updatedAt no vienen del cliente.
 *         Ignorarlos con tres @Mapping(target = "...", ignore = true).
 *         Pregunta: ¿quién asigna cada uno?
 *
 * TODO 4: actualizarEntidad(): agregar @MappingTarget al segundo parámetro e ignorar
 *         los mismos tres campos. Reemplaza los cinco setX() de RepuestoService.actualizar().
 *
 * TODO 5: calcularEstado(): anotar con @Named("estadoStock") y mover aquí la regla
 *         (0 AGOTADO, menos de 10 BAJO, menos de 50 NORMAL, el resto ALTO).
 */
public interface RepuestoMapper {

    RepuestoResponse toResponse(Repuesto repuesto);

    List<RepuestoResponse> toResponseList(List<Repuesto> repuestos);

    Repuesto toEntity(RepuestoRequest request);

    void actualizarEntidad(RepuestoRequest request, Repuesto repuesto);

    default String calcularEstado(Integer stock) {
        return null; // TODO 5
    }
}
