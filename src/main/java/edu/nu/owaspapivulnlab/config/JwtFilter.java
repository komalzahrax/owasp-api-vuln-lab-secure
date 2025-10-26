package edu.nu.owaspapivulnlab.config;

import edu.nu.owaspapivulnlab.service.JwtService;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

/**
 * ✅ Hardened JWT Filter
 * - Validates tokens via JwtService
 * - Handles 401 vs 403 correctly
 * - Catches all exceptions to prevent 500s
 */
@Component
public class JwtFilter extends OncePerRequestFilter {

    @Autowired
    private JwtService jwtService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain chain)
            throws ServletException, IOException {

        try {
            String authHeader = request.getHeader("Authorization");

            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                // No token → proceed as anonymous
                chain.doFilter(request, response);
                return;
            }

            String token = authHeader.substring(7);

            // 1️⃣ Validate token
            if (!jwtService.isTokenValid(token)) {
                sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token");
                return;
            }

            // 2️⃣ Extract user + role
            String username = jwtService.extractUsername(token);
            if (username == null) {
                sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid token subject");
                return;
            }

            String role = "USER";
            try {
                Object roleClaim = jwtService.getClaims(token).get("role");
                if (roleClaim != null) role = roleClaim.toString();
            } catch (Exception ignored) {}

            // 3️⃣ Role enforcement for protected routes
            String path = request.getRequestURI();

            if (path.startsWith("/api/users") && !role.equals("ADMIN")) {
                sendError(response, HttpServletResponse.SC_FORBIDDEN, "Admin role required");
                return;
            }

            if (path.contains("/mine") && !role.equals("USER")) {
                sendError(response, HttpServletResponse.SC_FORBIDDEN, "User access only");
                return;
            }

            // 4️⃣ Authenticate request
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            username,
                            null,
                            Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role))
                    );

            SecurityContextHolder.getContext().setAuthentication(authentication);

            chain.doFilter(request, response);

        } catch (ExpiredJwtException e) {
            sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Token expired");

        } catch (JwtException e) {
            sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Malformed JWT");

        } catch (IllegalArgumentException e) {
            sendError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied");

        } catch (Exception e) {
            // Catch-all fallback for 500s
            e.printStackTrace();
            sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication failed");
        }
    }

    private void sendError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
