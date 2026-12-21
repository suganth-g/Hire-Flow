package com.hireflow.global.repository;

import com.hireflow.global.entity.CapacityMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CapacityMetricRepository extends JpaRepository<CapacityMetric, Long> {
    List<CapacityMetric> findTop60ByOrderByRecordedAtDesc();
    List<CapacityMetric> findTop60ByRegionCodeOrderByRecordedAtDesc(String regionCode);
}
