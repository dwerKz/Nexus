package ro.tuc.ds2026.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.UnauthorizedException;
import ro.tuc.ds2026.entities.MonitoredHost;
import ro.tuc.ds2026.repositories.MonitoredHostRepository;

@Service
public class HostKeyService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PREFIX = "nxk_";

    private final MonitoredHostRepository hosts;

    public HostKeyService(MonitoredHostRepository hosts) {
        this.hosts = hosts;
    }

    @Transactional
    public String issue(UUID hostId) {
        MonitoredHost host = hosts.findById(hostId).orElseThrow(() -> new ResourceNotFoundException("Host not found"));
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String key = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        host.setApiKeyHash(hash(key));
        hosts.save(host);
        return key;
    }

    @Transactional(readOnly = true)
    public void authenticate(UUID hostId, String key) {
        if (hostId == null || key == null || key.isBlank()) {
            throw new UnauthorizedException("A valid host key is required");
        }
        String stored = hosts.findById(hostId).map(MonitoredHost::getApiKeyHash).orElse(null);
        if (stored == null || !MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8),
                hash(key).getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("A valid host key is required");
        }
    }

    static String hash(String key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
