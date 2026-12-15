package ro.tuc.ds2026.services;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.dtos.InternalUserProfileRequest;
import ro.tuc.ds2026.dtos.UserRequestDTO;
import ro.tuc.ds2026.dtos.UserResponseDTO;
import ro.tuc.ds2026.dtos.builder.UserBuilder;
import ro.tuc.ds2026.entities.User;
import ro.tuc.ds2026.messaging.SyncEvent;
import ro.tuc.ds2026.messaging.SyncPublisher;
import ro.tuc.ds2026.messaging.SyncTopology;
import ro.tuc.ds2026.repositories.UserRepository;

@Service
public class UserService {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);
    private final UserRepository repository;
    private final RestClient restClient;
    private final String deviceServiceUrl;
    private final String authServiceUrl;
    private final String internalApiKey;
    private final SyncPublisher publisher;

    public UserService(UserRepository repository, RestClient restClient,
                       @Value("${device.service.url:http://localhost:8082}") String deviceServiceUrl,
                       @Value("${auth.service.url:http://localhost:8083}") String authServiceUrl,
                       @Value("${auth.internal-api-key:local-internal-key-change-me}") String internalApiKey,
                       SyncPublisher publisher) {
        this.repository = repository;
        this.restClient = restClient;
        this.deviceServiceUrl = deviceServiceUrl;
        this.authServiceUrl = authServiceUrl;
        this.internalApiKey = internalApiKey;
        this.publisher = publisher;
    }

    @Transactional(readOnly = true)
    public List<UserResponseDTO> findAll() {
        return repository.findAll().stream().map(UserBuilder::toUserResponseDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserResponseDTO findById(UUID id) {
        return UserBuilder.toUserResponseDTO(getOrThrow(id));
    }

    @Transactional
    public void createProfile(InternalUserProfileRequest request) {
        if (repository.existsByUsername(request.getUsername()) || repository.existsById(request.getUserId())) {
            throw new ResourceConflictException("User profile already exists.");
        }
        User user = new User(request.getUsername(), request.getEmail(), request.getRole());
        user.setId(request.getUserId());
        repository.save(user);
        publishCreated(user);
    }

    @Transactional
    public UserResponseDTO create(UserRequestDTO dto) {
        checkPassword(dto.getPassword());
        if (repository.existsByUsername(dto.getUsername())) {
            throw new ResourceConflictException("Username already exists.");
        }
        User saved = repository.save(new User(dto.getUsername(), dto.getEmail(), dto.getRole()));

        try {
            restClient.post()
                    .uri(authServiceUrl + "/auth/internal/credentials")
                    .header("X-Internal-Api-Key", internalApiKey)
                    .body(Map.of("userId", saved.getId(),
                            "username", saved.getUsername(),
                            "password", dto.getPassword(),
                            "role", saved.getRole().name()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw rejectedByAuth(ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Authorization Service is unavailable; user was not created.", ex);
        }
        LOGGER.info("Created user id={}", saved.getId());
        publishCreated(saved);
        return UserBuilder.toUserResponseDTO(saved);
    }

    @Transactional
    public UserResponseDTO update(UUID id, UserRequestDTO dto) {
        User user = getOrThrow(id);
        if (!user.getUsername().equals(dto.getUsername()) && repository.existsByUsername(dto.getUsername())) {
            throw new ResourceConflictException("Username already exists.");
        }
        String password = dto.getPassword();
        if (password != null && !password.isBlank()) {
            checkPassword(password);
        }
        user.setUsername(dto.getUsername());
        user.setEmail(dto.getEmail());
        user.setRole(dto.getRole());
        User saved = repository.save(user);

        try {
            restClient.put()
                    .uri(authServiceUrl + "/auth/internal/credentials/{userId}", id)
                    .header("X-Internal-Api-Key", internalApiKey)
                    .body(Map.of("userId", id,
                            "username", dto.getUsername(),
                            "password", password == null ? "" : password,
                            "role", dto.getRole().name()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw rejectedByAuth(ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Authorization Service is unavailable; user was not updated.", ex);
        }
        LOGGER.info("Updated user id={}", id);
        return UserBuilder.toUserResponseDTO(saved);
    }

    @Transactional
    public void delete(UUID id) {
        User user = getOrThrow(id);
        try {
            restClient.delete()
                    .uri(deviceServiceUrl + "/device/assignment/user/{userId}", id)
                    .retrieve()
                    .toBodilessEntity();
            restClient.delete()
                    .uri(authServiceUrl + "/auth/internal/credentials/{userId}", id)
                    .header("X-Internal-Api-Key", internalApiKey)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            LOGGER.error("Could not clean up dependencies for user id={}", id, ex);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A dependent service is unavailable; user was not deleted.", ex);
        }
        repository.delete(user);
        LOGGER.info("Deleted user id={}", id);
        publisher.publishAfterCommit(SyncTopology.USER_DELETED,
                SyncEvent.user(SyncTopology.USER_DELETED, id, user.getUsername()));
    }

    private void publishCreated(User user) {
        publisher.publishAfterCommit(SyncTopology.USER_CREATED,
                SyncEvent.user(SyncTopology.USER_CREATED, user.getId(), user.getUsername()));
    }

    private void checkPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is required when creating a user.");
        }
        if (password.length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must contain at least 8 characters.");
        }
    }

    private ResponseStatusException rejectedByAuth(RestClientResponseException ex) {
        return new ResponseStatusException(HttpStatus.valueOf(ex.getStatusCode().value()),
                "Authorization Service rejected the request: " + ex.getStatusText(), ex);
    }

    private User getOrThrow(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }
}
