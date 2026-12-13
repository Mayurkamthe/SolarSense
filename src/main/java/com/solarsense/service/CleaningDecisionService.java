package com.solarsense.service;

import com.solarsense.entity.SensorData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Rule-based intelligent decision engine for solar PV cleaning recommendations.
 * Evaluates irradiance, rainfall, power loss percentage, dust accumulation,
 * reading persistence, and cost-benefit recovery without external ML/AI APIs.
 */
@Service
public class CleaningDecisionService {

    private final double minIrradiance;
    private final double monitorLossThreshold;
    private final double recommendLossThreshold;
    private final double highPriorityLossThreshold;
    private final double elevatedDustThreshold;
    private final int minConsecutiveReadings;
    private final double recoveryHorizonHours;
    private final double electricityRate;
    private final double cleaningCost;

    public CleaningDecisionService(
            @Value("${solarsense.irradiance.min:200.0}") double minIrradiance,
            @Value("${solarsense.decision.monitor-loss-threshold:5.0}") double monitorLossThreshold,
            @Value("${solarsense.decision.recommend-loss-threshold:10.0}") double recommendLossThreshold,
            @Value("${solarsense.decision.high-priority-loss-threshold:20.0}") double highPriorityLossThreshold,
            @Value("${solarsense.decision.elevated-dust-threshold:10.0}") double elevatedDustThreshold,
            @Value("${solarsense.decision.min-consecutive-readings:3}") int minConsecutiveReadings,
            @Value("${solarsense.decision.recovery-horizon-hours:250.0}") double recoveryHorizonHours,
            @Value("${solarsense.electricity.rate:8.0}") double electricityRate,
            @Value("${solarsense.cleaning.cost:20.0}") double cleaningCost) {
        this.minIrradiance = minIrradiance;
        this.monitorLossThreshold = monitorLossThreshold;
        this.recommendLossThreshold = recommendLossThreshold;
        this.highPriorityLossThreshold = highPriorityLossThreshold;
        this.elevatedDustThreshold = elevatedDustThreshold;
        this.minConsecutiveReadings = minConsecutiveReadings;
        this.recoveryHorizonHours = recoveryHorizonHours;
        this.electricityRate = electricityRate;
        this.cleaningCost = cleaningCost;
    }

