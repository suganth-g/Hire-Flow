package com.hireflow.platform.repository;

import com.hireflow.platform.entity.ReleaseRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReleaseRecordRepository extends JpaRepository<ReleaseRecord, Long> {
    List<ReleaseRecord> findAllByOrderByDeployedAtDesc();
}
