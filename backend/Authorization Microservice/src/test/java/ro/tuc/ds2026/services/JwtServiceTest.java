package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import ro.tuc.ds2026.entities.Credential;
import ro.tuc.ds2026.entities.Role;

class JwtServiceTest {

    @Test
    void tokenContainsClaims() {
        JwtService service = new JwtService("test-secret-that-is-at-least-32-characters-long", 3600000);
        UUID id = UUID.randomUUID();
        Credential credential = new Credential(id, "client01", "hash", Role.CLIENT);

        Claims claims = service.parse(service.generate(credential));

        assertEquals(id.toString(), claims.getSubject());
        assertEquals("client01", claims.get("username", String.class));
        assertEquals("CLIENT", claims.get("role", String.class));
    }
}
