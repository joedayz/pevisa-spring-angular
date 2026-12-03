# SB-07 · Manejo de errores y validación

**PEVISA Repuestos** · Spring Boot 4.1.2 · Java 25

## Qué aprenden en esta sesión

- Errores de negocio frente a errores técnicos: status, mensaje, nivel de log y quién los corrige
- Un catálogo de códigos de error estables (`CodigoError`), más útil para Angular que el status HTTP
- `@RestControllerAdvice` sobre `ResponseEntityExceptionHandler`: un solo lugar para todos los errores, siempre `application/problem+json`
- Bean Validation: lista completa de campos inválidos, restricción propia `@DivisionValida` y validación de parámetros de consulta
- Constraints de la base de datos traducidas a errores de negocio, sin filtrar SQL
- Bloqueo optimista con `@Version` para evitar actualizaciones perdidas, y por qué `saveAndFlush` y no `save`
- El `errorId`: soporte sin mostrar stack traces al usuario
- Los errores como parte del contrato OpenAPI

## Qué cambia respecto a SB-06

| Archivo | Cambio |
|---------|--------|
| `exception/CodigoError`, `NegocioException` | Nuevos. Catálogo de códigos y base de los errores de negocio |
| `exception/CodigoDuplicadoException`, `ConflictoVersionException`, `ErrorCampo` | Nuevos |
| `exception/RepuestoNotFoundException`, `PedidoNotFoundException` | Ahora extienden `NegocioException` |
| `exception/GlobalExceptionHandler` | Reescrito: extiende `ResponseEntityExceptionHandler`, cubre todos los casos |
| `exception/ConstraintBd` | Nuevo. Identifica qué constraint de la BD se violó |
| `model/Division`, `validation/DivisionValida*` | Nuevos. Restricción propia de Bean Validation |
| `model/Repuesto` | Campo `version` con `@Version` |
| `db/migration/V5__agregar_version_optimista.sql` | Nueva migración (más su versión H2 en `db/migration-test`) |
| `service/RepuestoService` | `CodigoDuplicadoException`, control de versión y `saveAndFlush` en `actualizar()` |
| `controller/RepuestoController` | Validación de `pagina`, `tamano`, `ordenarPor`, `umbral` y `q`; respuestas 400 y 409 documentadas |
| `dto/RepuestoRequest`, `dto/RepuestoResponse` | `version`, `@DivisionValida` y mensajes de validación en español |
| `docs/ProblemaApi`, `docs/RespuestaConflicto` | Nuevos. Esquema `Problema` y anotación para el 409 |
| `application.yml` | `server.error.include-*: never` |

## Respuesta de error

Toda respuesta de error es `application/problem+json` e incluye `codigo`:

```json
{
  "type": "https://pevisa.com.pe/errores/repuesto-no-encontrado",
  "title": "Repuesto no encontrado",
  "status": 404,
  "detail": "No se encontró el repuesto con id: 99999",
  "instance": "/api/v1/repuestos/99999",
  "codigo": "REPUESTO_NO_ENCONTRADO"
}
```

Los errores de validación agregan `errores` (una entrada por campo) y los errores 500 agregan `errorId`.

| Situación | Status | `codigo` |
|-----------|--------|----------|
| Repuesto o pedido no existe | 404 | `REPUESTO_NO_ENCONTRADO`, `PEDIDO_NO_ENCONTRADO` |
| Código duplicado | 409 | `CODIGO_DUPLICADO` |
| Alguien modificó el repuesto | 409 | `CONFLICTO_VERSION` |
| Otra constraint de la BD | 409 | `CONFLICTO_DATOS` |
| Cuerpo o parámetros inválidos | 400 | `VALIDACION_FALLIDA` |
| JSON mal formado | 400 | `SOLICITUD_ILEGIBLE` |
| Id con formato inválido | 400 | `PARAMETRO_INVALIDO` |
| Ruta, método o tipo de contenido | 404, 405, 415 | `RECURSO_NO_ENCONTRADO`, `METODO_NO_PERMITIDO`, `TIPO_CONTENIDO_NO_SOPORTADO` |
| Error inesperado | 500 | `ERROR_INTERNO` |

## Requisitos

- **Java 25**
- Docker (para correr la aplicación; los tests no lo necesitan)

Los contenedores usan los mismos nombres y puertos que SB-05 y SB-06. Detén sus composes antes de levantar este.

## Levantar

```bash
docker compose up -d
cd solution && mvn spring-boot:run
```

## Probar los errores

```bash
curl -i http://localhost:8080/api/v1/repuestos/99999
curl -i -X POST http://localhost:8080/api/v1/repuestos -H 'Content-Type: application/json' \
     -d '{"codigo":"","descripcion":"x","division":"ZZZ","marca":"m","precio":-1,"stock":-3}'
curl -i "http://localhost:8080/api/v1/repuestos/paginado?tamano=0&ordenarPor=secreto"
```

Para el bloqueo optimista: lee un repuesto, anota su `version`, haz un PUT con esa versión (200, la versión sube)
y repite el mismo PUT (409 `CONFLICTO_VERSION`).

## Tests (sin Docker)

```bash
mvn test
```

| Test | Cantidad |
|------|----------|
| `GlobalExceptionHandlerTest` | 23 |
| `DivisionValidaTest` | 14 |
| `RepuestoConcurrenciaYConstraintsTest` | 5 |
| `OpenApiContratoTest` | 17 |
| `RepuestoServiceTest` | 8 |
| Heredados de SB-06 | resto |
| **Total en `solution/`** | **111** |

`start/` parte del código de SB-06 y sus 57 tests pasan desde el primer momento.
Para validar el trabajo de la sesión, copia desde `solution/` los tres tests nuevos de errores, validación y concurrencia.

## Cómo usar este módulo

```
sb-07-manejo-errores/
├── start/      ← código de SB-06; TODOs del 1 al 17
├── solution/   ← implementación completa
└── guia.html   ← abrir en el navegador durante la sesión
```

## Qué se verificó y qué no

Verificado contra la aplicación en ejecución (perfil `test`, H2 y un Redis real): cada tipo de error por HTTP,
la secuencia de bloqueo optimista (versión 0, 1, 2 y el 409 en medio), un `UNIQUE` real violado desde un PUT,
un 500 real con su `errorId` coincidiendo en el log, y la caché de SB-05 con `version` incluida.

No verificado: la extracción del nombre de constraint con Postgres real (solo H2), una carrera real entre hilos
(el test simula la secuencia; es tema de SB-13) y Swagger UI en el navegador.

## Limitaciones conocidas

- La `version` es opcional en el PUT: si se omite, gana el último en guardar. Hacerla obligatoria es una decisión de contrato.
- Los mensajes de `@DecimalMin` y `@Min` siguen en inglés en los DTOs de SB-04 a SB-06.
- La lista de divisiones existe en tres sitios (enum, `CHECK` de V4, tabla `divisiones`).
- Swagger UI y `/v3/api-docs` siguen abiertos hasta SB-08.

## Siguiente sesión

**SB-08 · Autenticación y autorización con base de datos propia (JWT)** — aparecen el 401 y el 403,
que este handler traducirá al mismo formato.