    public DecisionResult evaluate(SensorData currentReading, List<SensorData> previousReadingsDesc) {
        if (currentReading == null) {
            return new DecisionResult(
                    "No Data",
                    "Awaiting telemetry",
                    "No sensor readings have been received from the ESP32 device yet.",
                    0.0,
                    0.0,
                    round2(cleaningCost),
                    false,
                    0
            );
        }

        double irradiance = safeValue(currentReading.getIrradiance());
        boolean rainDetected = Boolean.TRUE.equals(currentReading.getRainDetected());
        double lossPct = safeValue(currentReading.getLossPercentage());
        double dustPct = safeValue(currentReading.getDustPercentage());
        double powerLoss = Math.max(0.0, safeValue(currentReading.getPowerLoss()));

        double recoverableEnergyKwh = round3((powerLoss * recoveryHorizonHours) / 1000.0);
        double estimatedFinancialBenefit = round2(recoverableEnergyKwh * electricityRate);

        if (irradiance < minIrradiance) {
            return new DecisionResult(
                    "Low Sunlight",
                    "Insufficient sunlight",
                    String.format(Locale.US,
                            "Irradiance is %.1f W/m² (below %.0f W/m² threshold); cleaning evaluation paused.",
                            irradiance, minIrradiance),
                    0.0,
                    0.0,
                    round2(cleaningCost),
                    false,
                    0
            );
        }

        if (rainDetected) {
            return new DecisionResult(
                    "Rainfall",
                    "Postpone cleaning",
                    "Rainfall detected; natural washing is active so manual cleaning should be postponed.",
                    recoverableEnergyKwh,
                    estimatedFinancialBenefit,
                    round2(cleaningCost),
                    false,
                    0
            );
        }

        List<SensorData> combinedDesc = combineLatestFirst(currentReading, previousReadingsDesc);
        int consecutiveValid = countConsecutiveValidReadings(combinedDesc);

        if (lossPct < monitorLossThreshold) {
            return new DecisionResult(
                    "Normal",
                    "Normal condition",
                    String.format(Locale.US,
                            "Power loss is %.1f%% (below %.0f%% threshold); panel is operating normally.",
                            lossPct, monitorLossThreshold),
                    recoverableEnergyKwh,
                    estimatedFinancialBenefit,
                    round2(cleaningCost),
                    false,
                    consecutiveValid
            );
        }

        if (lossPct <= recommendLossThreshold) {
            return new DecisionResult(
                    "Moderate Loss",
                    "Monitor panel",
                    String.format(Locale.US,
                            "Power loss is %.1f%% (dust %.1f%%); continue monitoring before scheduling cleaning.",
                            lossPct, dustPct),
                    recoverableEnergyKwh,
                    estimatedFinancialBenefit,
                    round2(cleaningCost),
                    false,
                    consecutiveValid
            );
        }

        int consecutiveElevatedLoss = countConsecutiveValidElevatedLossReadings(combinedDesc);
        if (consecutiveElevatedLoss < minConsecutiveReadings) {
            return new DecisionResult(
                    "Evaluating Loss",
                    "Monitor panel",
                    String.format(Locale.US,
                            "Power loss of %.1f%% detected (%d/%d consecutive valid readings required before recommending action).",
                            lossPct, consecutiveElevatedLoss, minConsecutiveReadings),
                    recoverableEnergyKwh,
                    estimatedFinancialBenefit,
                    round2(cleaningCost),
                    false,
                    consecutiveElevatedLoss
            );
        }

        if (dustPct < elevatedDustThreshold) {
            return new DecisionResult(
                    "Abnormal Loss",
                    "Inspection required",
                    String.format(Locale.US,
                            "Sustained %.1f%% power loss despite low dust (%.1f%%); inspect wiring, shading, or panel health.",
                            lossPct, dustPct),
                    recoverableEnergyKwh,
                    estimatedFinancialBenefit,
                    round2(cleaningCost),
                    false,
                    consecutiveElevatedLoss
            );
        }

        if (estimatedFinancialBenefit < cleaningCost) {
            return new DecisionResult(
                    "Dust Accumulation",
                    "Monitor panel",
                    String.format(Locale.US,
                            "Sustained %.1f%% loss with %.1f%% dust, but estimated recovery (₹%.2f) is below ₹%.2f cleaning cost.",
                            lossPct, dustPct, estimatedFinancialBenefit, cleaningCost),
                    recoverableEnergyKwh,
                    estimatedFinancialBenefit,
                    round2(cleaningCost),
                    false,
                    consecutiveElevatedLoss
            );
        }

        if (lossPct > highPriorityLossThreshold) {
            return new DecisionResult(
                    "Heavy Dust Accumulation",
                    "High-priority cleaning",
                    String.format(Locale.US,
                            "Sustained %.1f%% power loss with %.1f%% dust. Estimated recovery ₹%.2f exceeds ₹%.2f cleaning cost.",
                            lossPct, dustPct, estimatedFinancialBenefit, cleaningCost),
                    recoverableEnergyKwh,
                    estimatedFinancialBenefit,
                    round2(cleaningCost),
                    true,
                    consecutiveElevatedLoss
            );
        }

        return new DecisionResult(
                "Dust Accumulation",
                "Cleaning recommended",
                String.format(Locale.US,
                        "Sustained %.1f%% power loss with %.1f%% dust. Estimated recovery ₹%.2f exceeds ₹%.2f cleaning cost.",
                        lossPct, dustPct, estimatedFinancialBenefit, cleaningCost),
                recoverableEnergyKwh,
                estimatedFinancialBenefit,
                round2(cleaningCost),
                true,
                consecutiveElevatedLoss
        );
    }

    private List<SensorData> combineLatestFirst(SensorData currentReading, List<SensorData> previousReadingsDesc) {
        List<SensorData> combined = new ArrayList<>();
        combined.add(currentReading);
        if (previousReadingsDesc != null) {
            for (SensorData item : previousReadingsDesc) {
                if (item != null && !item.equals(currentReading)
                        && (currentReading.getId() == null || !currentReading.getId().equals(item.getId()))) {
                    combined.add(item);
                }
            }
        }
        return combined;
    }

    private int countConsecutiveValidReadings(List<SensorData> orderedDesc) {
        int count = 0;
        for (SensorData reading : orderedDesc) {
            if (!isValidForEvaluation(reading)) {
                break;
            }
            count++;
        }
        return count;
    }

    private int countConsecutiveValidElevatedLossReadings(List<SensorData> orderedDesc) {
        int count = 0;
        for (SensorData reading : orderedDesc) {
            if (!isValidForEvaluation(reading)) {
                break;
            }
            if (safeValue(reading.getLossPercentage()) <= recommendLossThreshold) {
                break;
            }
            count++;
        }
        return count;
    }

    private boolean isValidForEvaluation(SensorData reading) {
        if (reading == null) {
            return false;
        }
        return safeValue(reading.getIrradiance()) >= minIrradiance
                && !Boolean.TRUE.equals(reading.getRainDetected());
    }

    private double safeValue(Double value) {
        return value == null || Double.isNaN(value) || Double.isInfinite(value) ? 0.0 : value;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    public record DecisionResult(
            String condition,
            String recommendation,
            String reason,
            double recoverableEnergyKwh,
            double estimatedFinancialBenefit,
            double cleaningCost,
            boolean cleaningAppropriate,
            int consecutiveValidReadings
    ) {
    }
}
