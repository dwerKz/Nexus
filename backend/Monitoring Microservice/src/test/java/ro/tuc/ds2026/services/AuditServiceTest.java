package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import ro.tuc.ds2026.entities.AuditEntry;
import ro.tuc.ds2026.repositories.AuditEntryRepository;

class AuditServiceTest {
    private final AuditEntryRepository entries = mock(AuditEntryRepository.class);
    private final AuditService service = new AuditService(entries);

    @Test
    void anEntryKeepsTheActorAndTheTarget() {
        UUID target = UUID.randomUUID();

        service.record("admin-1", "HOST_DELETED", "HOST", target, "web-01");

        ArgumentCaptor<AuditEntry> saved = ArgumentCaptor.forClass(AuditEntry.class);
        verify(entries).save(saved.capture());
        assertEquals("admin-1", saved.getValue().getActor());
        assertEquals("HOST_DELETED", saved.getValue().getAction());
        assertEquals(target.toString(), saved.getValue().getTargetId());
    }

    @Test
    void anUnknownActorIsStoredAsUnknown() {
        service.record(null, "RULE_UPDATED", "RULE", null, null);

        ArgumentCaptor<AuditEntry> saved = ArgumentCaptor.forClass(AuditEntry.class);
        verify(entries).save(saved.capture());
        assertEquals("unknown", saved.getValue().getActor());
    }
}
