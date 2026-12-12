package encuestas.data;

/**
 * Resultado de las operaciones de escritura de los repositorios; permite a la capa web
 * distinguir un duplicado (clave única violada) de un registro inexistente. Los errores de la
 * base de datos no se devuelven: se lanzan y terminan en la página de error.
 */
public enum RepositoryResult {
    SUCCESS,
    DUPLICATE,
    NOT_FOUND
}
