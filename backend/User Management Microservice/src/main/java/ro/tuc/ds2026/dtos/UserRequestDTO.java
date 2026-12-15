package ro.tuc.ds2026.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ro.tuc.ds2026.entities.Role;

public class UserRequestDTO {
    @NotBlank
    @Size(min = 3, max = 80)
    private String username;

    @Size(max = 100)
    private String password;

    @NotBlank
    @Email
    @Size(max = 120)
    private String email;

    @NotNull
    private Role role;

    public UserRequestDTO() { }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
}
