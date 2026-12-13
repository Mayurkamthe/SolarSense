package com.solarsense.service;

import com.solarsense.dto.TelemetryRequest;
import com.solarsense.entity.CleaningRecord;
import com.solarsense.entity.SensorData;
import com.solarsense.repository.CleaningRecordRepository;
import com.solarsense.repository.SensorDataRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class SensorService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SensorDataRepository sensorDataRepository;
    private final CleaningRecordRepository cleaningRecordRepository;
    private final CleaningDecisionService cleaningDecisionService;

    private final double ratedPower;
    private final double electricityRate;
    private final double defaultCleaningCost;
    private final int onlineThresholdSeconds;
    private final long maxIntervalSeconds;
    private final long autoCleanCooldownSeconds;

    private final AtomicBoolean autoCleanEnabled;
    private final AtomicBoolean resetDustPending = new AtomicBoolean(false);
    private volatile String activeCleaningMode = "MANUAL";
    private volatile LocalDateTime lastCommandQueuedAt;
    private volatile LocalDateTime lastCommandAckAt;
    private volatile LocalDateTime lastAutoCleanAt;

    public SensorService(
            SensorDataRepository sensorDataRepository,
            CleaningRecordRepository cleaningRecordRepository,
            CleaningDecisionService cleaningDecisionService,
            double ratedPower,
            double electricityRate,
            double defaultCleaningCost,
            int onlineThresholdSeconds,
            long maxIntervalSeconds) {
        this(
                sensorDataRepository,
                cleaningRecordRepository,
                cleaningDecisionService,
                ratedPower,
                electricityRate,
                defaultCleaningCost,
                onlineThresholdSeconds,
                maxIntervalSeconds,
                true,
                60
        );
    }

    @Autowired
    public SensorService(
            SensorDataRepository sensorDataRepository,
            CleaningRecordRepository cleaningRecordRepository,
            CleaningDecisionService cleaningDecisionService,
            @Value("${solarsense.panel.rated-power:100.0}") double ratedPower,
            @Value("${solarsense.electricity.rate:8.0}") double electricityRate,
            @Value("${solarsense.cleaning.cost:20.0}") double defaultCleaningCost,
            @Value("${solarsense.device.online-threshold-seconds:30}") int onlineThresholdSeconds,
            @Value("${solarsense.telemetry.max-interval-seconds:60}") long maxIntervalSeconds,
            @Value("${solarsense.autoclean.enabled:true}") boolean autoCleanEnabled,
            @Value("${solarsense.autoclean.cooldown-seconds:60}") long autoCleanCooldownSeconds) {
        this.sensorDataRepository = sensorDataRepository;
        this.cleaningRecordRepository = cleaningRecordRepository;
        this.cleaningDecisionService = cleaningDecisionService;
        this.ratedPower = ratedPower;
        this.electricityRate = electricityRate;
        this.defaultCleaningCost = defaultCleaningCost;
        this.onlineThresholdSeconds = onlineThresholdSeconds;
        this.maxIntervalSeconds = maxIntervalSeconds;
        this.autoCleanEnabled = new AtomicBoolean(autoCleanEnabled);
        this.autoCleanCooldownSeconds = autoCleanCooldownSeconds;
    }

    @Transactional
    public SensorData processTelemetry(TelemetryRequest request) {
        LocalDateTime now = LocalDateTime.now();
        Optional<SensorData> previousOpt = sensorDataRepository.findTopByOrderByTimestampDescIdDesc();
        LocalDateTime previousTimestamp = previousOpt.map(SensorData::getTimestamp).orElse(null);

        SensorData calculated = buildCalculatedSensorData(request, previousTimestamp, now);

        List<SensorData> recentPrevious = sensorDataRepository.findTop10ByOrderByTimestampDescIdDesc();
        CleaningDecisionService.DecisionResult decision =
                cleaningDecisionService.evaluate(calculated, recentPrevious);
        calculated.setRecommendation(decision.recommendation());

        SensorData saved = sensorDataRepository.save(calculated);
        triggerAutoCleanIfNeeded(saved, decision, now);
        return saved;
    }

    private void triggerAutoCleanIfNeeded(
            SensorData saved,
            CleaningDecisionService.DecisionResult decision,
            LocalDateTime now) {
        if (!autoCleanEnabled.get() || !decision.cleaningAppropriate()) {
            return;
        }
        if (resetDustPending.get()) {
            return;
        }
        if (lastAutoCleanAt != null
                && Duration.between(lastAutoCleanAt, now).getSeconds() < autoCleanCooldownSeconds) {
            return;
        }

        CleaningRecord autoRecord = CleaningRecord.builder()
                .cleaningDate(now)
                .dustBefore(round2(saved.getDustPercentage()))
                .powerBefore(round2(saved.getActualPower()))
                .cleaningCost(round2(defaultCleaningCost))
                .notes("Auto-cleaning triggered: water spray & motor wiper (" + decision.recommendation() + ")")
                .build();
        cleaningRecordRepository.save(autoRecord);

        lastAutoCleanAt = now;
        queueResetCommand("AUTO");
    }

    /**
     * Pure calculation method separated for deterministic unit testing.
     */
    public SensorData buildCalculatedSensorData(
            TelemetryRequest request,
            LocalDateTime previousTimestamp,
            LocalDateTime currentTimestamp) {
        double voltage = sanitizeNonNegative(request.getVoltage());
        double current = sanitizeNonNegative(request.getCurrent());
        double temperature = request.getTemperature();
        double irradiance = sanitizeNonNegative(request.getIrradiance());
        double dustPercentage = clamp(request.getDustPercentage(), 0.0, 100.0);
        boolean rainDetected = Boolean.TRUE.equals(request.getRainDetected());

        double actualPower = round2(voltage * current);

        double expectedPower = 0.0;
        if (irradiance > 0.0) {
            double tempFactor = 1.0 - 0.004 * (temperature - 25.0);
            expectedPower = round2(Math.max(0.0, ratedPower * (irradiance / 1000.0) * tempFactor));
        }

        double powerLoss = round2(Math.max(0.0, expectedPower - actualPower));
        double lossPercentage = 0.0;
        if (expectedPower > 0.0) {
            lossPercentage = round2(Math.min(100.0, (powerLoss / expectedPower) * 100.0));
        }

        double intervalHours = calculateValidIntervalHours(previousTimestamp, currentTimestamp);
        double energyLoss = round6((powerLoss * intervalHours) / 1000.0);
        double financialLoss = round4(energyLoss * electricityRate);

        return SensorData.builder()
                .deviceId(request.getDeviceId().trim())
                .voltage(round2(voltage))
                .current(round2(current))
                .temperature(round2(temperature))
                .irradiance(round2(irradiance))
                .dustPercentage(round2(dustPercentage))
                .rainDetected(rainDetected)
                .actualPower(actualPower)
                .expectedPower(expectedPower)
                .powerLoss(powerLoss)
                .lossPercentage(lossPercentage)
                .energyLoss(energyLoss)
                .financialLoss(financialLoss)
                .recommendation("Pending")
                .timestamp(currentTimestamp)
                .build();
    }

    private double calculateValidIntervalHours(LocalDateTime previousTimestamp, LocalDateTime currentTimestamp) {
        if (previousTimestamp == null || currentTimestamp == null) {
            return 0.0;
        }
        long seconds = Duration.between(previousTimestamp, currentTimestamp).getSeconds();
        if (seconds <= 0 || seconds > maxIntervalSeconds) {
            return 0.0;
        }
        return seconds / 3600.0;
    }

    public Optional<SensorData> getLatestReading() {
        return sensorDataRepository.findTopByOrderByTimestampDescIdDesc();
    }

    public boolean isDeviceOnline(SensorData latestReading) {
        if (latestReading == null || latestReading.getTimestamp() == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        long ageSeconds = Duration.between(latestReading.getTimestamp(), now).getSeconds();
        return ageSeconds >= -5 && ageSeconds <= onlineThresholdSeconds;
    }

    public Map<String, Object> getDashboardSummary() {
        Optional<SensorData> latestOpt = getLatestReading();
        SensorData latest = latestOpt.orElse(null);
        List<SensorData> recent5 = sensorDataRepository.findTop5ByOrderByTimestampDescIdDesc();
        List<SensorData> recent10 = sensorDataRepository.findTop10ByOrderByTimestampDescIdDesc();

        CleaningDecisionService.DecisionResult decision = cleaningDecisionService.evaluate(latest, recent10);

        LocalDate today = LocalDate.now();
        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.plusDays(1).atStartOfDay();
        double todayEnergyLoss = round4(safeDouble(sensorDataRepository.sumEnergyLossBetween(startOfDay, endOfDay)));
        double todayFinancialLoss = round2(safeDouble(sensorDataRepository.sumFinancialLossBetween(startOfDay, endOfDay)));

        Optional<CleaningRecord> lastCleaning = cleaningRecordRepository.findTopByOrderByCleaningDateDescIdDesc();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("hasData", latest != null);
        summary.put("deviceOnline", isDeviceOnline(latest));
        summary.put("lastUpdated", latest != null && latest.getTimestamp() != null
                ? latest.getTimestamp().format(DATE_TIME_FORMATTER)
                : null);
        summary.put("latest", latest);
        summary.put("todayEnergyLoss", todayEnergyLoss);
        summary.put("todayFinancialLoss", todayFinancialLoss);
        summary.put("decision", decision);
        summary.put("recentReadings", recent5);
        summary.put("lastCleaningDate", lastCleaning
                .map(c -> c.getCleaningDate().format(DATE_TIME_FORMATTER))
                .orElse("Not yet recorded"));
        summary.put("autoCleanEnabled", autoCleanEnabled.get());
        summary.put("commandStatus", getCommandStatusMap());
        return summary;
    }

    public Map<String, Object> getChartData() {
        List<SensorData> latestDesc = sensorDataRepository.findTop30ByOrderByTimestampDescIdDesc();
        List<SensorData> chronological = new ArrayList<>(latestDesc);
        Collections.reverse(chronological);

        List<String> labels = new ArrayList<>();
        List<Double> expectedPower = new ArrayList<>();
        List<Double> actualPower = new ArrayList<>();

        for (SensorData reading : chronological) {
            labels.add(reading.getTimestamp() != null ? reading.getTimestamp().format(TIME_FORMATTER) : "");
            expectedPower.add(reading.getExpectedPower());
            actualPower.add(reading.getActualPower());
        }

        Map<String, Object> chart = new LinkedHashMap<>();
        chart.put("labels", labels);
        chart.put("expectedPower", expectedPower);
        chart.put("actualPower", actualPower);
        return chart;
    }

    public Page<SensorData> getHistory(LocalDate startDate, LocalDate endDate, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        if (startDate != null && endDate != null) {
            if (endDate.isBefore(startDate)) {
                LocalDate swap = startDate;
                startDate = endDate;
                endDate = swap;
            }
            return sensorDataRepository.findByTimestampBetweenOrderByTimestampDescIdDesc(
                    startDate.atStartOfDay(),
                    endDate.atTime(LocalTime.MAX),
                    pageable
            );
        }
        if (startDate != null) {
            return sensorDataRepository.findByTimestampBetweenOrderByTimestampDescIdDesc(
                    startDate.atStartOfDay(),
                    LocalDateTime.now().plusDays(1),
                    pageable
            );
        }
        if (endDate != null) {
            return sensorDataRepository.findByTimestampBetweenOrderByTimestampDescIdDesc(
                    LocalDateTime.of(2000, 1, 1, 0, 0),
                    endDate.atTime(LocalTime.MAX),
                    pageable
            );
        }
        return sensorDataRepository.findAllByOrderByTimestampDescIdDesc(pageable);
    }

    @Transactional
    public CleaningRecord recordCleaning(Double cleaningCost, String notes) {
        Optional<SensorData> latestOpt = getLatestReading();
        double dustBefore = latestOpt.map(SensorData::getDustPercentage).orElse(0.0);
        double powerBefore = latestOpt.map(SensorData::getActualPower).orElse(0.0);
        double cost = (cleaningCost != null && cleaningCost >= 0.0) ? round2(cleaningCost) : defaultCleaningCost;

        CleaningRecord record = CleaningRecord.builder()
                .cleaningDate(LocalDateTime.now())
                .dustBefore(round2(dustBefore))
                .powerBefore(round2(powerBefore))
                .cleaningCost(cost)
                .notes(notes != null ? notes.trim() : "")
                .build();

        CleaningRecord saved = cleaningRecordRepository.save(record);
        queueResetCommand("MANUAL");
        return saved;
    }

    public List<CleaningRecord> getAllCleaningRecords() {
        return cleaningRecordRepository.findAllByOrderByCleaningDateDescIdDesc();
    }

    public double getDefaultCleaningCost() {
        return defaultCleaningCost;
    }

    public boolean isAutoCleanEnabled() {
        return autoCleanEnabled.get();
    }

    public boolean toggleAutoClean() {
        boolean next = !autoCleanEnabled.get();
        autoCleanEnabled.set(next);
        return next;
    }

    public void queueResetCommand() {
        queueResetCommand("MANUAL");
    }

    public void queueResetCommand(String mode) {
        activeCleaningMode = (mode != null && !mode.isBlank()) ? mode : "MANUAL";
        resetDustPending.set(true);
        lastCommandQueuedAt = LocalDateTime.now();
    }

    public Map<String, Object> getDeviceCommand(String deviceId) {
        boolean pending = resetDustPending.get();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("deviceId", deviceId);
        response.put("command", pending ? "RESET_DUST" : "NONE");
        response.put("pending", pending);
        response.put("mode", pending ? activeCleaningMode : "NONE");
        response.put("waterSpray", pending);
        response.put("wiperMotor", pending);
        response.put("queuedAt", lastCommandQueuedAt != null ? lastCommandQueuedAt.format(DATE_TIME_FORMATTER) : null);
        return response;
    }

    public Map<String, Object> acknowledgeCommand(String deviceId, String command) {
        boolean wasPending = resetDustPending.getAndSet(false);
        lastCommandAckAt = LocalDateTime.now();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("deviceId", deviceId);
        response.put("acknowledgedCommand", command != null && !command.isBlank() ? command : "RESET_DUST");
        response.put("wasPending", wasPending);
        response.put("acknowledgedAt", lastCommandAckAt.format(DATE_TIME_FORMATTER));
        response.put("status", "ACKNOWLEDGED");
        return response;
    }

    public Map<String, Object> getCommandStatusMap() {
        Map<String, Object> status = new LinkedHashMap<>();
        if (resetDustPending.get()) {
            status.put("state", "Active (" + activeCleaningMode + ")");
            status.put("pending", true);
            status.put("detail", "Water spray & motor wiper queued at " +
                    (lastCommandQueuedAt != null ? lastCommandQueuedAt.format(DATE_TIME_FORMATTER) : "-"));
        } else if (lastCommandAckAt != null) {
            status.put("state", "Completed");
            status.put("pending", false);
            status.put("detail", "Water spray & wiper completed at " + lastCommandAckAt.format(DATE_TIME_FORMATTER));
        } else {
            status.put("state", "Standby");
            status.put("pending", false);
            status.put("detail", "No active cleaning cycle");
        }
        return status;
    }

    private double sanitizeNonNegative(Double value) {
        if (value == null || Double.isNaN(value) || Double.isInfinite(value) || value < 0.0) {
            return 0.0;
        }
        return value;
    }

    private double clamp(Double value, double min, double max) {
        if (value == null || Double.isNaN(value) || Double.isInfinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private double safeDouble(Double value) {
        return value == null ? 0.0 : value;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private double round4(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }

    private double round6(double value) {
        return Math.round(value * 1000000.0) / 1000000.0;
    }
}
