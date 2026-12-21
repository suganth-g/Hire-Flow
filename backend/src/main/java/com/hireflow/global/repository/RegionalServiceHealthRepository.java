package com.hireflow.global.repository;

import com.hireflow.global.entity.RegionalServiceHealth;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RegionalServiceHealthRepository extends JpaRepository<RegionalServiceHealth, Long> {
    List<RegionalServiceHealth> findTop50ByOrderByCheckedAtDesc();
    List<RegionalServiceHealth> findTop30ByRegionCodeOrderByCheckedAtDesc(String regionCode);
}
