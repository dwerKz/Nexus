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
@Table(name="incident_history", indexes=@Index(name="idx_incident_history_incident_time", columnList="incident_id,changed_at"))
public class IncidentHistory {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="incident_id",nullable=false) private UUID incidentId;
 @Column(nullable=false,length=20) private String status;
 @Column(length=1000) private String note;
 @Column(name="changed_at",nullable=false) private Instant changedAt;

 public IncidentHistory() {}
 public IncidentHistory(UUID incidentId,String status,String note,Instant changedAt){
  this.incidentId=incidentId; this.status=status; this.note=note; this.changedAt=changedAt;
 }
 public UUID getId(){return id;} public UUID getIncidentId(){return incidentId;}
 public String getStatus(){return status;} public String getNote(){return note;}
 public Instant getChangedAt(){return changedAt;}
}
