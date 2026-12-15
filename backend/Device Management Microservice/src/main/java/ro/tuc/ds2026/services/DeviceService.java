package ro.tuc.ds2026.services;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.tuc.ds2026.dtos.DeviceRequestDTO;
import ro.tuc.ds2026.dtos.DeviceResponseDTO;
import ro.tuc.ds2026.dtos.builder.DeviceBuilder;
import ro.tuc.ds2026.entities.Device;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.messaging.SyncEvent;
import ro.tuc.ds2026.messaging.SyncPublisher;
import ro.tuc.ds2026.messaging.SyncTopology;
import ro.tuc.ds2026.repositories.DeviceRepository;
import ro.tuc.ds2026.repositories.UserRefRepository;

@Service
public class DeviceService {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeviceService.class);
    private final DeviceRepository repository;
    private final UserRefRepository users;
    private final SyncPublisher publisher;

    public DeviceService(DeviceRepository repository, UserRefRepository users, SyncPublisher publisher) {
        this.repository = repository;
        this.users = users;
        this.publisher = publisher;
    }

    public static SyncEvent toEvent(String type, Device device) {
        return SyncEvent.device(type, device.getId(), device.getUserId(), device.getName(), device.getMaxConsumption());
    }

    private void publish(String type, Device device) {
        publisher.publishAfterCommit(type, toEvent(type, device));
    }

    @Transactional(readOnly = true)
    public List<DeviceResponseDTO> findAll() {
        return repository.findAll().stream().map(DeviceBuilder::toDeviceResponseDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DeviceResponseDTO> findByUserId(UUID userId) {
        return repository.findByUserId(userId).stream().map(DeviceBuilder::toDeviceResponseDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public DeviceResponseDTO findById(UUID id) {
        return DeviceBuilder.toDeviceResponseDTO(getOrThrow(id));
    }

    @Transactional
    public DeviceResponseDTO create(DeviceRequestDTO dto) {
        if (dto.getUserId() != null) validateUserExists(dto.getUserId());
        Device device = new Device(dto.getName(), dto.getMaxConsumption(), dto.getDescription(), dto.getUserId());
        Device saved = repository.save(device);
        LOGGER.info("Created device id={}", saved.getId());
        publish(SyncTopology.DEVICE_CREATED, saved);
        return DeviceBuilder.toDeviceResponseDTO(saved);
    }

    @Transactional
    public DeviceResponseDTO update(UUID id, DeviceRequestDTO dto) {
        Device device = getOrThrow(id);
        if (dto.getUserId() != null) validateUserExists(dto.getUserId());
        device.setName(dto.getName());
        device.setMaxConsumption(dto.getMaxConsumption());
        device.setDescription(dto.getDescription());
        device.setUserId(dto.getUserId());
        LOGGER.info("Updated device id={}", id);
        Device saved = repository.save(device);
        publish(SyncTopology.DEVICE_UPDATED, saved);
        return DeviceBuilder.toDeviceResponseDTO(saved);
    }

    @Transactional
    public DeviceResponseDTO assign(UUID id, UUID userId) {
        validateUserExists(userId);
        Device device = getOrThrow(id);
        device.setUserId(userId);
        LOGGER.info("Assigned device id={} to user id={}", id, userId);
        Device saved = repository.save(device);
        publish(SyncTopology.DEVICE_UPDATED, saved);
        return DeviceBuilder.toDeviceResponseDTO(saved);
    }

    @Transactional
    public void unassignAllForUser(UUID userId) {
        List<Device> devices = repository.findByUserId(userId);
        for (Device device : devices) device.setUserId(null);
        repository.saveAll(devices);
        for (Device device : devices) publish(SyncTopology.DEVICE_UPDATED, device);
        LOGGER.info("Removed {} device assignments for user id={}", devices.size(), userId);
    }

    @Transactional
    public DeviceResponseDTO unassign(UUID id) {
        Device device = getOrThrow(id);
        device.setUserId(null);
        Device saved = repository.save(device);
        publish(SyncTopology.DEVICE_UPDATED, saved);
        return DeviceBuilder.toDeviceResponseDTO(saved);
    }

    @Transactional
    public void delete(UUID id) {
        Device device = getOrThrow(id);
        repository.delete(device);
        LOGGER.info("Deleted device id={}", id);
        publish(SyncTopology.DEVICE_DELETED, device);
    }

    private void validateUserExists(UUID userId) {
        if (!users.existsById(userId)) {
            throw new ResourceNotFoundException("User not found: " + userId);
        }
    }

    private Device getOrThrow(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Device not found: " + id));
    }
}
