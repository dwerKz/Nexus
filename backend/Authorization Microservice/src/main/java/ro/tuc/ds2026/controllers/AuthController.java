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
import java.time.Duration;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.server.ResponseStatusException;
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
    static final String REFRESH_COOKIE = "nexus_refresh";
    static final String REQUEST_MARKER_HEADER = "X-Requested-With";
    static final String REQUEST_MARKER = "nexus-web";

    private final AuthService service;
    private final long refreshExpirationMs;

    public AuthController(AuthService service,
                          @Value("${security.refresh.expiration-ms:604800000}") long refreshExpirationMs) {
        this.service = service;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    @Operation(summary = "Authenticate a user, issue a JWT and set the refresh cookie")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return withRefreshCookie(HttpStatus.OK, service.login(request), http);
    }

    @Operation(summary = "Use the refresh cookie to get a new access token and a rotated refresh cookie")
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @RequestHeader(name = REQUEST_MARKER_HEADER, required = false) String marker,
            HttpServletRequest http) {
        requireMarker(marker);
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token.");
        }
        return withRefreshCookie(HttpStatus.OK, service.refresh(refreshToken), http);
    }

    @Operation(summary = "Revoke the refresh token and clear its cookie")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @RequestHeader(name = REQUEST_MARKER_HEADER, required = false) String marker,
            HttpServletRequest http) {
        requireMarker(marker);
        if (refreshToken != null && !refreshToken.isBlank()) {
            service.logout(refreshToken);
        }
        ResponseCookie cleared = cookie("", Duration.ZERO, http);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cleared.toString()).build();
    }

    @Operation(summary = "Register a new CLIENT account")
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        return withRefreshCookie(HttpStatus.CREATED, service.register(request), http);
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

    private ResponseEntity<AuthResponse> withRefreshCookie(HttpStatus status, AuthResponse response,
                                                           HttpServletRequest http) {
        AuthResponse body = new AuthResponse(response.token(), response.tokenType(), response.expiresIn(),
                response.userId(), response.username(), response.role(), null);
        if (response.refreshToken() == null) {
            return ResponseEntity.status(status).body(body);
        }
        ResponseCookie cookie = cookie(response.refreshToken(), Duration.ofMillis(refreshExpirationMs), http);
        return ResponseEntity.status(status).header(HttpHeaders.SET_COOKIE, cookie.toString()).body(body);
    }

    private static ResponseCookie cookie(String value, Duration maxAge, HttpServletRequest http) {
        boolean secure = http.isSecure() || "https".equalsIgnoreCase(http.getHeader("X-Forwarded-Proto"));
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(maxAge)
                .build();
    }

    private static void requireMarker(String marker) {
        if (!REQUEST_MARKER.equals(marker)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing request marker.");
        }
    }
}
