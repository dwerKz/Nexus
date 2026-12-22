package ro.tuc.ds2026.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Set;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtVerifier {
    private static final Set<String> ROLES = Set.of("ADMIN", "ANALYST", "CLIENT");

    private final SecretKey key;

    public JwtVerifier(@Value("${security.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("JWT secret must contain at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public SessionUser verify(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        String subject = claims.getSubject();
        String role = claims.get("role", String.class);
        Date expiration = claims.getExpiration();
        if (subject == null || role == null || !ROLES.contains(role) || expiration == null) {
            throw new IllegalArgumentException("Token without subject, role or expiration");
        }
        UUID.fromString(subject);
        String username = claims.get("username", String.class);
        return new SessionUser(subject, username == null ? subject : username, role, expiration.toInstant());
    }
}
