package com.hireflow.global.repository;

import com.hireflow.global.entity.ServiceRegion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ServiceRegionRepository extends JpaRepository<ServiceRegion, Long> {
    Optional<ServiceRegion> findByRegionCode(String regionCode);
    List<ServiceRegion> findAllByOrderByPrimaryDescRegionCodeAsc();
    List<ServiceRegion> findByEnabledTrueOrderByPrimaryDescRegionCodeAsc();
}
