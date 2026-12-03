package pe.com.pevisa.repuesto.mapper;

import org.mapstruct.Mapper;
import pe.com.pevisa.repuesto.dto.UsuarioResponse;
import pe.com.pevisa.repuesto.model.Usuario;

/**
 * Entidad -> respuesta. La entidad tiene passwordHash y la respuesta no: como MapStruct solo
 * copia los campos que el DESTINO declara, el hash no puede filtrarse por un descuido.
 */
@Mapper(componentModel = "spring")
public interface UsuarioMapper {

    UsuarioResponse toResponse(Usuario usuario);
}
