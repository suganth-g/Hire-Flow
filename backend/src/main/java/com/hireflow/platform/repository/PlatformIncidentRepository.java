package com.hireflow.platform.repository;

import com.hireflow.platform.entity.PlatformIncident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlatformIncidentRepository extends JpaRepository<PlatformIncident, Long> {
    List<PlatformIncident> findAllByOrderByCreatedAtDesc();
    long countByStatusNotIn(List<String> closedStatuses);
}
