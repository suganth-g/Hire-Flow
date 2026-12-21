package com.hireflow.global.repository;

import com.hireflow.global.entity.SloMeasurement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SloMeasurementRepository extends JpaRepository<SloMeasurement, Long> {
    List<SloMeasurement> findTop30BySloIdOrderByMeasuredAtDesc(Long sloId);
}
