package ro.tuc.ds2026.controllers;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ro.tuc.ds2026.dtos.UserResponseDTO;
import ro.tuc.ds2026.entities.Role;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.services.UserService;
import ro.tuc.ds2026.repositories.UserRepository;

@WebMvcTest(UserController.class)
class UserControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean UserService service;
    @MockitoBean UserRepository repository;

    @Test
    void missingUserReturns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.findById(id)).thenThrow(new ResourceNotFoundException("User not found: " + id));
        mockMvc.perform(get("/user/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void invalidUuidReturns400() throws Exception {
        mockMvc.perform(get("/user/not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    void invalidBodyReturns400() throws Exception {
        String body = "{\"username\":\"\",\"email\":\"not-an-email\",\"role\":null}";
        mockMvc.perform(post("/user").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.username").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.role").exists());
    }

    @Test
    void createValidUserReturns201() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.create(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new UserResponseDTO(id, "client01", "client01@example.com", Role.CLIENT));
        String body = "{\"username\":\"client01\",\"password\":\"password123\",\"email\":\"client01@example.com\",\"role\":\"CLIENT\"}";
        mockMvc.perform(post("/user").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }
}
