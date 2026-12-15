package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.dtos.UserRequestDTO;
import ro.tuc.ds2026.entities.Role;
import ro.tuc.ds2026.entities.User;
import ro.tuc.ds2026.messaging.SyncPublisher;
import ro.tuc.ds2026.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock
    UserRepository repository;

    @Mock
    RestClient restClient;

    @Mock
    SyncPublisher publisher;

    @InjectMocks
    UserService service;

    private UserRequestDTO dto;

    @BeforeEach
    void setUp() {
        dto = new UserRequestDTO();
        dto.setUsername("client01");
        dto.setPassword("password123");
        dto.setEmail("client01@example.com");
        dto.setRole(Role.CLIENT);
    }

    @Test
    void createRejectsDuplicateUsername() {
        when(repository.existsByUsername("client01")).thenReturn(true);

        assertThrows(ResourceConflictException.class, () -> service.create(dto));
        verify(repository, never()).save(any(User.class));
        verifyNoInteractions(publisher);
    }

    @Test
    void findByIdRejectsMissingUser() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(id));
    }
}
