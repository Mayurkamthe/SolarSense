package com.solarsense.service;

import com.solarsense.entity.SensorData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CleaningDecisionServiceTest {

    private CleaningDecisionService decisionService;

    @BeforeEach
    void setUp() {
        decisionService = new CleaningDecisionService(
                200.0, 5.0, 10.0, 20.0, 10.0, 3, 250.0, 8.0, 20.0);
    }

    private SensorData reading(double irradiance, boolean rain, double dustPct, double expectedPower, double lossPct) {
        double powerLoss = (expectedPower * lossPct) / 100.0;
        return SensorData.builder()
                .id((long) (Math.random() * 100000))
                .deviceId("ESP32_SOLAR_001")
                .irradiance(irradiance)
                .rainDetected(rain)
                .dustPercentage(dustPct)
                .expectedPower(expectedPower)
                .actualPower(expectedPower - powerLoss)
                .powerLoss(powerLoss)
                .lossPercentage(lossPct)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Test
    void returnsInsufficientSunlightWhenIrradianceBelowMinimum() {
        SensorData current = reading(150.0, false, 25.0, 15.0, 25.0);
        CleaningDecisionService.DecisionResult result = decisionService.evaluate(current, List.of());

        assertEquals("Insufficient sunlight", result.recommendation());
        assertFalse(result.cleaningAppropriate());
    }

    @Test
    void postponesCleaningWhenRainDetected() {
        SensorData current = reading(450.0, true, 25.0, 45.0, 25.0);
        CleaningDecisionService.DecisionResult result = decisionService.evaluate(current, List.of());

        assertEquals("Postpone cleaning", result.recommendation());
        assertFalse(result.cleaningAppropriate());
    }

    @Test
    void returnsNormalConditionBelowFivePercentLoss() {
        SensorData current = reading(850.0, false, 3.0, 82.0, 3.5);
        CleaningDecisionService.DecisionResult result = decisionService.evaluate(current, List.of());

        assertEquals("Normal condition", result.recommendation());
        assertFalse(result.cleaningAppropriate());
    }

    @Test
    void returnsMonitorPanelBetweenFiveAndTenPercentLoss() {
        SensorData current = reading(850.0, false, 8.0, 82.0, 7.5);
        CleaningDecisionService.DecisionResult result = decisionService.evaluate(current, List.of());

        assertEquals("Monitor panel", result.recommendation());
        assertFalse(result.cleaningAppropriate());
    }

    @Test
    void requiresThreeConsecutiveValidReadingsBeforeRecommendingCleaning() {
        SensorData r1 = reading(850.0, false, 16.0, 85.0, 15.0);
        SensorData r2 = reading(850.0, false, 15.0, 85.0, 14.0);

        CleaningDecisionService.DecisionResult onlyTwo = decisionService.evaluate(r1, List.of(r2));
        assertEquals("Monitor panel", onlyTwo.recommendation());
        assertFalse(onlyTwo.cleaningAppropriate());

        SensorData r3 = reading(850.0, false, 14.5, 85.0, 13.0);
        CleaningDecisionService.DecisionResult three = decisionService.evaluate(r1, List.of(r2, r3));
        assertEquals("Cleaning recommended", three.recommendation());
        assertTrue(three.cleaningAppropriate());
    }

    @Test
    void recommendsHighPriorityCleaningAboveTwentyPercentLossWithElevatedDust() {
        SensorData r1 = reading(900.0, false, 28.0, 90.0, 26.0);
        SensorData r2 = reading(900.0, false, 27.0, 90.0, 25.0);
        SensorData r3 = reading(900.0, false, 26.0, 90.0, 24.0);

        CleaningDecisionService.DecisionResult result = decisionService.evaluate(r1, List.of(r2, r3));
        assertEquals("High-priority cleaning", result.recommendation());
        assertTrue(result.cleaningAppropriate());
        assertTrue(result.estimatedFinancialBenefit() > result.cleaningCost());
    }

    @Test
    void recommendsInspectionWhenHighLossWithLowDust() {
        SensorData r1 = reading(900.0, false, 3.0, 90.0, 25.0);
        SensorData r2 = reading(900.0, false, 3.0, 90.0, 24.0);
        SensorData r3 = reading(900.0, false, 3.0, 90.0, 22.0);

        CleaningDecisionService.DecisionResult result = decisionService.evaluate(r1, List.of(r2, r3));
        assertEquals("Inspection required", result.recommendation());
        assertFalse(result.cleaningAppropriate());
    }
}
