package io.github.kishoregit07t.testpilot.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.core.env.Environment;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class LocalApiGuard extends OncePerRequestFilter {
    private final byte[] key;

    public LocalApiGuard(Environment env) {
        String configured = env.getProperty("TESTPILOT_ACCESS_KEY", "");
        if ((env.matchesProfiles("postgres") || !configured.isEmpty()) && configured.length() < 32)
            throw new IllegalStateException("Set a random TESTPILOT_ACCESS_KEY of at least 32 characters");
        key = configured.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Security-Policy", "default-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'none'");
        String host = request.getHeader("Host");
        String origin = request.getHeader("Origin");
        if (host == null || !host.matches("(127\\.0\\.0\\.1|localhost)(:[0-9]+)?")
                || (origin != null && !origin.equals("http://" + host))
                || (!"GET".equals(request.getMethod()) && !"local".equals(request.getHeader("X-TestPilot")))) {
            response.setStatus(403);
            return;
        }
        response.setHeader("Cache-Control", "no-store");
        if (key.length > 0 && request.getServletPath().startsWith("/api/")) {
            var session = request.getSession();
            if (!Boolean.TRUE.equals(session.getAttribute("owner"))) {
                var supplied = request.getHeader("X-Workspace-Key");
                if (supplied == null || !MessageDigest.isEqual(key, supplied.getBytes(StandardCharsets.UTF_8))) {
                    response.setStatus(401);
                    return;
                }
                request.changeSessionId();
                session.setAttribute("owner", true);
            }
        }
        chain.doFilter(request, response);
    }
}
