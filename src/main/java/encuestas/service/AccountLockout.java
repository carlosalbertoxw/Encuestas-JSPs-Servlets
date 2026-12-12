package encuestas.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Bloqueo por cuenta: tras varias contraseñas incorrectas para el mismo correo (al entrar o al
 * confirmar un cambio en la cuenta) se rechazan nuevos intentos durante una ventana, incluso con
 * la contraseña correcta. Complementa al límite de peticiones por IP. Los contadores viven en
 * MySQL, compartidos entre réplicas.
 */
public class AccountLockout {

    public static final int MAX_ATTEMPTS = 5;
    public static final Duration WINDOW = Duration.ofMinutes(15);

    private final AttemptCounterStore store;

    public AccountLockout(AttemptCounterStore store) {
        this.store = store;
    }

    /**
     * Registra un intento antes de comprobar la contraseña; devuelve false si la cuenta está
     * bloqueada. Si la contraseña resulta correcta, {@link #reset} limpia el contador.
     */
    public boolean tryRegisterAttempt(String email) {
        return store.increment(key(email), WINDOW) <= MAX_ATTEMPTS;
    }

    public void reset(String email) {
        store.reset(key(email));
    }

    /**
     * El hash da una clave de longitud fija (un correo puede ocupar más que la columna) y evita
     * guardar correos en claro en la tabla de contadores.
     */
    private static String key(String email) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(email.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return "lockout:" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
