package pe.com.pevisa.repuesto.exception;

/**
 * Se intentó modificar un repuesto a partir de una versión que ya no es la
 * vigente: otra persona lo cambió entre la lectura y la escritura. Responde 409.
 * Es el problema de la "actualización perdida" (lost update).
 */
public class ConflictoVersionException extends NegocioException {

    public ConflictoVersionException(Long id, Long versionEnviada, Long versionActual) {
        super(CodigoError.CONFLICTO_VERSION,
                "El repuesto " + id + " fue modificado por otra persona (versión enviada: "
                        + versionEnviada + ", versión actual: " + versionActual
                        + "). Vuelva a cargarlo y repita el cambio.");
    }
}

