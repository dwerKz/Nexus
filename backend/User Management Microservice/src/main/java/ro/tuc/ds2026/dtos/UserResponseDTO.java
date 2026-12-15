package ro.tuc.ds2026.dtos;

import java.util.UUID;

import ro.tuc.ds2026.entities.Role;

public class UserResponseDTO {
    private UUID id;
    private String username;
    private String email;
    private Role role;

    public UserResponseDTO() { }

    public UserResponseDTO(UUID id, String username, String email, Role role) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.role = role;
    }

    public UUID getId() { return id; }

    public void setId(UUID id) { this.id = id; }

    public String getUsername() { return username; }

    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }

    public void setEmail(String email) { this.email = email; }

    public Role getRole() { return role; }

    public void setRole(Role role) { this.role = role; }
}
