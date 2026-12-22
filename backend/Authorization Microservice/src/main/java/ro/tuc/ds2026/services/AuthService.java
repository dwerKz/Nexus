package ro.tuc.ds2026.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import ro.tuc.ds2026.dtos.AuthResponse;
import ro.tuc.ds2026.dtos.InternalCredentialRequest;
import ro.tuc.ds2026.dtos.LoginRequest;
import ro.tuc.ds2026.dtos.RegisterRequest;
import ro.tuc.ds2026.entities.Credential;
import ro.tuc.ds2026.entities.RefreshToken;
import ro.tuc.ds2026.entities.Role;
import ro.tuc.ds2026.repositories.CredentialRepository;
import ro.tuc.ds2026.repositories.RefreshTokenRepository;

@Service
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long REUSE_GRACE_SECONDS = 10;

    private final CredentialRepository repository;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final RestClient restClient;
    private final String internalKey;
    private final String userServiceUrl;
    private final long refreshExpirationMs;

    public AuthService(CredentialRepository repository, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
                       JwtService jwt,
                       @Value("${security.internal-api-key}") String internalKey,
                       @Value("${user.service.url:http://localhost:8081}") String userServiceUrl,
                       @Value("${security.refresh.expiration-ms:604800000}") long refreshExpirationMs) {
        this.repository = repository;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.restClient = RestClient.create();
        this.internalKey = internalKey;
        this.userServiceUrl = userServiceUrl;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    public AuthResponse login(LoginRequest request) {
        Credential credential = repository.findByUsername(request.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password."));
        if (!encoder.matches(request.getPassword(), credential.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password.");
        }
        return toResponse(credential);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse refresh(String refreshToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(hash(refreshToken))
                .orElseThrow(AuthService::invalidRefreshToken);
        Instant now = Instant.now();
        if (stored.getRevokedAt() != null) {
            if (stored.getRevokedAt().isBefore(now.minusSeconds(REUSE_GRACE_SECONDS))) {
                refreshTokens.deleteAllForUser(stored.getUserId());
                throw invalidRefreshToken();
            }
            Credential current = repository.findByUserId(stored.getUserId())
                    .orElseThrow(AuthService::invalidRefreshToken);
            return new AuthResponse(jwt.generate(current), "Bearer", jwt.getExpirationMs() / 1000,
                    current.getUserId(), current.getUsername(), current.getRole().name(), null);
        }
        if (stored.getExpiresAt().isBefore(now)) {
            refreshTokens.delete(stored);
            throw invalidRefreshToken();
        }
        Credential credential = repository.findByUserId(stored.getUserId())
                .orElseThrow(AuthService::invalidRefreshToken);
        stored.setRevokedAt(now);
        refreshTokens.save(stored);
        return toResponse(credential);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findByTokenHash(hash(refreshToken)).ifPresent(refreshTokens::delete);
    }

    @Scheduled(cron = "${security.refresh.purge-cron:0 15 * * * *}")
    @Transactional
    public void purgeExpiredRefreshTokens() {
        refreshTokens.deleteExpired(Instant.now());
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (repository.existsByUsername(request.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists.");
        }
        Credential credential = repository.save(new Credential(
                UUID.randomUUID(), request.getUsername(), encoder.encode(request.getPassword()), Role.CLIENT));

        try {
            restClient.post()
                    .uri(userServiceUrl + "/user/internal/profile")
                    .header("X-Internal-Api-Key", internalKey)
                    .body(Map.of("userId", credential.getUserId(),
                            "username", credential.getUsername(),
                            "email", request.getEmail(),
                            "role", "CLIENT"))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.valueOf(ex.getStatusCode().value()),
                    "User Service rejected the request: " + ex.getStatusText(), ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "User Service is unavailable; registration could not be completed.", ex);
        }
        return toResponse(credential);
    }

    @Transactional
    public void createCredential(InternalCredentialRequest request, String key) {
        checkInternalKey(key);
        if (repository.existsByUsername(request.getUsername())
                || repository.findByUserId(request.getUserId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Credential already exists.");
        }
        repository.save(new Credential(request.getUserId(), request.getUsername(),
                encoder.encode(request.getPassword()), request.getRole()));
    }

    @Transactional
    public void updateCredential(UUID userId, InternalCredentialRequest request, String key) {
        checkInternalKey(key);
        boolean hasPassword = request.getPassword() != null && !request.getPassword().isBlank();
        Optional<Credential> sameName = repository.findByUsername(request.getUsername());
        if (sameName.isPresent() && !sameName.get().getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists.");
        }

        Credential credential = repository.findByUserId(userId).orElse(null);
        if (credential == null) {
            if (!hasPassword) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Credential not found; provide a new password to create it.");
            }
            credential = new Credential(userId, request.getUsername(), encoder.encode(request.getPassword()), request.getRole());
        } else {
            credential.setUsername(request.getUsername());
            credential.setRole(request.getRole());
            if (hasPassword) {
                credential.setPasswordHash(encoder.encode(request.getPassword()));
            }
        }
        repository.save(credential);
        refreshTokens.deleteAllForUser(userId);
    }

    @Transactional
    public void deleteCredential(UUID userId, String key) {
        checkInternalKey(key);
        refreshTokens.deleteAllForUser(userId);
        repository.findByUserId(userId).ifPresent(repository::delete);
    }

    public Claims claims(String token) {
        return jwt.parse(token);
    }

    private AuthResponse toResponse(Credential credential) {
        return new AuthResponse(jwt.generate(credential), "Bearer", jwt.getExpirationMs() / 1000,
                credential.getUserId(), credential.getUsername(), credential.getRole().name(),
                issueRefreshToken(credential.getUserId()));
    }

    private String issueRefreshToken(UUID userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = Instant.now();
        refreshTokens.save(new RefreshToken(userId, hash(token), now.plusMillis(refreshExpirationMs), now));
        return token;
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ResponseStatusException invalidRefreshToken() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token.");
    }

    private void checkInternalKey(String key) {
        if (!internalKey.equals(key)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid internal API key.");
        }
    }
}
