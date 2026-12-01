package pe.com.pevisa.repuesto.mapper;

import pe.com.pevisa.repuesto.dto.PedidoResponse;
import pe.com.pevisa.repuesto.model.Pedido;

import java.util.List;

/**
 * TODO 6: Anotar con @Mapper(componentModel = "spring").
 *         Aquí no hace falta ningún @Mapping: todos los campos se llaman igual.
 */
public interface PedidoMapper {

    PedidoResponse toResponse(Pedido pedido);

    List<PedidoResponse> toResponseList(List<Pedido> pedidos);
}
