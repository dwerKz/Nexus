package ro.tuc.ds2026.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name="security_events", indexes={
 @Index(name="idx_security_host_time", columnList="host_id,occurred_at"),
 @Index(name="idx_security_type_time", columnList="event_type,occurred_at")
})
public class SecurityEvent {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="event_id", nullable=false, unique=true) private UUID eventId;
 @Column(name="host_id", nullable=false) private UUID hostId;
 @Column(name="event_type", nullable=false, length=100) private String eventType;
 @Column(name="occurred_at", nullable=false) private Instant occurredAt;
 @Column(length=120) private String username;
 @Column(name="source_ip", length=64) private String sourceIp;
 @Column(length=40) private String outcome;
 @Column(length=2000) private String details;
 @Column(nullable=false) private boolean simulated;
 @Column(length=255) private String source;

 public SecurityEvent() {}
 public UUID getId(){return id;} public UUID getEventId(){return eventId;} public void setEventId(UUID v){eventId=v;}
 public UUID getHostId(){return hostId;} public void setHostId(UUID v){hostId=v;}
 public String getEventType(){return eventType;} public void setEventType(String v){eventType=v;}
 public Instant getOccurredAt(){return occurredAt;} public void setOccurredAt(Instant v){occurredAt=v;}
 public String getUsername(){return username;} public void setUsername(String v){username=v;}
 public String getSourceIp(){return sourceIp;} public void setSourceIp(String v){sourceIp=v;}
 public String getOutcome(){return outcome;} public void setOutcome(String v){outcome=v;}
 public String getDetails(){return details;} public void setDetails(String v){details=v;}
 public boolean isSimulated(){return simulated;} public void setSimulated(boolean v){simulated=v;}
 public String getSource(){return source;} public void setSource(String v){source=v;}
}
