package com.solarsense.controller;

import com.solarsense.entity.SensorData;
import com.solarsense.service.SensorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TelemetryController.class)
@TestPropertySource(properties = {
        "solarsense.device.api-key=test-secret-key",
        "solarsense.device.id=ESP32_SOLAR_001"
})
class TelemetryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SensorService sensorService;

    @Test
    void rejectsTelemetryWithoutValidApiKey() throws Exception {
        String payload = """
                {
                  "deviceId": "ESP32_SOLAR_001",
                  "voltage": 21.5,
                  "current": 3.2,
                  "temperature": 42.5,
                  "irradiance": 850,
                  "dustPercentage": 15.5,
                  "rainDetected": false
                }
                """;

        mockMvc.perform(post("/api/telemetry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsValidTelemetryWithApiKey() throws Exception {
        SensorData saved = SensorData.builder()
                .id(1L)
                .deviceId("ESP32_SOLAR_001")
                .voltage(21.5)
                .current(3.2)
                .temperature(42.5)
                .irradiance(850.0)
                .dustPercentage(15.5)
                .rainDetected(false)
                .actualPower(68.8)
                .expectedPower(79.05)
                .powerLoss(10.25)
                .lossPercentage(12.97)
                .energyLoss(0.0)
                .financialLoss(0.0)
                .recommendation("Monitor panel")
                .timestamp(LocalDateTime.now())
                .build();

        when(sensorService.processTelemetry(any())).thenReturn(saved);

        String payload = """
                {
                  "deviceId": "ESP32_SOLAR_001",
                  "voltage": 21.5,
                  "current": 3.2,
                  "temperature": 42.5,
                  "irradiance": 850,
                  "dustPercentage": 15.5,
                  "rainDetected": false
                }
                """;

        mockMvc.perform(post("/api/telemetry")
                        .header("X-API-Key", "test-secret-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deviceId").value("ESP32_SOLAR_001"))
                .andExpect(jsonPath("$.actualPower").value(68.8));
    }

    @Test
    void rejectsInvalidTelemetryPayload() throws Exception {
        String invalidPayload = """
                {
                  "deviceId": "",
                  "voltage": -5,
                  "current": 3.2,
                  "temperature": 42.5,
                  "irradiance": 850,
                  "dustPercentage": 15.5,
                  "rainDetected": false
                }
                """;

        mockMvc.perform(post("/api/telemetry")
                        .header("X-API-Key", "test-secret-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void returnsDeviceCommandWhenAuthenticated() throws Exception {
        when(sensorService.getDeviceCommand("ESP32_SOLAR_001"))
                .thenReturn(Map.of("deviceId", "ESP32_SOLAR_001", "command", "RESET_DUST", "pending", true));

        mockMvc.perform(get("/api/device/command")
                        .header("X-API-Key", "test-secret-key")
                        .param("deviceId", "ESP32_SOLAR_001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.command").value("RESET_DUST"))
                .andExpect(jsonPath("$.pending").value(true));
    }
}
