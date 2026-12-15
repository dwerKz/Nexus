package ro.tuc.ds2026.controllers;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ro.tuc.ds2026.dtos.DeviceResponseDTO;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.services.DeviceService;

@WebMvcTest(DeviceController.class)
class DeviceControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean DeviceService service;

    @Test
    void missingDeviceReturns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.findById(id)).thenThrow(new ResourceNotFoundException("Device not found: " + id));
        mockMvc.perform(get("/device/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void invalidUuidReturns400() throws Exception {
        mockMvc.perform(get("/device/not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    void invalidBodyReturns400() throws Exception {
        String body = "{\"name\":\"\",\"maxConsumption\":-1}";
        mockMvc.perform(post("/device").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.maxConsumption").exists());
    }

    @Test
    void createValidDeviceReturns201() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.create(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new DeviceResponseDTO(id, "Meter", new BigDecimal("4.5"), null, null));
        String body = "{\"name\":\"Meter\",\"maxConsumption\":4.5}";
        mockMvc.perform(post("/device").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }
}
