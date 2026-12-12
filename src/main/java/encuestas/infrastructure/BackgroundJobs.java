package encuestas.infrastructure;

import encuestas.data.EmailOutbox;
import encuestas.service.EmailSender;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * Tareas en segundo plano de la aplicación: el despachador de la bandeja de salida de correos
 * (despierta al encolarse un mensaje o, como mínimo, cada 15 s para recoger los reintentos) y
 * la limpieza horaria de contadores caducados y de correos que agotaron sus reintentos.
 */
public final class BackgroundJobs {

    private static final Logger LOGGER = Logger.getLogger(BackgroundJobs.class.getName());
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(15);
    private static final Duration ERROR_DELAY = Duration.ofSeconds(30);
    private static final Duration CLEANUP_INTERVAL = Duration.ofHours(1);
    /** Margen para terminar el correo en curso (el SMTP espera 10 s como máximo por operación). */
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(12);

    private final EmailOutbox outbox;
    private final EmailSender sender;
    private final DataSource dataSource;
    private Thread dispatcher;
    private Thread cleanup;
    private volatile boolean stopping;

    public BackgroundJobs(EmailOutbox outbox, EmailSender sender, DataSource dataSource) {
        this.outbox = outbox;
        this.sender = sender;
        this.dataSource = dataSource;
    }

    public void start() {
        dispatcher = Thread.ofVirtual().name("encuestas-outbox").start(this::dispatchLoop);
        cleanup = Thread.ofVirtual().name("encuestas-cleanup").start(this::cleanupLoop);
    }

    /**
     * Detiene las tareas. Al despachador se le pide que pare y se espera a que termine el correo en
     * curso: interrumpirlo cortaría la conexión a medias y un correo ya enviado volvería a salir.
     */
    public void stop() {
        stopping = true;
        if (dispatcher != null) {
            outbox.wakeUp();
            join(dispatcher, STOP_TIMEOUT);
            dispatcher.interrupt();
        }
        if (cleanup != null) {
            cleanup.interrupt();
            join(cleanup, STOP_TIMEOUT);
        }
    }

    private static void join(Thread thread, Duration timeout) {
        try {
            thread.join(timeout);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void dispatchLoop() {
        while (!stopping) {
            try {
                Duration delay = POLL_INTERVAL;
                try {
                    while (!stopping && outbox.dispatchNext(sender)) {
                        // Sigue mientras haya mensajes listos para enviar.
                    }
                } catch (SQLException | RuntimeException e) {
                    // P. ej. la base de datos no responde: se reintenta más tarde sin detener el hilo.
                    LOGGER.log(Level.SEVERE, "Error al procesar la bandeja de salida de correos", e);
                    delay = ERROR_DELAY;
                }
                if (!stopping) {
                    outbox.awaitMessages(delay);
                }
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void cleanupLoop() {
        do {
            // La ventana más larga de los contadores es de una hora; un día deja margen de sobra.
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.executeUpdate(
                        "DELETE FROM a_attempt_counters WHERE ac_window_start < UTC_TIMESTAMP() - INTERVAL 1 DAY");
                statement.executeUpdate(
                        "DELETE FROM a_outbox WHERE o_failed_at < UTC_TIMESTAMP() - INTERVAL 7 DAY");
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "No se pudo limpiar la base de datos; se reintentará más tarde", e);
            }
        } while (sleep(CLEANUP_INTERVAL));
    }

    /** Duerme el intervalo; devuelve false si el hilo se interrumpió (la aplicación se detiene). */
    private static boolean sleep(Duration duration) {
        try {
            Thread.sleep(duration);
            return true;
        } catch (InterruptedException e) {
            return false;
        }
    }
}
