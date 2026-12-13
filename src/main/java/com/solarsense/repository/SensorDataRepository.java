package com.solarsense.repository;

import com.solarsense.entity.SensorData;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SensorDataRepository extends JpaRepository<SensorData, Long> {

    Optional<SensorData> findTopByOrderByTimestampDescIdDesc();

    List<SensorData> findTop5ByOrderByTimestampDescIdDesc();

    List<SensorData> findTop10ByOrderByTimestampDescIdDesc();

    List<SensorData> findTop30ByOrderByTimestampDescIdDesc();

    Page<SensorData> findAllByOrderByTimestampDescIdDesc(Pageable pageable);

    Page<SensorData> findByTimestampBetweenOrderByTimestampDescIdDesc(
            LocalDateTime start, LocalDateTime end, Pageable pageable);

    @Query("SELECT COALESCE(SUM(s.energyLoss), 0.0) FROM SensorData s WHERE s.timestamp >= :start AND s.timestamp < :end")
    Double sumEnergyLossBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(s.financialLoss), 0.0) FROM SensorData s WHERE s.timestamp >= :start AND s.timestamp < :end")
    Double sumFinancialLossBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
