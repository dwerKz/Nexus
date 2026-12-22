package ro.tuc.ds2026.messaging;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationDispatcher {
    private final NotificationPublisher publisher;

    public NotificationDispatcher(NotificationPublisher publisher) {
        this.publisher = publisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void dispatch(NexusNotification notification) {
        publisher.publishNexus(notification);
    }
}
