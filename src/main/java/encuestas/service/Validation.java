package encuestas.service;

import java.util.regex.Pattern;

/**
 * Validación en servidor de los datos de los formularios. La validación en el navegador
 * (atributos required/maxlength/pattern) es solo una mejora de experiencia de usuario;
 * la política real se aplica aquí.
 */
public final class Validation {

    /** Política de contraseñas: mínimo 8 (solo para las nuevas), máximo 50. */
    public static final int PASSWORD_MIN = 8;
    public static final int PASSWORD_MAX = 50;

    /** Longitud máxima de una dirección de correo válida. */
    public static final int EMAIL_MAX = 254;
    // Dominio como etiquetas separadas por puntos: sin cuantificadores ambiguos, así una entrada
    // maliciosa no dispara retroceso exponencial (ReDoS).
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s.]+(?:\\.[^@\\s.]+)+$");
    private static final Pattern LOCAL_PATH = Pattern.compile("^/(?![/\\\\])[^\\p{Cntrl}]*$");
    private static final Pattern USER_NAME = Pattern.compile("^[0-9a-zA-Z-]+$");

    public static boolean isEmail(String value) {
        return value != null && !value.isEmpty() && value.length() <= EMAIL_MAX && EMAIL.matcher(value).matches();
    }

    /** Contraseña ya existente: sin mínimo, porque pudo crearse con una política anterior. */
    public static boolean isPassword(String value) {
        return hasLength(value, 1, PASSWORD_MAX);
    }

    /** Contraseña que se va a guardar (registro, cambio o restablecimiento). */
    public static boolean isNewPassword(String value) {
        return hasLength(value, PASSWORD_MIN, PASSWORD_MAX);
    }

    public static boolean isUserName(String value) {
        return hasLength(value, 1, 25) && USER_NAME.matcher(value).matches();
    }

    public static boolean isName(String value) {
        return hasLength(value, 1, 50);
    }

    public static boolean isPollTitle(String value) {
        return hasLength(value, 1, 250);
    }

    public static boolean isPollDescription(String value) {
        return hasLength(value, 1, 500);
    }

    public static boolean isPollPosition(Integer value) {
        return value != null && value >= 1 && value <= 999_999;
    }

    public static boolean isStars(Integer value) {
        return value != null && value >= 1 && value <= 5;
    }

    /** El comentario es opcional. */
    public static boolean isComment(String value) {
        return value == null || value.length() <= 1000;
    }

    public static boolean hasLength(String value, int min, int max) {
        return value != null && value.length() >= min && value.length() <= max;
    }

    /**
     * Ruta de esta misma aplicación a la que se puede redirigir. Descarta las URL absolutas y las
     * que el navegador trataría como tales ({@code //sitio}, {@code /\sitio} o con caracteres de
     * control, que ignora): si no, un enlace preparado podría enviar al usuario a otro sitio.
     */
    public static boolean isLocalPath(String value) {
        return value != null && LOCAL_PATH.matcher(value).matches();
    }

    public static Integer parseInt(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Validation() {
    }
}
