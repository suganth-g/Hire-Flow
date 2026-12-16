package com.hireflow.privacy.repository;

import com.hireflow.privacy.entity.DataExportRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DataExportRequestRepository extends JpaRepository<DataExportRequest, Long> {
    List<DataExportRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
}
