package ro.tuc.ds2026.messaging;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import ro.tuc.ds2026.entities.User;
import ro.tuc.ds2026.repositories.UserRepository;

@Component
public class UserResync {
    private final UserRepository repository;
    private final SyncPublisher publisher;

    public UserResync(UserRepository repository, SyncPublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void resync() {
        Thread thread = new Thread(() -> {
            for (User user : repository.findAll()) {
                publisher.publish(SyncTopology.USER_CREATED,
                        SyncEvent.user(SyncTopology.USER_CREATED, user.getId(), user.getUsername()));
            }
        }, "user-resync");
        thread.setDaemon(true);
        thread.start();
    }
}
