package ro.tuc.ds2026.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name="incidents", indexes={
 @Index(name="idx_incident_host_status", columnList="affected_host,status"),
 @Index(name="idx_incident_updated", columnList="updated_at"),
 @Index(name="idx_incident_created", columnList="created_at")
})
public class Incident {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(nullable=false,length=180) private String title;
 @Column(length=4000) private String description;
 @Column(nullable=false,length=50) private String category;
 @Column(nullable=false,length=20) private String severity;
 @Column(name="affected_host",nullable=false) private UUID affectedHost;
 @Column(nullable=false,length=20) private String status="OPEN";
 @Column(name="created_at",nullable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 @ElementCollection(fetch=FetchType.EAGER)
 private java.util.Set<UUID> relatedEvents = new java.util.HashSet<>();

 public Incident(){}
 public UUID getId(){return id;}
 public String getTitle(){return title;} public void setTitle(String v){title=v;}
 public String getDescription(){return description;} public void setDescription(String v){description=v;}
 public String getCategory(){return category;} public void setCategory(String v){category=v;}
 public String getSeverity(){return severity;} public void setSeverity(String v){severity=v;}
 public UUID getAffectedHost(){return affectedHost;} public void setAffectedHost(UUID v){affectedHost=v;}
 public String getStatus(){return status;} public void setStatus(String v){status=v;}
 public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
 public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
 public java.util.Set<UUID> getRelatedEvents(){return relatedEvents;} public void setRelatedEvents(java.util.Set<UUID> v){relatedEvents=v;}
}
