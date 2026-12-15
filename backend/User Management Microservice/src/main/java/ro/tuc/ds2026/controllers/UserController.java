package ro.tuc.ds2026.controllers;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import ro.tuc.ds2026.dtos.InternalUserProfileRequest;
import ro.tuc.ds2026.dtos.UserRequestDTO;
import ro.tuc.ds2026.dtos.UserResponseDTO;
import ro.tuc.ds2026.services.UserService;

@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid input or path parameter"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT (gateway)"),
        @ApiResponse(responseCode = "403", description = "Role not allowed (gateway)"),
        @ApiResponse(responseCode = "404", description = "User not found"),
        @ApiResponse(responseCode = "409", description = "Username already exists")
})
@RestController
@Tag(name = "Users", description = "Operations for user accounts")
@RequestMapping(value = "/user")
public class UserController {
    private final UserService service;
    private final String internalApiKey;

    public UserController(UserService service, @Value("${auth.internal-api-key:local-internal-key-change-me}") String internalApiKey) {
        this.service = service;
        this.internalApiKey = internalApiKey;
    }

    @PostMapping("/internal/profile")
    @Operation(hidden = true)
    public ResponseEntity<Void> createInternalProfile(@Valid @RequestBody InternalUserProfileRequest request,
            @RequestHeader("X-Internal-Api-Key") String suppliedKey) {
        if (!internalApiKey.equals(suppliedKey)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid internal API key.");
        }
        service.createProfile(request);
        return ResponseEntity.status(201).build();
    }

    @Operation(summary = "Get all users")
    @GetMapping
    public List<UserResponseDTO> findAll() {
        return service.findAll();
    }

    @Operation(summary = "Get a user by ID")
    @GetMapping("/{id}")
    public UserResponseDTO findById(@PathVariable("id") UUID id) {
        return service.findById(id);
    }

    @Operation(summary = "Create a user and its login credentials")
    @PostMapping
    public ResponseEntity<UserResponseDTO> create(@Valid @RequestBody UserRequestDTO dto) {
        UserResponseDTO created = service.create(dto);
        return ResponseEntity.created(URI.create("/api/users/" + created.getId())).body(created);
    }

    @Operation(summary = "Update a user and its login credentials")
    @PutMapping("/{id}")
    public UserResponseDTO update(@PathVariable("id") UUID id, @Valid @RequestBody UserRequestDTO dto) {
        return service.update(id, dto);
    }

    @Operation(summary = "Delete a user and related assignments")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
