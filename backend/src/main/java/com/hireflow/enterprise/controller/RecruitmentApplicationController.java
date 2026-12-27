package com.hireflow.enterprise.controller;

import com.hireflow.auth.entity.User;
import com.hireflow.common.dto.ApiResponse;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.JobPosting;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.workflow.event.RecruitmentWorkflowEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/applications")
public class RecruitmentApplicationController {

    private static final Set<String> VALID_STAGES = Set.of(
            "APPLIED", "SHORTLISTED", "ASSESSMENT", "INTERVIEW", "OFFER", "SELECTED", "REJECTED", "ON_HOLD"
    );

    private final JdbcTemplate jdbcTemplate;
    private final JobPostingRepository jobRepository;
    private final TenantAccessService tenantAccess;
    private final ApplicationEventPublisher eventPublisher;

    public RecruitmentApplicationController(
            JdbcTemplate jdbcTemplate,
            JobPostingRepository jobRepository,
            TenantAccessService tenantAccess,
            ApplicationEventPublisher eventPublisher) {
        this.jdbcTemplate = jdbcTemplate;
        this.jobRepository = jobRepository;
        this.tenantAccess = tenantAccess;
        this.eventPublisher = eventPublisher;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> list(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        User user = tenantAccess.getUser(auth.getName());
        boolean isPrivileged = user.getRoles().stream()
                .anyMatch(r -> Set.of("ADMIN", "RECRUITER", "INTERVIEWER", "HIRING_MANAGER", "ORG_ADMIN").contains(r.getName()));

        List<Map<String, Object>> rows;
        if (organizationId != null && isPrivileged) {
            tenantAccess.requireMemberOrAuditedAdmin(user, organizationId, "List organization applications");
            rows = jdbcTemplate.queryForList(
                    "SELECT ca.id, ca.job_id AS \"jobId\", jp.title AS \"jobTitle\", jp.organization_id AS \"organizationId\", " +
                            "ca.candidate_id AS \"candidateId\", u.full_name AS \"candidateName\", u.email AS \"candidateEmail\", " +
                            "ca.stage, ca.notes, ca.applied_at AS \"appliedAt\", up.location, up.technical_skills AS \"skills\" " +
                            "FROM candidate_applications ca " +
                            "JOIN job_postings jp ON ca.job_id = jp.id " +
                            "JOIN users u ON ca.candidate_id = u.id " +
                            "LEFT JOIN user_profiles up ON u.id = up.user_id " +
                            "WHERE jp.organization_id = ? ORDER BY ca.applied_at DESC",
                    organizationId
            );
        } else if (tenantAccess.isPlatformAdmin(user)) {
            rows = jdbcTemplate.queryForList(
                    "SELECT ca.id, ca.job_id AS \"jobId\", jp.title AS \"jobTitle\", jp.organization_id AS \"organizationId\", " +
                            "ca.candidate_id AS \"candidateId\", u.full_name AS \"candidateName\", u.email AS \"candidateEmail\", " +
                            "ca.stage, ca.notes, ca.applied_at AS \"appliedAt\", up.location, up.technical_skills AS \"skills\" " +
                            "FROM candidate_applications ca " +
                            "JOIN job_postings jp ON ca.job_id = jp.id " +
                            "JOIN users u ON ca.candidate_id = u.id " +
                            "LEFT JOIN user_profiles up ON u.id = up.user_id " +
                            "ORDER BY ca.applied_at DESC"
            );
        } else if (isPrivileged && !tenantAccess.getActiveMemberships(user.getId()).isEmpty()) {
            Long orgId = tenantAccess.getActiveMemberships(user.getId()).get(0).getOrganization().getId();
            rows = jdbcTemplate.queryForList(
                    "SELECT ca.id, ca.job_id AS \"jobId\", jp.title AS \"jobTitle\", jp.organization_id AS \"organizationId\", " +
                            "ca.candidate_id AS \"candidateId\", u.full_name AS \"candidateName\", u.email AS \"candidateEmail\", " +
                            "ca.stage, ca.notes, ca.applied_at AS \"appliedAt\", up.location, up.technical_skills AS \"skills\" " +
                            "FROM candidate_applications ca " +
                            "JOIN job_postings jp ON ca.job_id = jp.id " +
                            "JOIN users u ON ca.candidate_id = u.id " +
                            "LEFT JOIN user_profiles up ON u.id = up.user_id " +
                            "WHERE jp.organization_id = ? ORDER BY ca.applied_at DESC",
                    orgId
            );
        } else {
            rows = jdbcTemplate.queryForList(
                    "SELECT ca.id, ca.job_id AS \"jobId\", jp.title AS \"jobTitle\", jp.organization_id AS \"organizationId\", " +
                            "ca.candidate_id AS \"candidateId\", u.full_name AS \"candidateName\", u.email AS \"candidateEmail\", " +
                            "ca.stage, ca.notes, ca.applied_at AS \"appliedAt\", up.location, up.technical_skills AS \"skills\" " +
                            "FROM candidate_applications ca " +
                            "JOIN job_postings jp ON ca.job_id = jp.id " +
                            "JOIN users u ON ca.candidate_id = u.id " +
                            "LEFT JOIN user_profiles up ON u.id = up.user_id " +
                            "WHERE ca.candidate_id = ? ORDER BY ca.applied_at DESC",
                    user.getId()
            );
        }
        return ResponseEntity.ok(ApiResponse.ok(rows));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> apply(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        User candidate = tenantAccess.getUser(auth.getName());
        Long jobId = body.get("jobId") instanceof Number n ? n.longValue() : null;
        if (jobId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "jobId is required");
        }
        JobPosting job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found"));

        Integer existing = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM candidate_applications WHERE job_id = ? AND candidate_id = ?",
                Integer.class, jobId, candidate.getId()
        );
        if (existing != null && existing > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "You have already applied to this job");
        }

