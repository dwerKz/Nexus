package ro.tuc.ds2026.dtos;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthResponse(String token, String tokenType, long expiresIn, UUID userId, String username, String role,
                           String refreshToken) {
}
