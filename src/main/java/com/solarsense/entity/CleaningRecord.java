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
@Table(name = "cleaning_record")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CleaningRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime cleaningDate;

    @Column(nullable = false)
    private Double dustBefore;

    @Column(nullable = false)
    private Double powerBefore;

    @Column(nullable = false)
    private Double cleaningCost;

    @Column(length = 500)
    private String notes;

    @PrePersist
    public void onPrePersist() {
        if (this.cleaningDate == null) {
            this.cleaningDate = LocalDateTime.now();
        }
    }
}
