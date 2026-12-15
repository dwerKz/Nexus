package ro.tuc.ds2026.controllers;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import ro.tuc.ds2026.dtos.AuthResponse;
import ro.tuc.ds2026.dtos.InternalCredentialRequest;
import ro.tuc.ds2026.dtos.LoginRequest;
import ro.tuc.ds2026.dtos.RegisterRequest;
import ro.tuc.ds2026.services.AuthService;

@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid input"),
        @ApiResponse(responseCode = "401", description = "Invalid username or password"),
        @ApiResponse(responseCode = "409", description = "Username already exists")
})
@RestController
@Tag(name = "Authentication", description = "Registration, login and internal credential management")
@RequestMapping(value = "/auth")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @Operation(summary = "Authenticate a user and issue a JWT")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @Operation(summary = "Register a new CLIENT account")
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(201).body(service.register(request));
    }

    @Operation(hidden = true)
    @PostMapping("/internal/credentials")
    public ResponseEntity<Void> create(@Valid @RequestBody InternalCredentialRequest request,
                                       @RequestHeader("X-Internal-Api-Key") String key) {
        service.createCredential(request, key);
        return ResponseEntity.status(201).build();
    }

    @Operation(hidden = true)
    @PutMapping("/internal/credentials/{userId}")
    public ResponseEntity<Void> update(@PathVariable("userId") UUID userId,
                                       @RequestBody InternalCredentialRequest request,
                                       @RequestHeader("X-Internal-Api-Key") String key) {
        service.updateCredential(userId, request, key);
        return ResponseEntity.noContent().build();
    }

    @Operation(hidden = true)
    @DeleteMapping("/internal/credentials/{userId}")
    public ResponseEntity<Void> delete(@PathVariable("userId") UUID userId,
                                       @RequestHeader("X-Internal-Api-Key") String key) {
        service.deleteCredential(userId, key);
        return ResponseEntity.noContent().build();
    }
}
