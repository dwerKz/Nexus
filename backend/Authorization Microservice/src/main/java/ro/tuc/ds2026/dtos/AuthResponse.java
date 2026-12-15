package ro.tuc.ds2026.dtos;

import java.util.UUID;

public record AuthResponse(String token, String tokenType, long expiresIn, UUID userId, String username, String role) {
}
