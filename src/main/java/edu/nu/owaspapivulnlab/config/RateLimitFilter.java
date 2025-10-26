package edu.nu.owaspapivulnlab.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RateLimitFilter
 *
 * Replaces external Bucket4j usage with a small in-process TokenBucket to avoid
 * compile-time errors when Bucket4j isn't available. Behavior (limits & keys)
 * preserved to match original intent.
 *
 * NOTE: this is an in-memory limiter (one JVM). If you need distributed limits,
 * reintroduce a shared backing (Redis, etc.) or restore Bucket4j with a cluster backend.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    /**
     * Map of rate-limiter buckets keyed by strategy:
     * - "LOGIN:<ip>"
     * - "USER:<username>"
     * - "IP:<ip>"
     */
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    /**
     * Creates a token bucket for regular users/IPs:
     * capacity = 100 tokens, refill 100 tokens per 60 seconds (i.e. 100/min)
     */
    private TokenBucket newUserBucket() {
        return new TokenBucket(100, Duration.ofMinutes(1), 100);
    }

    /**
     * Creates a token bucket for login endpoint:
     * capacity = 5 tokens, refill 5 tokens per 60 seconds (i.e. 5/min)
     */
    private TokenBucket newLoginBucket() {
        return new TokenBucket(5, Duration.ofMinutes(1), 5);
    }

    /**
     * Resolve the appropriate bucket for this request (login / authenticated user / IP).
     */
    private TokenBucket resolveBucket(HttpServletRequest request) {
        String path = request.getRequestURI();

        if (path.startsWith("/api/auth/login")) {
            String key = "LOGIN:" + getIpAddress(request);
            return buckets.computeIfAbsent(key, k -> newLoginBucket());
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName() != null && !"anonymousUser".equals(auth.getName())) {
            String key = "USER:" + auth.getName();
            return buckets.computeIfAbsent(key, k -> newUserBucket());
        }

        String key = "IP:" + getIpAddress(request);
        return buckets.computeIfAbsent(key, k -> newUserBucket());
    }

    /**
     * Extract client IP. If behind proxies, uses X-Forwarded-For first element.
     */
    private String getIpAddress(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isBlank()) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0].trim();
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/swagger")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/h2-console");
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        TokenBucket bucket = resolveBucket(request);

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
        } else {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("""
                {
                    "error":"Too Many Requests",
                    "message":"Rate limit exceeded. Try again later."
                }
                """);
        }
    }

    /**
     * Simple token-bucket with linear refill.
     *
     * capacity: max tokens
     * refillPeriod: period over which refillAmount tokens are added
     * refillAmount: tokens added each refillPeriod (e.g., 100 tokens per 1 minute)
     *
     * Implementation notes:
     * - The tokens are stored in a double to allow fractional refill increments.
     * - tryConsume is synchronized to be thread-safe per-bucket.
     */
    private static final class TokenBucket {
        private final double capacity;
        private final long refillPeriodMillis;
        private final double refillAmountPerPeriod;

        // current tokens (may be fractional)
        private double tokens;
        // last refill time in millis
        private long lastRefillTimestamp;

        TokenBucket(double capacity, Duration refillPeriod, double refillAmountPerPeriod) {
            this.capacity = capacity;
            this.tokens = capacity; // start full
            this.refillPeriodMillis = refillPeriod.toMillis();
            this.refillAmountPerPeriod = refillAmountPerPeriod;
            this.lastRefillTimestamp = System.currentTimeMillis();
        }

        /**
         * Try to consume given number of tokens. Returns true if allowed.
         */
        synchronized boolean tryConsume(int numTokens) {
            refill();

            if (tokens >= numTokens) {
                tokens -= numTokens;
                return true;
            } else {
                return false;
            }
        }

        /**
         * Refill tokens based on elapsed time since last refill.
         * Linear refill: tokensAdded = elapsedMillis / refillPeriodMillis * refillAmountPerPeriod
         */
        private void refill() {
            long now = System.currentTimeMillis();
            if (now <= lastRefillTimestamp) {
                return; // no time passed
            }

            long elapsed = now - lastRefillTimestamp;
            double periods = (double) elapsed / (double) refillPeriodMillis;
            if (periods <= 0.0) {
                return;
            }

            double tokensToAdd = periods * refillAmountPerPeriod;
            if (tokensToAdd > 0) {
                tokens = Math.min(capacity, tokens + tokensToAdd);
                lastRefillTimestamp = now;
            }
        }
    }
}
