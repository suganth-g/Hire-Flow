package com.hireflow.global.repository;

import com.hireflow.global.entity.AiJobQueueItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AiJobQueueRepository extends JpaRepository<AiJobQueueItem, Long> {
    Optional<AiJobQueueItem> findByIdempotencyKey(String idempotencyKey);
    List<AiJobQueueItem> findByStatusOrderByPriorityRankAscCreatedAtAsc(String status);
    List<AiJobQueueItem> findByStatusAndNextRetryAtBeforeOrderByPriorityRankAsc(String status, Instant now);
    List<AiJobQueueItem> findTop50ByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    long countByStatusIn(List<String> statuses);
    long countByStatus(String status);
}
