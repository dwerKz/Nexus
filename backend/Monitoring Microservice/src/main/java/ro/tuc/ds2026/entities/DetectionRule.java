package ro.tuc.ds2026.entities;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name="detection_rules")
public class DetectionRule {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(nullable=false,length=120) private String name;
 @Column(nullable=false,length=30) private String category;
 @Column(nullable=false) private boolean enabled=true;
 @Column(name="parameters_json",length=4000) private String parametersJson="{}";
 @Column(length=20) private String severity="MEDIUM";
 @Column(name="host_id") private UUID hostId;

 public DetectionRule(){}
 public UUID getId(){return id;} public String getName(){return name;} public void setName(String v){name=v;}
 public String getCategory(){return category;} public void setCategory(String v){category=v;}
 public boolean isEnabled(){return enabled;} public void setEnabled(boolean v){enabled=v;}
 public String getParametersJson(){return parametersJson;} public void setParametersJson(String v){parametersJson=v;}
 public String getSeverity(){return severity;} public void setSeverity(String v){severity=v;}
 public UUID getHostId(){return hostId;} public void setHostId(UUID v){hostId=v;}
}
