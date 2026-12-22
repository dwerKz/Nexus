package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import ro.tuc.ds2026.dtos.AuthResponse;
import ro.tuc.ds2026.dtos.LoginRequest;
import ro.tuc.ds2026.entities.Credential;
import ro.tuc.ds2026.entities.RefreshToken;
import ro.tuc.ds2026.entities.Role;
import ro.tuc.ds2026.repositories.CredentialRepository;
import ro.tuc.ds2026.repositories.RefreshTokenRepository;

class AuthServiceTest {
    private final CredentialRepository credentials = mock(CredentialRepository.class);
    private final RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final JwtService jwt = new JwtService("test-secret-that-is-at-least-32-characters-long", 900000);
    private final UUID userId = UUID.randomUUID();
    private Credential credential;
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(credentials, refreshTokens, encoder, jwt, "key", "http://localhost:8081", 604800000);
        credential = new Credential(userId, "client01", encoder.encode("secret-123"), Role.CLIENT);
        when(credentials.findByUsername("client01")).thenReturn(Optional.of(credential));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(credential));
    }

    private RefreshToken stored(String token, Instant expiresAt, Instant revokedAt) {
        RefreshToken stored = new RefreshToken(userId, AuthService.hash(token), expiresAt, Instant.now());
        stored.setRevokedAt(revokedAt);
        when(refreshTokens.findByTokenHash(AuthService.hash(token))).thenReturn(Optional.of(stored));
        return stored;
    }

    private LoginRequest loginRequest() {
        LoginRequest request = new LoginRequest();
        request.setUsername("client01");
        request.setPassword("secret-123");
        return request;
    }

    @Test
    void loginIssuesARefreshTokenAndStoresOnlyItsHash() {
        AuthResponse response = service.login(loginRequest());

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokens).save(saved.capture());
        assertNotNull(response.refreshToken());
        assertNotEquals(response.refreshToken(), saved.getValue().getTokenHash());
        assertEquals(AuthService.hash(response.refreshToken()), saved.getValue().getTokenHash());
        assertEquals(900, response.expiresIn());
    }

    @Test
    void refreshRotatesTheToken() {
        RefreshToken stored = stored("old-token", Instant.now().plusSeconds(600), null);

        AuthResponse response = service.refresh("old-token");

        assertNotNull(stored.getRevokedAt());
        assertNotEquals("old-token", response.refreshToken());
        assertEquals("client01", response.username());
        assertEquals(userId, response.userId());
    }

    @Test
    void anUnknownRefreshTokenIsRejected() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.refresh("missing"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
    }

    @Test
    void anExpiredRefreshTokenIsRejectedAndRemoved() {
        RefreshToken stored = stored("expired", Instant.now().minusSeconds(5), null);

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.refresh("expired"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verify(refreshTokens).delete(stored);
    }

    @Test
    void reusingARevokedTokenRevokesEveryTokenOfTheUser() {
        stored("used", Instant.now().plusSeconds(600), Instant.now().minusSeconds(300));

        assertThrows(ResponseStatusException.class, () -> service.refresh("used"));

        verify(refreshTokens).deleteAllForUser(userId);
    }

    @Test
    void aTokenReusedRightAfterItsRotationGetsAnAccessTokenButNoNewRefreshToken() {
        stored("just-used", Instant.now().plusSeconds(600), Instant.now().minusSeconds(2));

        AuthResponse response = service.refresh("just-used");

        assertNotNull(response.token());
        assertNull(response.refreshToken());
        verify(refreshTokens, never()).deleteAllForUser(any());
        verify(refreshTokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void aTokenReusedRightAfterItsRotationFailsWhenTheAccountIsGone() {
        stored("just-used", Instant.now().plusSeconds(600), Instant.now().minusSeconds(2));
        when(credentials.findByUserId(userId)).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () -> service.refresh("just-used"));
    }

    @Test
    void refreshFailsWhenTheAccountNoLongerExists() {
        stored("orphan", Instant.now().plusSeconds(600), null);
        when(credentials.findByUserId(userId)).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () -> service.refresh("orphan"));
    }

    @Test
    void logoutRemovesTheToken() {
        RefreshToken stored = stored("bye", Instant.now().plusSeconds(600), null);

        service.logout("bye");

        verify(refreshTokens).delete(stored);
    }

    @Test
    void logoutWithAnUnknownTokenIsIgnored() {
        service.logout("unknown");

        verify(refreshTokens, never()).delete(any(RefreshToken.class));
        assertNull(refreshTokens.findByTokenHash("x").orElse(null));
    }
}
