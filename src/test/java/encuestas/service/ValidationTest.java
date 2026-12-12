package encuestas.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ValidationTest {

    @Test
    void emailValidation() {
        assertTrue(Validation.isEmail("demo@encuestas.dev"));
        assertFalse(Validation.isEmail("sin-arroba"));
        assertFalse(Validation.isEmail("a@b"));
        assertFalse(Validation.isEmail("a@b..dev"));
        assertTrue(Validation.isEmail("ana@correo.encuestas.dev"));
        // Entrada de ReDoS: debe resolverse al instante.
        assertFalse(Validation.isEmail("!@!." + "!.".repeat(120)));
        assertFalse(Validation.isEmail(""));
        assertFalse(Validation.isEmail(null));
        assertTrue(Validation.isEmail("a".repeat(60) + "@x.com"));
        assertFalse(Validation.isEmail("a".repeat(Validation.EMAIL_MAX) + "@x.com"));
    }

    @Test
    void passwordPolicy() {
        assertTrue(Validation.isNewPassword("12345678"));
        assertFalse(Validation.isNewPassword("1234567"));
        assertFalse(Validation.isNewPassword("a".repeat(51)));
        // Las contraseñas anteriores al mínimo actual siguen sirviendo para entrar.
        assertTrue(Validation.isPassword("123456"));
        assertFalse(Validation.isPassword(""));
        assertFalse(Validation.isPassword("a".repeat(51)));
    }

    @Test
    void localPathsNeverLeaveTheSite() {
        assertTrue(Validation.isLocalPath("/Answer/Add/3"));
        assertTrue(Validation.isLocalPath("/User/Index?profile=demo&p=2"));
        for (String url : new String[]{null, "", "Poll/Index", "https://x.example/", "//x.example/", "/\\x.example/",
            "/\t/x.example/", "/Poll\r\nX: y"}) {
            assertFalse(Validation.isLocalPath(url), url);
        }
    }

    @Test
    void userNamePattern() {
        assertTrue(Validation.isUserName("usuario-1"));
        assertFalse(Validation.isUserName("usuario con espacios"));
        assertFalse(Validation.isUserName("ñandu"));
        assertFalse(Validation.isUserName("a".repeat(26)));
    }

    @Test
    void pollFields() {
        assertTrue(Validation.isPollTitle("Título"));
        assertFalse(Validation.isPollTitle("a".repeat(251)));
        assertTrue(Validation.isPollDescription("Descripción"));
        assertFalse(Validation.isPollDescription(""));
        assertTrue(Validation.isPollPosition(1));
        assertFalse(Validation.isPollPosition(0));
        assertFalse(Validation.isPollPosition(1_000_000));
        assertFalse(Validation.isPollPosition(null));
    }

    @Test
    void answerFields() {
        assertTrue(Validation.isStars(1));
        assertTrue(Validation.isStars(5));
        assertFalse(Validation.isStars(0));
        assertFalse(Validation.isStars(6));
        assertTrue(Validation.isComment(null));
        assertTrue(Validation.isComment(""));
        assertFalse(Validation.isComment("a".repeat(1001)));
    }

    @Test
    void parseIntTolerantOfBadInput() {
        assertEquals(5, Validation.parseInt("5"));
        assertEquals(5, Validation.parseInt(" 5 "));
        assertNull(Validation.parseInt("abc"));
        assertNull(Validation.parseInt(null));
    }
}
