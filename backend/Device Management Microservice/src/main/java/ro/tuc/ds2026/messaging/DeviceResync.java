package ro.tuc.ds2026.messaging;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import ro.tuc.ds2026.entities.Device;
import ro.tuc.ds2026.repositories.DeviceRepository;
import ro.tuc.ds2026.services.DeviceService;

@Component
public class DeviceResync {
    private final DeviceRepository repository;
    private final SyncPublisher publisher;

    public DeviceResync(DeviceRepository repository, SyncPublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void resync() {
        Thread thread = new Thread(() -> {
            for (Device device : repository.findAll()) {
                publisher.publish(SyncTopology.DEVICE_CREATED, DeviceService.toEvent(SyncTopology.DEVICE_CREATED, device));
            }
        }, "device-resync");
        thread.setDaemon(true);
        thread.start();
    }
}
