package pe.com.pevisa.repuesto.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Una versión del repuesto en su historial: quién, cuándo, qué tipo de cambio y qué campos cambiaron")
public record CambioRepuestoResponse(
        @Schema(description = "Número de revisión de Envers (crece con cada transacción auditada)", example = "12") Long revision,
        @Schema(description = "Momento del cambio (UTC)") Instant momento,
        @Schema(description = "Usuario que hizo el cambio, según su token", example = "ana.almacen") String usuario,
        @Schema(allowableValues = {"ALTA", "MODIFICACION", "BAJA"}, example = "MODIFICACION") String tipo,
        @Schema(description = "Campos que cambiaron respecto a la versión anterior. En el ALTA, todos con antes = null.") List<CampoCambiado> cambios
) {

    @Schema(description = "Un campo modificado")
    public record CampoCambiado(
            @Schema(example = "precio") String campo,
            @Schema(example = "185.00", nullable = true) String antes,
            @Schema(example = "199.00", nullable = true) String despues
    ) {
    }
}
