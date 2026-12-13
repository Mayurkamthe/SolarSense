package com.solarsense.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "sensor_data")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SensorData {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String deviceId;

    @Column(nullable = false)
    private Double voltage;

    @Column(nullable = false)
    private Double current;

    @Column(nullable = false)
    private Double temperature;

    @Column(nullable = false)
    private Double irradiance;

    @Column(nullable = false)
    private Double dustPercentage;

    @Column(nullable = false)
    private Boolean rainDetected;

    @Column(nullable = false)
    private Double actualPower;

    @Column(nullable = false)
    private Double expectedPower;

    @Column(nullable = false)
    private Double powerLoss;

    @Column(nullable = false)
    private Double lossPercentage;

    @Column(nullable = false)
    private Double energyLoss;

    @Column(nullable = false)
    private Double financialLoss;

    @Column(nullable = false, length = 120)
    private String recommendation;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    @PrePersist
    public void onPrePersist() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
    }
}
