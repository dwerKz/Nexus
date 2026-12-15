package ro.tuc.ds2026.entities;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "known_users")
public class UserRef {
    @Id
    private UUID id;

    public UserRef() { }

    public UserRef(UUID id) {
        this.id = id;
    }

    public UUID getId() { return id; }

    public void setId(UUID id) { this.id = id; }
}
