package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.UnauthorizedException;
import ro.tuc.ds2026.entities.MonitoredHost;
import ro.tuc.ds2026.repositories.MonitoredHostRepository;

class HostKeyServiceTest {
    private final MonitoredHostRepository hosts = mock(MonitoredHostRepository.class);
    private final HostKeyService service = new HostKeyService(hosts);
    private final UUID hostId = UUID.randomUUID();
    private MonitoredHost host;

    @BeforeEach
    void setUp() {
        host = new MonitoredHost();
        host.setId(hostId);
        when(hosts.findById(hostId)).thenReturn(Optional.of(host));
    }

    @Test
    void theIssuedKeyIsStoredOnlyAsAHash() {
        String key = service.issue(hostId);

        assertTrue(key.startsWith("nxk_"));
        assertNotEquals(key, host.getApiKeyHash());
        assertEquals(HostKeyService.hash(key), host.getApiKeyHash());
        assertTrue(host.isApiKeyConfigured());
    }

    @Test
    void theIssuedKeyAuthenticatesTheHost() {
        String key = service.issue(hostId);

        service.authenticate(hostId, key);
    }

    @Test
    void aNewKeyReplacesTheOldOne() {
        String first = service.issue(hostId);
        service.issue(hostId);

        assertThrows(UnauthorizedException.class, () -> service.authenticate(hostId, first));
    }

    @Test
    void aWrongOrMissingKeyIsRefused() {
        service.issue(hostId);

        assertThrows(UnauthorizedException.class, () -> service.authenticate(hostId, "nxk_wrong"));
        assertThrows(UnauthorizedException.class, () -> service.authenticate(hostId, null));
        assertThrows(UnauthorizedException.class, () -> service.authenticate(hostId, " "));
    }

    @Test
    void aHostWithoutAKeyOrUnknownIsRefused() {
        assertThrows(UnauthorizedException.class, () -> service.authenticate(hostId, "nxk_any"));
        assertThrows(UnauthorizedException.class, () -> service.authenticate(UUID.randomUUID(), "nxk_any"));
    }

    @Test
    void aKeyCannotBeIssuedForAnUnknownHost() {
        assertThrows(ResourceNotFoundException.class, () -> service.issue(UUID.randomUUID()));
    }
}
