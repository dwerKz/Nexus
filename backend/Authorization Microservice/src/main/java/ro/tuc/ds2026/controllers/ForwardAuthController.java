package ro.tuc.ds2026.controllers;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import io.jsonwebtoken.Claims;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import ro.tuc.ds2026.services.AuthService;

@RestController
@Tag(name = "Token validation", description = "Endpoint used by Traefik forwardAuth")
public class ForwardAuthController {
    private static final List<String> ADMIN_PREFIXES = List.of("/api/users", "/api/nexus", "/api/support");

    private final AuthService service;

    public ForwardAuthController(AuthService service) {
        this.service = service;
    }

    @Operation(summary = "Validate the bearer token and check the role")
    @RequestMapping(value = "/auth/validate")
    public ResponseEntity<Void> validate(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "X-Forwarded-Uri", required = false) String uri,
            @RequestHeader(value = "X-Forwarded-Method", required = false) String method) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return ResponseEntity.status(401).build();
        }

        UUID userId;
        String role;
        try {
            Claims claims = service.claims(authorization.substring(7));
            userId = UUID.fromString(claims.getSubject());
            role = claims.get("role", String.class);
        } catch (Exception e) {
            return ResponseEntity.status(401).build();
        }

        if (!isAllowed(role, method, uri, userId)) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok()
                .header("X-User-Id", userId.toString())
                .header("X-User-Role", role)
                .build();
    }

    private boolean isAllowed(String role, String method, String uri, UUID userId) {
        if (role == null || method == null || uri == null) {
            return false;
        }

        String path = uri.split("\\?", 2)[0];
        if (matches(path, "/api/users/internal")) {
            return false;
        }

        if (role.equals("ADMIN")) {
            return ADMIN_PREFIXES.stream().anyMatch(prefix -> matches(path, prefix));
        }

        if (role.equals("ANALYST")) {
            return method.equalsIgnoreCase("GET") && matches(path, "/api/nexus");
        }

        if (!role.equals("CLIENT") || !method.equalsIgnoreCase("GET") || !path.equals("/api/support/history")) {
            return false;
        }
        List<String> ids = UriComponentsBuilder.fromUriString(uri).build().getQueryParams().get("userId");
        return ids != null && ids.size() == 1 && ids.get(0).equals(userId.toString());
    }

    private static boolean matches(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
