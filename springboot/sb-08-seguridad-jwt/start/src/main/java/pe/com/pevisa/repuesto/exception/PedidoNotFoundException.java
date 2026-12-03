package pe.com.pevisa.repuesto.exception;

/** El pedido solicitado no existe en el ERP legado. Responde 404 con código PEDIDO_NO_ENCONTRADO. */
public class PedidoNotFoundException extends NegocioException {

    public PedidoNotFoundException(String numeroPedido) {
        super(CodigoError.PEDIDO_NO_ENCONTRADO, "No se encontró el pedido con número: " + numeroPedido);
    }
}
