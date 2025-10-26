package edu.nu.owaspapivulnlab.service;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.Map;

/**
 * 🔒 Hardened JWT Service
 * - Uses strong key from environment variable
 * - Includes issuer and audience validation
 * - Enforces short expiration and signature validation
 */
@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expirationMs}")
    private long expirationMs;

    @Value("${jwt.issuer}")
    private String issuer;

    @Value("${jwt.audience}")
    private String audience;

    /** 🔐 Ensure strong key (at least 256 bits) */
    private Key getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "JWT secret key must be at least 256 bits (32 bytes) long for HS256"
            );
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /** ✅ Issue JWT with iss + aud + expiry + signature */
    public String issue(String username, Map<String, Object> claims) {
        if (!claims.containsKey("role")) {
            claims.put("role", "USER");
        }
        claims.put("isAdmin", "ADMIN".equals(claims.get("role")));

        long now = System.currentTimeMillis();
        Date issuedAt = new Date(now);
        Date expiry = new Date(now + expirationMs);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuer(issuer)
                .setAudience(audience)
                .setIssuedAt(issuedAt)
                .setExpiration(expiry)
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /** ✅ Safely extract username */
    public String extractUsername(String token) {
        try {
            return getClaims(token).getSubject();
        } catch (JwtException e) {
            System.out.println("❌ JWT parse error: " + e.getMessage());
            return null;
        }
    }

    /** ✅ Validate signature, expiry, issuer, and audience */
    public boolean isTokenValid(String token) {
        try {
            Claims claims = getClaims(token);

            if (claims.getExpiration().before(new Date())) {
                System.out.println("❌ Token expired");
                return false;
            }

            if (!issuer.equals(claims.getIssuer())) {
                System.out.println("❌ Invalid issuer");
                return false;
            }

            if (!audience.equals(claims.getAudience())) {
                System.out.println("❌ Invalid audience");
                return false;
            }

            return true;
        } catch (ExpiredJwtException e) {
            System.out.println("❌ Token expired");
        } catch (JwtException e) {
            System.out.println("❌ Invalid JWT: " + e.getMessage());
        } catch (Exception e) {
            System.out.println("❌ JWT error: " + e.getMessage());
        }
        return false;
    }

    /**
     * ✅ Exposed parser with strong validation
     * Made PUBLIC so JwtFilter can access token claims (e.g. role)
     */
    public Claims getClaims(String token) {
        return Jwts.parserBuilder()
                .requireIssuer(issuer)
                .requireAudience(audience)
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
