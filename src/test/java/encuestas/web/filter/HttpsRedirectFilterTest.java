package encuestas.web.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HttpsRedirectFilterTest {

    private final HttpsRedirectFilter filter = new HttpsRedirectFilter("http://encuestas.example.com");

    @Test
    void redirigeALaMismaRutaPorHttps() {
        assertEquals("https://encuestas.example.com/", filter.target("/", null));
        assertEquals("https://encuestas.example.com/Poll/Index?page=2", filter.target("/Poll/Index", "page=2"));
    }

    @Test
    void laRutaRecibidaNoPuedeCambiarElDominio() {
        assertEquals("https://encuestas.example.com/.malicioso.example/", filter.target(".malicioso.example/", null));
        assertEquals("https://encuestas.example.com/@malicioso.example/", filter.target("@malicioso.example/", null));
        assertEquals("https://encuestas.example.com//malicioso.example/", filter.target("//malicioso.example/", null));
    }
}
