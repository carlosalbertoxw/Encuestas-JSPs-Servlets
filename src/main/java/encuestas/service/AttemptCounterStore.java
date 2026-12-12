package encuestas.service;

import java.time.Duration;

/**
 * Contador de ventana fija compartido entre peticiones (y entre réplicas). Lo usan el límite
 * de peticiones y el bloqueo por cuenta; la interfaz permite un almacén en memoria en las pruebas.
 */
public interface AttemptCounterStore {

    /**
     * Registra un intento (si la ventana anterior caducó, empieza una nueva) y devuelve cuántos
     * van en la ventana vigente. Contar después de registrar evita que varias peticiones
     * simultáneas lean el mismo valor y superen juntas el límite.
     */
    int increment(String key, Duration window);

    void reset(String key);
}
