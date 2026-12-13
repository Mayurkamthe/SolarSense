package com.solarsense.controller;

import com.solarsense.dto.TelemetryRequest;
import com.solarsense.entity.SensorData;
import com.solarsense.service.SensorService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class TelemetryController {

    private final SensorService sensorService;
    private final String expectedApiKey;
    private final String defaultDeviceId;

    public TelemetryController(
            SensorService sensorService,
            @Value("${solarsense.device.api-key}") String expectedApiKey,
            @Value("${solarsense.device.id:ESP32_SOLAR_001}") String defaultDeviceId) {
        this.sensorService = sensorService;
        this.expectedApiKey = expectedApiKey;
        this.defaultDeviceId = defaultDeviceId;
    }

    @PostMapping("/telemetry")
    public ResponseEntity<SensorData> receiveTelemetry(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @Valid @RequestBody TelemetryRequest request) {
        validateApiKey(apiKey);
        SensorData saved = sensorService.processTelemetry(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/telemetry/latest")
    public ResponseEntity<Map<String, Object>> getLatestTelemetry() {
        return sensorService.getLatestReading()
                .map(reading -> {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("hasData", true);
                    body.put("deviceOnline", sensorService.isDeviceOnline(reading));
                    body.put("reading", reading);
                    return ResponseEntity.ok(body);
                })
                .orElseGet(() -> {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("hasData", false);
                    body.put("deviceOnline", false);
                    body.put("reading", null);
                    return ResponseEntity.ok(body);
                });
    }

    @GetMapping("/telemetry/history")
    public ResponseEntity<Map<String, Object>> getTelemetryHistory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<SensorData> result = sensorService.getHistory(startDate, endDate, page, size);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", result.getContent());
        body.put("page", result.getNumber());
        body.put("size", result.getSize());
        body.put("totalElements", result.getTotalElements());
        body.put("totalPages", result.getTotalPages());
        return ResponseEntity.ok(body);
    }

    @GetMapping("/device/command")
    public ResponseEntity<Map<String, Object>> getDeviceCommand(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestParam(required = false) String deviceId) {
        validateApiKey(apiKey);
        String resolvedDeviceId = (deviceId == null || deviceId.isBlank()) ? defaultDeviceId : deviceId.trim();
        return ResponseEntity.ok(sensorService.getDeviceCommand(resolvedDeviceId));
    }

    @PostMapping("/device/command/ack")
    public ResponseEntity<Map<String, Object>> acknowledgeDeviceCommand(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestBody(required = false) Map<String, String> payload) {
        validateApiKey(apiKey);
        String deviceId = payload != null && payload.get("deviceId") != null && !payload.get("deviceId").isBlank()
                ? payload.get("deviceId").trim()
                : defaultDeviceId;
        String command = payload != null ? payload.get("command") : "RESET_DUST";
        return ResponseEntity.ok(sensorService.acknowledgeCommand(deviceId, command));
    }

    private void validateApiKey(String providedKey) {
        if (providedKey == null || expectedApiKey == null || expectedApiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid device API key");
        }
        boolean matches = MessageDigest.isEqual(
                providedKey.trim().getBytes(StandardCharsets.UTF_8),
                expectedApiKey.trim().getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid device API key");
        }
    }
}
