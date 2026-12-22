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
@Table(name="alerts", indexes={@Index(name="idx_alert_host_time", columnList="host_id,created_at"), @Index(name="idx_alert_created", columnList="created_at")})
public class Alert {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="host_id", nullable=false) private UUID hostId;
 @Column(nullable=false, length=30) private String category;
 @Column(nullable=false, length=20) private String severity;
 @Column(nullable=false, length=180) private String title;
 @Column(length=2000) private String description;
 @Column(nullable=false, length=20) private String status="OPEN";
 @Column(name="source_event_id") private UUID sourceEventId;
 @Column(name="created_at", nullable=false) private Instant createdAt;

 public Alert() {}
 public UUID getId(){return id;} public UUID getHostId(){return hostId;} public void setHostId(UUID v){hostId=v;}
 public String getCategory(){return category;} public void setCategory(String v){category=v;}
 public String getSeverity(){return severity;} public void setSeverity(String v){severity=v;}
 public String getTitle(){return title;} public void setTitle(String v){title=v;}
 public String getDescription(){return description;} public void setDescription(String v){description=v;}
 public String getStatus(){return status;} public void setStatus(String v){status=v;}
 public UUID getSourceEventId(){return sourceEventId;} public void setSourceEventId(UUID v){sourceEventId=v;}
 public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
}
