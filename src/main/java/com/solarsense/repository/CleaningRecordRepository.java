package com.solarsense.repository;

import com.solarsense.entity.CleaningRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CleaningRecordRepository extends JpaRepository<CleaningRecord, Long> {

    List<CleaningRecord> findAllByOrderByCleaningDateDescIdDesc();

    Optional<CleaningRecord> findTopByOrderByCleaningDateDescIdDesc();
}
