package com.solarsense.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TelemetryRequest {

    @NotBlank(message = "deviceId is required")
    private String deviceId;

    @NotNull(message = "voltage is required")
    @DecimalMin(value = "0.0", message = "voltage must be >= 0")
    @DecimalMax(value = "100.0", message = "voltage must be <= 100")
    private Double voltage;

    @NotNull(message = "current is required")
    @DecimalMin(value = "0.0", message = "current must be >= 0")
    @DecimalMax(value = "50.0", message = "current must be <= 50")
    private Double current;

    @NotNull(message = "temperature is required")
    @DecimalMin(value = "-20.0", message = "temperature must be >= -20")
    @DecimalMax(value = "120.0", message = "temperature must be <= 120")
    private Double temperature;

    @NotNull(message = "irradiance is required")
    @DecimalMin(value = "0.0", message = "irradiance must be >= 0")
    @DecimalMax(value = "1500.0", message = "irradiance must be <= 1500")
    private Double irradiance;

    @NotNull(message = "dustPercentage is required")
    @DecimalMin(value = "0.0", message = "dustPercentage must be >= 0")
    @DecimalMax(value = "100.0", message = "dustPercentage must be <= 100")
    private Double dustPercentage;

    @NotNull(message = "rainDetected is required")
    private Boolean rainDetected;
}
