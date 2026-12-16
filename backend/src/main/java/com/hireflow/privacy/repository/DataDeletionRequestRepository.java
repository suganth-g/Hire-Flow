package com.hireflow.privacy.repository;

import com.hireflow.privacy.entity.DataDeletionRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DataDeletionRequestRepository extends JpaRepository<DataDeletionRequest, Long> {
    List<DataDeletionRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<DataDeletionRequest> findAllByOrderByCreatedAtDesc();
}
