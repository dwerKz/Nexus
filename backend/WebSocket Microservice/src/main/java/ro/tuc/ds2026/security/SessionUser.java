package ro.tuc.ds2026.security;

import java.security.Principal;
import java.time.Instant;

public record SessionUser(String userId, String username, String role, Instant expiresAt) implements Principal {

    @Override
    public String getName() {
        return userId;
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isAnalyst() {
        return "ANALYST".equals(role);
    }

    public boolean isExpired() {
        return expiresAt.isBefore(Instant.now());
    }
}
