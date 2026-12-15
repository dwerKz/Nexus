package ro.tuc.ds2026.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.tuc.ds2026.dtos.DailyConsumptionDTO;
import ro.tuc.ds2026.dtos.DailyConsumptionDTO.HourValue;
import ro.tuc.ds2026.services.ConsumptionService;

@WebMvcTest(ConsumptionController.class)
class ConsumptionControllerTest {
    @Autowired MockMvc mockMvc;
    @MockitoBean ConsumptionService service;

    @Test
    void returnsTheHoursOfTheDay() throws Exception {
        UUID userId = UUID.randomUUID();
        DailyConsumptionDTO dto = new DailyConsumptionDTO("2026-11-10", "UTC", userId, null, new BigDecimal("0.5"),
                List.of(new HourValue(0, "00:00", new BigDecimal("0.5"))));
        when(service.daily(eq(userId), eq(LocalDate.of(2026, 11, 10)), any(), eq(null))).thenReturn(dto);

        mockMvc.perform(get("/monitoring/consumption?userId=" + userId + "&date=2026-11-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hours[0].label").value("00:00"))
                .andExpect(jsonPath("$.totalKwh").value(0.5));
    }

    @Test
    void missingUserIdReturns400() throws Exception {
        mockMvc.perform(get("/monitoring/consumption?date=2026-11-10")).andExpect(status().isBadRequest());
    }

    @Test
    void unknownTimeZoneReturns400() throws Exception {
        mockMvc.perform(get("/monitoring/consumption?userId=" + UUID.randomUUID() + "&tz=Mars/Base"))
                .andExpect(status().isBadRequest());
    }
}