        String notes = body.get("notes") != null ? body.get("notes").toString() : "";
        jdbcTemplate.update(
                "INSERT INTO candidate_applications (job_id, candidate_id, stage, notes) VALUES (?, ?, 'APPLIED', ?)",
                jobId, candidate.getId(), notes
        );

        Long appId = jdbcTemplate.queryForObject(
                "SELECT id FROM candidate_applications WHERE job_id = ? AND candidate_id = ?",
                Long.class, jobId, candidate.getId()
        );
        jdbcTemplate.update(
                "INSERT INTO candidate_stage_history (application_id, from_stage, to_stage, changed_by) VALUES (?, NULL, 'APPLIED', ?)",
                appId, candidate.getId()
        );
        tenantAccess.recordAudit(job.getOrganization(), candidate.getEmail(), "SUBMIT_APPLICATION", "APPLICATION", String.valueOf(appId));

        eventPublisher.publishEvent(new RecruitmentWorkflowEvent(
                job.getOrganization().getId(),
                appId,
                candidate.getId(),
                null,
                null,
                candidate.getEmail(),
                "APPLICATION_SUBMITTED",
                "app-submit-" + appId,
                Map.of("application.stage", "APPLIED", "job.vacancies", job.getVacancies())
        ));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Application submitted", Map.of("id", appId, "jobId", jobId, "stage", "APPLIED")));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','ORG_ADMIN','HIRING_MANAGER')")
    @PutMapping("/{id}/stage")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateStage(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        User actor = tenantAccess.getUser(auth.getName());
        String nextStage = body.getOrDefault("stage", "").trim().toUpperCase();
        if (!VALID_STAGES.contains(nextStage)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid stage: " + nextStage);
        }

        List<Map<String, Object>> found = jdbcTemplate.queryForList(
                "SELECT ca.id, ca.stage, jp.organization_id AS org_id FROM candidate_applications ca JOIN job_postings jp ON ca.job_id = jp.id WHERE ca.id = ?",
                id
        );
        if (found.isEmpty()) {
            throw new ResourceNotFoundException("Application not found");
        }
        Long orgId = ((Number) found.get(0).get("org_id")).longValue();
        String prevStage = String.valueOf(found.get(0).get("stage"));
        var org = tenantAccess.requireMemberOrAuditedAdmin(actor, orgId, "Update application pipeline stage");

        jdbcTemplate.update("UPDATE candidate_applications SET stage = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", nextStage, id);
        jdbcTemplate.update(
                "INSERT INTO candidate_stage_history (application_id, from_stage, to_stage, changed_by) VALUES (?, ?, ?, ?)",
                id, prevStage, nextStage, actor.getId()
        );
        tenantAccess.recordAudit(org, actor.getEmail(), "MOVE_STAGE:" + prevStage + "->" + nextStage, "APPLICATION", String.valueOf(id));

        eventPublisher.publishEvent(new RecruitmentWorkflowEvent(
                orgId,
                id,
                null,
                null,
                null,
                actor.getEmail(),
                "STAGE_CHANGED",
                "app-stage-" + id + "-" + nextStage,
                Map.of("application.stage", nextStage)
        ));
        return ResponseEntity.ok(ApiResponse.ok("Stage updated", Map.of("id", id, "stage", nextStage)));
    }
}
