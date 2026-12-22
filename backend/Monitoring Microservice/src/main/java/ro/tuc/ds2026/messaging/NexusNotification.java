package ro.tuc.ds2026.messaging;

import java.time.Instant;
import java.util.UUID;

public record NexusNotification(String type, UUID hostId, Instant timestamp, Object payload) {
 public NexusNotification(String type, UUID hostId, Object payload) {
  this(type, hostId, Instant.now(), payload);
 }
}
