package com.hireflow.workflow.service;

import com.hireflow.auth.entity.User;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.entity.*;
import com.hireflow.workflow.repository.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class WorkflowAnalyticsService {

    private final RecruitmentWorkflowRepository workflowRepo;
    private final WorkflowExecutionRecordRepository runRepo;
    private final WorkflowExecutionStepRepository stepRepo;
    private final ApprovalRequestRepository approvalRepo;
    private final EscalationHistoryRepository escalationRepo;
    private final InterviewAssessmentAssignmentRepository assignmentRepo;
    private final WorkflowAuditEventRepository auditRepo;
    private final TenantAccessService tenantAccess;
    private final JdbcTemplate jdbcTemplate;

    public WorkflowAnalyticsService(
            RecruitmentWorkflowRepository workflowRepo,
            WorkflowExecutionRecordRepository runRepo,
            WorkflowExecutionStepRepository stepRepo,
            ApprovalRequestRepository approvalRepo,
            EscalationHistoryRepository escalationRepo,
            InterviewAssessmentAssignmentRepository assignmentRepo,
            WorkflowAuditEventRepository auditRepo,
            TenantAccessService tenantAccess,
            JdbcTemplate jdbcTemplate) {
        this.workflowRepo = workflowRepo;
        this.runRepo = runRepo;
        this.stepRepo = stepRepo;
        this.approvalRepo = approvalRepo;
        this.escalationRepo = escalationRepo;
        this.assignmentRepo = assignmentRepo;
        this.auditRepo = auditRepo;
        this.tenantAccess = tenantAccess;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public WorkflowAnalyticsDto getAnalytics(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        long activeWorkflows = workflowRepo.countByOrganizationIdAndStatus(org.getId(), "ACTIVE");
        long draftWorkflows = workflowRepo.countByOrganizationIdAndStatus(org.getId(), "DRAFT");

        List<WorkflowExecutionRecord> runs = runRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        long totalExec = runs.size();
        long successExec = runs.stream().filter(r -> "COMPLETED".equals(r.getStatus())).count();
        long failedExec = runs.stream().filter(r -> "FAILED".equals(r.getStatus()) || "TIMED_OUT".equals(r.getStatus())).count();
        long dlqExec = runs.stream().filter(r -> "DEAD_LETTER".equals(r.getStatus())).count();
        long pendingExec = runs.stream().filter(r -> Set.of("PENDING", "RUNNING", "WAITING_APPROVAL", "WAITING_MANUAL_DECISION").contains(r.getStatus())).count();

        double failureRate = totalExec > 0
                ? Math.round(((failedExec + dlqExec) * 10000.0) / totalExec) / 100.0
                : 0.0;

        List<ApprovalRequest> approvals = approvalRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        long pendingApprovals = approvals.stream().filter(a -> Set.of("PENDING", "IN_REVIEW", "ESCALATED").contains(a.getStatus())).count();
        double avgApprovalHours = approvals.stream()
                .filter(a -> a.getCompletedAt() != null && a.getCreatedAt() != null)
                .mapToDouble(a -> Math.max(0.01, Duration.between(a.getCreatedAt(), a.getCompletedAt()).toMinutes() / 60.0))
                .average()
                .orElse(0.0);
        avgApprovalHours = Math.round(avgApprovalHours * 100.0) / 100.0;

        Instant now = Instant.now();
        long overdueApprovals = approvals.stream()
                .filter(a -> Set.of("PENDING", "IN_REVIEW", "ESCALATED").contains(a.getStatus())
                        && a.getDueAt() != null && a.getDueAt().isBefore(now))
                .count();
        long overdueAssignments = assignmentRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .filter(a -> !a.isFeedbackSubmitted() && a.getDueAt() != null && a.getDueAt().isBefore(now))
                .count();
        long overdueCount = overdueApprovals + overdueAssignments;
        long openEscalations = escalationRepo.countByOrganizationIdAndStatusIn(org.getId(), List.of("OPEN", "NOTIFIED"));

        // Step-level stage metrics & bottleneck analysis
        Map<String, List<WorkflowExecutionStep>> byStage = new LinkedHashMap<>();
        for (WorkflowExecutionStep s : stepRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId())) {
            byStage.computeIfAbsent(s.getNodeLabel(), k -> new ArrayList<>()).add(s);
        }

        List<StageMetricDto> stageMetrics = new ArrayList<>();
        List<String> bottlenecks = new ArrayList<>();
        for (Map.Entry<String, List<WorkflowExecutionStep>> entry : byStage.entrySet()) {
            List<WorkflowExecutionStep> list = entry.getValue();
            long comp = list.stream().filter(s -> "COMPLETED".equals(s.getStatus())).count();
            long wait = list.stream().filter(s -> Set.of("PENDING", "RUNNING", "WAITING_APPROVAL", "WAITING_MANUAL_DECISION").contains(s.getStatus())).count();
            long fail = list.stream().filter(s -> Set.of("FAILED", "TIMED_OUT").contains(s.getStatus())).count();
            double avgMs = list.stream().mapToLong(WorkflowExecutionStep::getDurationMs).average().orElse(0.0);
            avgMs = Math.round(avgMs * 100.0) / 100.0;
            stageMetrics.add(new StageMetricDto(entry.getKey(), list.size(), comp, wait, fail, avgMs));

            if (wait > 0 || fail > 0) {
                bottlenecks.add(entry.getKey() + " (waiting=" + wait + ", failed=" + fail + ")");
            }
        }

        // Candidate pipeline stage distribution from actual candidate_applications
        Map<String, Long> stageCounts = new LinkedHashMap<>();
        List<Map<String, Object>> appRows = jdbcTemplate.queryForList(
                "SELECT ca.stage, COUNT(*) AS cnt FROM candidate_applications ca " +
                        "JOIN job_postings jp ON ca.job_id = jp.id " +
                        "WHERE jp.organization_id = ? GROUP BY ca.stage",
                org.getId());
        for (Map<String, Object> r : appRows) {
            stageCounts.put(String.valueOf(r.get("stage")), ((Number) r.get("cnt")).longValue());
        }

        return new WorkflowAnalyticsDto(
                activeWorkflows, draftWorkflows, totalExec, successExec, failedExec, dlqExec,
                pendingExec, failureRate, pendingApprovals, avgApprovalHours, overdueCount,
                openEscalations, stageMetrics, stageCounts, bottlenecks
        );
    }

    @Transactional(readOnly = true)
    public List<WorkflowAuditEvent> listAuditEvents(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return auditRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .limit(100)
                .toList();
    }
}
