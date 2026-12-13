package com.solarsense.controller;

import com.solarsense.entity.CleaningRecord;
import com.solarsense.entity.SensorData;
import com.solarsense.service.CleaningDecisionService;
import com.solarsense.service.SensorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({DashboardController.class, CleaningController.class})
class DashboardAndCleaningControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SensorService sensorService;

    private Map<String, Object> emptySummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("hasData", false);
        summary.put("deviceOnline", false);
        summary.put("lastUpdated", null);
        summary.put("latest", null);
        summary.put("todayEnergyLoss", 0.0);
        summary.put("todayFinancialLoss", 0.0);
        summary.put("decision", new CleaningDecisionService.DecisionResult(
                "No Data", "Awaiting telemetry", "No readings yet.", 0.0, 0.0, 20.0, false, 0));
        summary.put("recentReadings", List.of());
        summary.put("lastCleaningDate", "Not yet recorded");
        summary.put("autoCleanEnabled", true);
        summary.put("commandStatus", Map.of("state", "Standby", "pending", false, "detail", "No active cleaning cycle"));
        return summary;
    }

    private Map<String, Object> populatedSummary() {
        SensorData latest = SensorData.builder()
                .id(1L)
                .deviceId("ESP32_SOLAR_001")
                .voltage(21.5)
                .current(3.2)
                .temperature(40.0)
                .irradiance(850.0)
                .dustPercentage(16.0)
                .rainDetected(false)
                .actualPower(68.8)
                .expectedPower(79.9)
                .powerLoss(11.1)
                .lossPercentage(13.89)
                .energyLoss(0.000031)
                .financialLoss(0.0002)
                .recommendation("Cleaning recommended")
                .timestamp(LocalDateTime.now())
                .build();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("hasData", true);
        summary.put("deviceOnline", true);
        summary.put("lastUpdated", "2026-12-13 13:00:00");
        summary.put("latest", latest);
        summary.put("todayEnergyLoss", 0.0125);
        summary.put("todayFinancialLoss", 0.10);
        summary.put("decision", new CleaningDecisionService.DecisionResult(
                "Dust Accumulation", "Cleaning recommended", "Sustained loss.", 2.78, 22.24, 20.0, true, 3));
        summary.put("recentReadings", List.of(latest));
        summary.put("lastCleaningDate", "2026-12-12 09:30:00");
        summary.put("autoCleanEnabled", true);
        summary.put("commandStatus", Map.of("state", "Standby", "pending", false, "detail", "No active cleaning cycle"));
        return summary;
    }

    @Test
    void rendersDashboardEmptyAndPopulated() throws Exception {
        when(sensorService.getDefaultCleaningCost()).thenReturn(20.0);
        when(sensorService.getDashboardSummary()).thenReturn(emptySummary());
        mockMvc.perform(get("/")).andExpect(status().isOk());

        when(sensorService.getDashboardSummary()).thenReturn(populatedSummary());
        mockMvc.perform(get("/dashboard")).andExpect(status().isOk());
    }

    @Test
    void rendersHistoryPage() throws Exception {
        when(sensorService.getDashboardSummary()).thenReturn(emptySummary());
        when(sensorService.getHistory(any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/history")).andExpect(status().isOk());
    }

    @Test
    void rendersCleaningPageAndRecordsCleaning() throws Exception {
        when(sensorService.getDashboardSummary()).thenReturn(populatedSummary());
        when(sensorService.getAllCleaningRecords()).thenReturn(List.of());
        when(sensorService.getDefaultCleaningCost()).thenReturn(20.0);

        mockMvc.perform(get("/cleaning")).andExpect(status().isOk());

        CleaningRecord saved = CleaningRecord.builder()
                .id(1L)
                .cleaningDate(LocalDateTime.now())
                .dustBefore(16.0)
                .powerBefore(68.8)
                .cleaningCost(20.0)
                .notes("Wiped panel")
                .build();
        when(sensorService.recordCleaning(any(), any())).thenReturn(saved);
        when(sensorService.getCommandStatusMap()).thenReturn(Map.of("state", "Pending", "detail", "RESET_DUST queued"));

        mockMvc.perform(post("/cleaning/complete")
                        .param("cleaningCost", "20.0")
                        .param("notes", "Wiped panel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cleaning"));

        mockMvc.perform(post("/cleaning/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cleaningCost\": 20.0, \"notes\": \"API wipe\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.record.cleaningCost").value(20.0));

        when(sensorService.toggleAutoClean()).thenReturn(false);
        mockMvc.perform(post("/cleaning/auto-clean/toggle"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cleaning"));
    }
}
