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
@Table(name="infrastructure_metrics", indexes={
 @Index(name="idx_metric_host_time", columnList="host_id,measured_at"),
 @Index(name="idx_metric_time", columnList="measured_at")
})
public class InfrastructureMetric {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="event_id", nullable=false, unique=true) private UUID eventId;
 @Column(name="host_id", nullable=false) private UUID hostId;
 @Column(name="measured_at", nullable=false) private Instant measuredAt;
 @Column(name="cpu_percent", nullable=false) private double cpuPercent;
 @Column(name="ram_percent", nullable=false) private double ramPercent;
 @Column(name="disk_percent", nullable=false) private double diskPercent;
 @Column(name="network_rx_mbps") private Double networkRxMbps;
 @Column(name="network_tx_mbps") private Double networkTxMbps;
 @Column(name="api_response_ms") private Double apiResponseMs;
 @Column(name="server_available") private Boolean serverAvailable;
 @Column(name="application_available") private Boolean applicationAvailable;
 @Column(nullable=false) private boolean simulated;
 @Column(length=255) private String source;

 public InfrastructureMetric() {}
 public UUID getId(){return id;} public UUID getEventId(){return eventId;} public void setEventId(UUID v){eventId=v;}
 public UUID getHostId(){return hostId;} public void setHostId(UUID v){hostId=v;}
 public Instant getMeasuredAt(){return measuredAt;} public void setMeasuredAt(Instant v){measuredAt=v;}
 public double getCpuPercent(){return cpuPercent;} public void setCpuPercent(double v){cpuPercent=v;}
 public double getRamPercent(){return ramPercent;} public void setRamPercent(double v){ramPercent=v;}
 public double getDiskPercent(){return diskPercent;} public void setDiskPercent(double v){diskPercent=v;}
 public Double getNetworkRxMbps(){return networkRxMbps;} public void setNetworkRxMbps(Double v){networkRxMbps=v;}
 public Double getNetworkTxMbps(){return networkTxMbps;} public void setNetworkTxMbps(Double v){networkTxMbps=v;}
 public Double getApiResponseMs(){return apiResponseMs;} public void setApiResponseMs(Double v){apiResponseMs=v;}
 public Boolean getServerAvailable(){return serverAvailable;} public void setServerAvailable(Boolean v){serverAvailable=v;}
 public Boolean getApplicationAvailable(){return applicationAvailable;} public void setApplicationAvailable(Boolean v){applicationAvailable=v;}
 public boolean isSimulated(){return simulated;} public void setSimulated(boolean v){simulated=v;}
 public String getSource(){return source;} public void setSource(String v){source=v;}
}
