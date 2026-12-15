package ro.tuc.ds2026.dtos;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ro.tuc.ds2026.entities.Role;

public class InternalUserProfileRequest {
    @NotNull
    private UUID userId;

    @NotBlank
    private String username;

    @NotBlank
    @Email
    private String email;

    @NotNull
    private Role role;

    public InternalUserProfileRequest() { }

    public UUID getUserId() { return userId; }

    public void setUserId(UUID userId) { this.userId = userId; }

    public String getUsername() { return username; }

    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }

    public void setEmail(String email) { this.email = email; }

    public Role getRole() { return role; }

    public void setRole(Role role) { this.role = role; }
}
