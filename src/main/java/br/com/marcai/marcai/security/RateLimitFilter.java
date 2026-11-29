package br.com.marcai.marcai.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limite simples por IP (janela de 1 minuto): protege login/cadastro contra força bruta
 * e a agenda pública contra abuso. Fica em memória: com várias instâncias, use também
 * limite no balanceador/CDN (Cloudflare, API Gateway) ou Redis.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;
    private static final int AUTH_LIMIT = 10;
    private static final int PUBLIC_LIMIT = 60;

    private record Window(long start, AtomicInteger count) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        boolean auth = path.startsWith("/api/auth/");
        boolean pub = path.startsWith("/api/public/");

        if (auth || pub) {
            long now = System.currentTimeMillis();
            int limit = auth ? AUTH_LIMIT : PUBLIC_LIMIT;
            String key = (auth ? "a:" : "p:") + req.getRemoteAddr();
            Window w = windows.compute(key, (k, old) ->
                    old == null || now - old.start() > WINDOW_MS ? new Window(now, new AtomicInteger()) : old);

            if (w.count().incrementAndGet() > limit) {
                res.setStatus(429);
                res.setHeader("Retry-After", "60");
                res.setContentType("application/json");
                res.getWriter().write("{\"title\":\"Too Many Requests\",\"status\":429}");
                return;
            }
            if (windows.size() > 50_000) {
                windows.entrySet().removeIf(e -> now - e.getValue().start() > WINDOW_MS);
            }
        }
        chain.doFilter(req, res);
    }
}
