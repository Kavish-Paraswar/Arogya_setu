package com.arogya.rural.security;

import com.arogya.rural.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

@Service
public class JwtService {

    /** The fallback in application.properties; anyone reading the repository knows it. */
    static final String DEFAULT_DEVELOPMENT_SECRET = "change-this-development-secret-before-production";
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(String secret, long expirationMs) {
        this(secret, expirationMs, false);
    }

    @Autowired
    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms}") long expirationMs,
            @Value("${app.require-strong-secrets:false}") boolean requireStrongSecrets
    ) {
        checkSecret(secret, requireStrongSecrets);
        this.signingKey = Keys.hmacShaKeyFor(sha256(secret));
        this.expirationMs = expirationMs;
    }

    static void checkSecret(String secret, boolean requireStrongSecrets) {
        if (!DEFAULT_DEVELOPMENT_SECRET.equals(secret)) {
            return;
        }
        if (requireStrongSecrets) {
            throw new IllegalStateException(
                    "JWT_SECRET is not set: refusing to start with the public default secret because "
                            + "APP_REQUIRE_STRONG_SECRETS=true. Set JWT_SECRET to a long random value.");
        }
        log.warn("JWT_SECRET is not set; using the public development default. Tokens can be forged by anyone "
                + "who reads the repository. Set JWT_SECRET before deploying.");
    }

    public String generateToken(User user) {
        Date now = new Date();
        Date expiresAt = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("id", user.getId())
                .claim("role", user.getRole().getValue())
                .claim("version", user.getTokenVersion())
                .issuedAt(now)
                .expiration(expiresAt)
                .signWith(signingKey)
                .compact();
    }

    public Long extractUserId(String token) {
        Claims claims = parseClaims(token);
        return Long.valueOf(claims.getSubject());
    }

    public boolean matchesVersion(String token, int version) {
        Number stored = parseClaims(token).get("version", Number.class);
        return (stored == null ? 0 : stored.intValue()) == version;
    }
    public boolean isTokenValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
