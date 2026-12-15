package ro.tuc.ds2026.controllers;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.Operation;
import ro.tuc.ds2026.dtos.DeviceRequestDTO;
import ro.tuc.ds2026.dtos.DeviceResponseDTO;
import ro.tuc.ds2026.services.DeviceService;

@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid input or path parameter"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT (gateway)"),
        @ApiResponse(responseCode = "403", description = "Role not allowed (gateway)"),
        @ApiResponse(responseCode = "404", description = "Device or user not found")
})
@RestController
@Tag(name = "Devices", description = "Operations for smart energy devices")
@RequestMapping(value = "/device")
public class DeviceController {
    private final DeviceService service;

    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @Operation(summary = "Get devices, optionally filtered by user ID")
    @GetMapping
    public List<DeviceResponseDTO> findAll(@RequestParam(name = "userId", required = false) UUID userId) {
        return userId == null ? service.findAll() : service.findByUserId(userId);
    }

    @Operation(summary = "Get a device by ID")
    @GetMapping("/{id}")
    public DeviceResponseDTO findById(@PathVariable("id") UUID id) {
        return service.findById(id);
    }

    @Operation(summary = "Create a device")
    @PostMapping
    public ResponseEntity<DeviceResponseDTO> create(@Valid @RequestBody DeviceRequestDTO dto) {
        DeviceResponseDTO device = service.create(dto);
        return ResponseEntity.created(URI.create("/api/devices/" + device.getId())).body(device);
    }

    @Operation(summary = "Update a device")
    @PutMapping("/{id}")
    public DeviceResponseDTO update(@PathVariable("id") UUID id, @Valid @RequestBody DeviceRequestDTO dto) {
        return service.update(id, dto);
    }

    @Operation(summary = "Assign a device to a user")
    @PutMapping("/{id}/assign/{userId}")
    public DeviceResponseDTO assign(@PathVariable("id") UUID id, @PathVariable("userId") UUID userId) {
        return service.assign(id, userId);
    }

    @Operation(summary = "Remove a device assignment")
    @DeleteMapping("/{id}/assignment")
    public DeviceResponseDTO unassign(@PathVariable("id") UUID id) {
        return service.unassign(id);
    }

    @Operation(hidden = true)
    @DeleteMapping("/assignment/user/{userId}")
    public ResponseEntity<Void> unassignAllForUser(@PathVariable("userId") UUID userId) {
        service.unassignAllForUser(userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Delete a device")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
