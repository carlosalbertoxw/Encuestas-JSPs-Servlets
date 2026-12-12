package encuestas.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Redirección de http a https, activable con {@code FORCE_HTTPS=true} cuando la aplicación está
 * detrás de un proxy de confianza que termina TLS. El destino sale de {@code APP_BASE_URL}, no de
 * la cabecera Host. Las sondas de salud quedan fuera: se consultan por http dentro del contenedor.
 */
public class HttpsRedirectFilter extends HttpFilter {

    private static final int PERMANENT_REDIRECT = 308;

    private final String httpsBaseUrl;

    public HttpsRedirectFilter(String baseUrl) {
        this.httpsBaseUrl = baseUrl.replaceFirst("^http:", "https:");
    }

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request.isSecure() || request.getServletPath().startsWith("/health/")) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(PERMANENT_REDIRECT);
        response.setHeader("Location", target(request.getRequestURI(), request.getQueryString()));
    }

    /**
     * La barra que sigue al dominio es fija: así la ruta recibida nunca puede alargarlo ni
     * cambiarlo ({@code https://sitio} + {@code .otro.com} o {@code @otro.com}).
     */
    String target(String requestUri, String queryString) {
        String path = requestUri.startsWith("/") ? requestUri.substring(1) : requestUri;
        return httpsBaseUrl + "/" + path + (queryString == null ? "" : "?" + queryString);
    }
}
