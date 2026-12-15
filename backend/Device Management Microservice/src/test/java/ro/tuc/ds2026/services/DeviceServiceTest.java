package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.tuc.ds2026.dtos.DeviceRequestDTO;
import ro.tuc.ds2026.entities.Device;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.messaging.SyncEvent;
import ro.tuc.ds2026.messaging.SyncPublisher;
import ro.tuc.ds2026.messaging.SyncTopology;
import ro.tuc.ds2026.repositories.DeviceRepository;
import ro.tuc.ds2026.repositories.UserRefRepository;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {
    @Mock DeviceRepository repository;
    @Mock UserRefRepository users;
    @Mock SyncPublisher publisher;
    @InjectMocks DeviceService service;

    @Test void findByIdMissingDevice() {
        UUID id = UUID.randomUUID(); when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.findById(id));
    }

    @Test void createWithoutUserSkipsUserCheck() {
        DeviceRequestDTO dto = new DeviceRequestDTO(); dto.setName("Meter");
        dto.setMaxConsumption(new BigDecimal("4.500")); dto.setDescription("Test");
        when(repository.save(any(Device.class))).thenAnswer(inv -> inv.getArgument(0));
        service.create(dto);
        verifyNoInteractions(users);
        verify(repository).save(any(Device.class));
        verify(publisher).publishAfterCommit(eq(SyncTopology.DEVICE_CREATED), any(SyncEvent.class));
    }

    @Test void createWithUnknownUserIsRejected() {
        UUID userId = UUID.randomUUID();
        DeviceRequestDTO dto = new DeviceRequestDTO(); dto.setName("Meter");
        dto.setMaxConsumption(new BigDecimal("4.500")); dto.setUserId(userId);
        when(users.existsById(userId)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> service.create(dto));
        verify(repository, never()).save(any(Device.class));
        verifyNoInteractions(publisher);
    }

    @Test void assignToSynchronizedUserPublishesUpdate() {
        UUID id = UUID.randomUUID(); UUID userId = UUID.randomUUID();
        Device device = new Device("Meter", new BigDecimal("4.5"), "Test", null);
        when(users.existsById(userId)).thenReturn(true);
        when(repository.findById(id)).thenReturn(Optional.of(device));
        when(repository.save(any(Device.class))).thenAnswer(inv -> inv.getArgument(0));
        service.assign(id, userId);
        assertEquals(userId, device.getUserId());
        verify(publisher).publishAfterCommit(eq(SyncTopology.DEVICE_UPDATED), any(SyncEvent.class));
    }

    @Test void unassignClearsUserId() {
        UUID id = UUID.randomUUID(); UUID userId = UUID.randomUUID();
        Device device = new Device("Meter", new BigDecimal("4.5"), "Test", userId);
        when(repository.findById(id)).thenReturn(Optional.of(device));
        when(repository.save(any(Device.class))).thenAnswer(inv -> inv.getArgument(0));
        service.unassign(id);
        assertNull(device.getUserId());
    }

    @Test void unassignAllClearsDevices() {
        UUID userId = UUID.randomUUID();
        Device first = new Device("Meter 1", new BigDecimal("1.0"), null, userId);
        Device second = new Device("Meter 2", new BigDecimal("2.0"), null, userId);
        when(repository.findByUserId(userId)).thenReturn(java.util.Arrays.asList(first, second));
        service.unassignAllForUser(userId);
        assertNull(first.getUserId()); assertNull(second.getUserId());
        verify(repository).saveAll(anyList());
    }
}
