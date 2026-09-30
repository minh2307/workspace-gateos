package com.smartpark.domain.forecast.controller;

import com.smartpark.domain.forecast.dto.ForecastDto.Response;
import com.smartpark.domain.forecast.model.ForecastEnums.*;
import com.smartpark.domain.forecast.service.ForecastRequestService;
import com.smartpark.security.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import java.time.*;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ForecastController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ForecastControllerTest.MethodSecurityConfig.class)
@ActiveProfiles("test")
class ForecastControllerTest {
    @EnableMethodSecurity
    static class MethodSecurityConfig {}
    @Autowired MockMvc mvc;
    @MockBean ForecastRequestService service;
    @MockBean JwtService jwtService;
    @MockBean JwtAuthenticationFilter jwtAuthenticationFilter;
    @MockBean RateLimitFilter rateLimitFilter;

    private static final String BODY = """
            {"parkId":1,"forecastType":"VISITOR_DAILY","forecastFrom":"2026-07-20","forecastTo":"2026-07-26","historyDays":90}
            """;

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanCreateForecast() throws Exception {
        when(service.create(any())).thenReturn(new Response("FC-1", ForecastType.VISITOR_DAILY, 1L,
                RequestStatus.PENDING, null, null, LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 26),
                List.of(), null, List.of(), null, null, LocalDateTime.now(), null));
        mvc.perform(post("/api/v1/admin/forecasts").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.data.forecastCode").value("FC-1"));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerIsForbidden() throws Exception {
        mvc.perform(post("/api/v1/admin/forecasts").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void employeeIsForbidden() throws Exception {
        mvc.perform(post("/api/v1/admin/forecasts").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }
}
