package ro.tuc.ds2026.entities;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "monitored_hosts")
public class MonitoredHost {
    @Id
    private UUID id;
    @Column(nullable=false, length=120) private String name;
    @Column(length=255) private String hostname;
    @Column(name="ip_address", length=64) private String ipAddress;
    @Column(length=80) private String environment;
    @Column(name="monitoring_enabled", nullable=false) private boolean monitoringEnabled;
    @Column(length=20) private String status = "UNKNOWN";
    @Column(name="last_seen") private Instant lastSeen;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="api_key_hash", length=64) private String apiKeyHash;

    public MonitoredHost() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public String getEnvironment() { return environment; }
    public void setEnvironment(String environment) { this.environment = environment; }
    public boolean isMonitoringEnabled() { return monitoringEnabled; }
    public void setMonitoringEnabled(boolean monitoringEnabled) { this.monitoringEnabled = monitoringEnabled; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getLastSeen() { return lastSeen; }
    public void setLastSeen(Instant lastSeen) { this.lastSeen = lastSeen; }
    @JsonIgnore
    public String getApiKeyHash() { return apiKeyHash; }
    public void setApiKeyHash(String apiKeyHash) { this.apiKeyHash = apiKeyHash; }
    @JsonProperty("apiKeyConfigured")
    public boolean isApiKeyConfigured() { return apiKeyHash != null; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
