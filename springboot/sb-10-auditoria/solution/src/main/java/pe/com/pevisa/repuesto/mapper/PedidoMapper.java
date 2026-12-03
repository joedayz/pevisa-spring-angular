package pe.com.pevisa.repuesto.mapper;

import org.mapstruct.Mapper;
import pe.com.pevisa.repuesto.dto.PedidoResponse;
import pe.com.pevisa.repuesto.model.Pedido;

import java.util.List;

/**
 * Mapper del datasource legado. Todos los campos de Pedido y PedidoResponse
 * se llaman igual, así que no necesita ninguna regla: es el caso en que
 * MapStruct más se nota frente al código manual: desaparece el toResponse() de PedidoService.
 */
@Mapper(componentModel = "spring")
public interface PedidoMapper {

    PedidoResponse toResponse(Pedido pedido);

    List<PedidoResponse> toResponseList(List<Pedido> pedidos);
}
