package com.solarsense.service;

import com.solarsense.dto.TelemetryRequest;
import com.solarsense.entity.CleaningRecord;
import com.solarsense.entity.SensorData;
import com.solarsense.repository.CleaningRecordRepository;
import com.solarsense.repository.SensorDataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SensorServiceTest {

    @Mock
    private SensorDataRepository sensorDataRepository;

    @Mock
    private CleaningRecordRepository cleaningRecordRepository;

    private SensorService sensorService;

    @BeforeEach
    void setUp() {
        CleaningDecisionService decisionService = new CleaningDecisionService(
                200.0, 5.0, 10.0, 20.0, 10.0, 3, 250.0, 8.0, 20.0);
        sensorService = new SensorService(
                sensorDataRepository,
                cleaningRecordRepository,
                decisionService,
                100.0,
                8.0,
                20.0,
                30,
                60
        );
    }

    @Test
    void calculatesPowerAndEnergyLossWithinValidInterval() {
        TelemetryRequest request = TelemetryRequest.builder()
                .deviceId("ESP32_SOLAR_001")
                .voltage(20.0)
                .current(3.0)
                .temperature(35.0)
                .irradiance(800.0)
                .dustPercentage(18.0)
                .rainDetected(false)
                .build();

        LocalDateTime previous = LocalDateTime.of(2026, 12, 13, 12, 0, 0);
        LocalDateTime current = previous.plusSeconds(10);

        SensorData result = sensorService.buildCalculatedSensorData(request, previous, current);

        // Actual = 20 * 3 = 60 W
        // Expected = 100 * (800/1000) * (1 - 0.004*(35-25)) = 80 * 0.96 = 76.8 W
        // Power Loss = 76.8 - 60 = 16.8 W
        // Loss % = (16.8 / 76.8) * 100 = 21.88%
        // Energy Loss = 16.8 * (10 / 3600) / 1000 = 0.00004667 -> 0.000047 kWh
        // Financial Loss = 0.000047 * 8 = 0.000376 -> 0.0004 INR
        assertEquals(60.0, result.getActualPower(), 0.01);
        assertEquals(76.8, result.getExpectedPower(), 0.01);
        assertEquals(16.8, result.getPowerLoss(), 0.01);
        assertEquals(21.88, result.getLossPercentage(), 0.02);
        assertEquals(0.000047, result.getEnergyLoss(), 0.000002);
        assertEquals(0.0004, result.getFinancialLoss(), 0.0001);
    }

    @Test
    void doesNotIntegrateEnergyLossAcrossMissingTelemetryGap() {
        TelemetryRequest request = TelemetryRequest.builder()
                .deviceId("ESP32_SOLAR_001")
                .voltage(20.0)
                .current(2.5)
                .temperature(25.0)
                .irradiance(1000.0)
                .dustPercentage(25.0)
                .rainDetected(false)
                .build();

        LocalDateTime previous = LocalDateTime.of(2026, 12, 13, 10, 0, 0);
        LocalDateTime current = previous.plusMinutes(30); // > 60s max interval

        SensorData result = sensorService.buildCalculatedSensorData(request, previous, current);

        assertEquals(50.0, result.getPowerLoss(), 0.01);
        assertEquals(0.0, result.getEnergyLoss(), 0.000001);
        assertEquals(0.0, result.getFinancialLoss(), 0.0001);
    }

    @Test
    void handlesZeroIrradianceWithoutDivisionByZero() {
        TelemetryRequest request = TelemetryRequest.builder()
                .deviceId("ESP32_SOLAR_001")
                .voltage(18.0)
                .current(0.0)
                .temperature(25.0)
                .irradiance(0.0)
                .dustPercentage(10.0)
                .rainDetected(false)
                .build();

        SensorData result = sensorService.buildCalculatedSensorData(request, null, LocalDateTime.now());

        assertEquals(0.0, result.getExpectedPower(), 0.01);
        assertEquals(0.0, result.getActualPower(), 0.01);
        assertEquals(0.0, result.getPowerLoss(), 0.01);
        assertEquals(0.0, result.getLossPercentage(), 0.01);
    }

    @Test
    void detectsOnlineAndOfflineStatusUsingThirtySecondThreshold() {
        SensorData recent = SensorData.builder().timestamp(LocalDateTime.now().minusSeconds(15)).build();
        SensorData stale = SensorData.builder().timestamp(LocalDateTime.now().minusSeconds(45)).build();

        assertTrue(sensorService.isDeviceOnline(recent));
        assertFalse(sensorService.isDeviceOnline(stale));
        assertFalse(sensorService.isDeviceOnline(null));
    }

    @Test
    void triggersAutoCleanWaterSprayAndWiperOnSustainedLowPowerWithDust() {
        SensorData prev1 = SensorData.builder()
                .id(10L).irradiance(900.0).rainDetected(false).dustPercentage(18.0)
                .expectedPower(90.0).actualPower(72.0).powerLoss(18.0).lossPercentage(20.0)
                .timestamp(LocalDateTime.now().minusSeconds(10)).build();
        SensorData prev2 = SensorData.builder()
                .id(9L).irradiance(900.0).rainDetected(false).dustPercentage(16.0)
                .expectedPower(90.0).actualPower(75.0).powerLoss(15.0).lossPercentage(16.67)
                .timestamp(LocalDateTime.now().minusSeconds(20)).build();

        when(sensorDataRepository.findTopByOrderByTimestampDescIdDesc()).thenReturn(Optional.of(prev1));
        when(sensorDataRepository.findTop10ByOrderByTimestampDescIdDesc()).thenReturn(List.of(prev1, prev2));
        when(sensorDataRepository.save(any(SensorData.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cleaningRecordRepository.save(any(CleaningRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        TelemetryRequest dirtyRequest = TelemetryRequest.builder()
                .deviceId("ESP32_SOLAR_001")
                .voltage(20.0)
                .current(3.2)
                .temperature(25.0)
                .irradiance(900.0)
                .dustPercentage(22.0)
                .rainDetected(false)
                .build();

        sensorService.processTelemetry(dirtyRequest);

        Map<String, Object> cmd = sensorService.getDeviceCommand("ESP32_SOLAR_001");
        assertEquals("RESET_DUST", cmd.get("command"));
        assertEquals(true, cmd.get("pending"));
        assertEquals("AUTO", cmd.get("mode"));
        assertEquals(true, cmd.get("waterSpray"));
        assertEquals(true, cmd.get("wiperMotor"));
        verify(cleaningRecordRepository).save(any(CleaningRecord.class));
    }
}
