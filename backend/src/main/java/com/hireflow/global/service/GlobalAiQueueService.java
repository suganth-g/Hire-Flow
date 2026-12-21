package com.hireflow.global.service;

import com.hireflow.ai.service.AiOrchestrationService;
import com.hireflow.global.entity.AiJobQueueItem;
import com.hireflow.global.repository.AiJobQueueRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Persistent prioritized AI request queue with idempotency deduplication,
 * data-residency validation, exponential backoff retries, and dead-letter recovery.
 */
@Service
public class GlobalAiQueueService {

    private static final Logger log = LoggerFactory.getLogger(GlobalAiQueueService.class);

    public record AiQueueSummaryDto(
            long queuedCount,
            long processingCount,
            long retryingCount,
            long completedCount,
            long deadLetterCount,
            List<AiJobQueueItem> recentJobs
    ) {}

    private final AiJobQueueRepository queueRepo;
    private final AiOrchestrationService aiOrchestrationService;
    private final GlobalRegionService regionService;
    private final ResilienceRegistry resilienceRegistry;

    public GlobalAiQueueService(
            AiJobQueueRepository queueRepo,
            AiOrchestrationService aiOrchestrationService,
            GlobalRegionService regionService,
            ResilienceRegistry resilienceRegistry) {
        this.queueRepo = queueRepo;
        this.aiOrchestrationService = aiOrchestrationService;
        this.regionService = regionService;
        this.resilienceRegistry = resilienceRegistry;
    }

    @Transactional
    public AiJobQueueItem enqueue(
            Long organizationId, Long userId, String actorEmail,
            String taskType, String templateKey, String priority,
            String idempotencyKey, String regionCode,
            String inputPayload, String fallbackOutput) {
        // Deduplicate retries using idempotency key
        Optional<AiJobQueueItem> existing = queueRepo.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }
        String targetRegion = (regionCode != null && !regionCode.isBlank()) ? regionCode : regionService.getLocalRegionCode();
        regionService.validateRegionAccess(organizationId, targetRegion, "AI");

        String pri = (priority != null ? priority.trim().toUpperCase(Locale.ROOT) : "NORMAL");
        int rank = switch (pri) {
            case "CRITICAL" -> 10;
            case "HIGH" -> 25;
            case "LOW" -> 80;
            default -> 50;
        };

        AiJobQueueItem item = new AiJobQueueItem();
        item.setOrganizationId(organizationId);
        item.setUserId(userId);
        item.setActorEmail(actorEmail);
        item.setTaskType(taskType);
        item.setTemplateKey(templateKey);
        item.setPriority(pri);
        item.setPriorityRank(rank);
        item.setIdempotencyKey(idempotencyKey);
        item.setRegionCode(targetRegion);
        item.setStatus("QUEUED");
        item.setInputPayload(inputPayload);
        item.setFallbackOutput(fallbackOutput != null ? fallbackOutput : "Deterministic fallback output (human review required)");
        return queueRepo.save(item);
    }

    @Transactional
    public List<AiJobQueueItem> processNextBatch(int maxItems) {
        int limit = Math.max(1, Math.min(maxItems, 25));
        List<AiJobQueueItem> candidates = new ArrayList<>();
        candidates.addAll(queueRepo.findByStatusOrderByPriorityRankAscCreatedAtAsc("QUEUED"));
        candidates.addAll(queueRepo.findByStatusAndNextRetryAtBeforeOrderByPriorityRankAsc("RETRYING", Instant.now()));

        List<AiJobQueueItem> processed = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, candidates.size()); i++) {
            AiJobQueueItem job = candidates.get(i);
            job.setStatus("PROCESSING");
            job.setAttempts(job.getAttempts() + 1);
            job = queueRepo.save(job);
            try {
                regionService.validateRegionAccess(job.getOrganizationId(), job.getRegionCode(), "AI");
                var result = aiOrchestrationService.executeTask(
                        job.getOrganizationId(),
                        job.getUserId(),
                        job.getActorEmail(),
                        job.getTaskType(),
                        job.getTemplateKey(),
                        job.getInputPayload(),
                        job.getFallbackOutput()
                );
                job.setStatus("COMPLETED");
                job.setResultOutput(result.output());
                job.setExecutionId(result.executionId());
                job.setErrorMessage(null);
                resilienceRegistry.recordSuccess("BACKGROUND_WORKER");
            } catch (Exception ex) {
                log.warn("AI queue job #{} attempt {}/{} failed: {}",
                        job.getId(), job.getAttempts(), job.getMaxAttempts(), ex.getMessage());
                job.setErrorMessage(ex.getMessage());
                if (job.getAttempts() >= job.getMaxAttempts()) {
                    job.setStatus("DEAD_LETTER");
                } else {
                    long delaySeconds = (long) Math.min(300, Math.pow(2, job.getAttempts()) * 15);
                    job.setStatus("RETRYING");
                    job.setNextRetryAt(Instant.now().plusSeconds(delaySeconds));
                }
                resilienceRegistry.recordFailure("BACKGROUND_WORKER");
            }
            processed.add(queueRepo.save(job));
        }
        return processed;
    }

    @Transactional
    public AiJobQueueItem requeueDeadLetter(Long jobId) {
        AiJobQueueItem job = queueRepo.findById(jobId)
                .orElseThrow(() -> new NoSuchElementException("AI queue job not found"));
        job.setStatus("QUEUED");
        job.setAttempts(0);
        job.setNextRetryAt(null);
        job.setErrorMessage(null);
        return queueRepo.save(job);
    }

    @Transactional(readOnly = true)
    public AiQueueSummaryDto getSummary(Long organizationId) {
        List<AiJobQueueItem> recent = organizationId != null
                ? queueRepo.findTop50ByOrganizationIdOrderByCreatedAtDesc(organizationId)
                : queueRepo.findAll().stream()
                        .sorted(Comparator.comparing(AiJobQueueItem::getCreatedAt).reversed())
                        .limit(50)
                        .toList();
        return new AiQueueSummaryDto(
                queueRepo.countByStatus("QUEUED"),
                queueRepo.countByStatus("PROCESSING"),
                queueRepo.countByStatus("RETRYING"),
                queueRepo.countByStatus("COMPLETED"),
                queueRepo.countByStatus("DEAD_LETTER"),
                recent
        );
    }

    @Transactional(readOnly = true)
    public long getPendingDepth() {
        return queueRepo.countByStatusIn(List.of("QUEUED", "PROCESSING", "RETRYING"));
    }
}
