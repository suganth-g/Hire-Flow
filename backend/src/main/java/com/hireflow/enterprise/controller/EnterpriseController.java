package com.hireflow.enterprise.controller;

import com.hireflow.auth.entity.User;
import com.hireflow.common.dto.ApiResponse;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.AuditLog;
import com.hireflow.enterprise.entity.JobPosting;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.AuditLogRepository;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.user.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class EnterpriseController {

    public record OrganizationSummaryDto(Long id, String name, String slug, String industry, String website, String status, Instant createdAt) {}
    public record JobDto(Long id, Long organizationId, String title, String description, String department, String location, String employmentType, String status, int vacancies, Instant createdAt) {}
    public record AuditLogDto(Long id, Long organizationId, String actorEmail, String action, String resourceType, String resourceId, Instant createdAt) {}

    private final OrganizationRepository orgRepository;
    private final JobPostingRepository jobRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserService userService;
    private final TenantAccessService tenantAccess;
    private final boolean strictTenancy;

    public EnterpriseController(
            OrganizationRepository orgRepository,
            JobPostingRepository jobRepository,
            AuditLogRepository auditLogRepository,
            UserService userService,
            TenantAccessService tenantAccess,
            @Value("${app.tenancy.strict-isolation:false}") boolean strictTenancy) {
        this.orgRepository = orgRepository;
        this.jobRepository = jobRepository;
        this.auditLogRepository = auditLogRepository;
        this.userService = userService;
        this.tenantAccess = tenantAccess;
        this.strictTenancy = strictTenancy;
    }

    @GetMapping("/organizations")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<OrganizationSummaryDto>>> listOrganizations(Authentication auth) {
        User user = userService.getAuthenticatedUser(auth.getName());
        List<Organization> orgs = tenantAccess.isPlatformAdmin(user)
                ? orgRepository.findAll()
                : tenantAccess.getActiveMemberships(user.getId()).stream()
                        .map(OrganizationMembership::getOrganization)
                        .toList();
        List<OrganizationSummaryDto> result = orgs.stream()
                .map(o -> new OrganizationSummaryDto(
                        o.getId(), o.getName(), o.getSlug(), o.getIndustry(),
                        o.getWebsite(), o.getStatus(), o.getCreatedAt()))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/organizations")
    @Transactional
    public ResponseEntity<ApiResponse<Organization>> createOrganization(
            Authentication auth,
            @RequestBody Map<String, String> body) {
        Organization org = new Organization();
        org.setName(body.get("name"));
        org.setSlug(body.getOrDefault("slug", body.get("name").toLowerCase().replaceAll("[^a-z0-9]+", "-")));
        org.setIndustry(body.get("industry"));
        org = orgRepository.save(org);
        logAudit(org, auth.getName(), "CREATE_ORGANIZATION", "ORGANIZATION", String.valueOf(org.getId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Organization created", org));
    }

    @GetMapping("/jobs")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<JobDto>>> listJobs(
            Authentication auth,
            @RequestParam(defaultValue = "1") Long organizationId) {
        User user = userService.getAuthenticatedUser(auth.getName());
        enforceTenantIfRequired(user, organizationId);
        List<JobDto> jobs = jobRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
                .map(j -> new JobDto(j.getId(), organizationId, j.getTitle(), j.getDescription(), j.getDepartment(), j.getLocation(), j.getEmploymentType(), j.getStatus(), j.getVacancies(), j.getCreatedAt()))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(jobs));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','ORG_ADMIN')")
    @PostMapping("/jobs")
    @Transactional
    public ResponseEntity<ApiResponse<JobDto>> createJob(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        User user = userService.getAuthenticatedUser(auth.getName());
        Long orgId = body.get("organizationId") != null ? ((Number) body.get("organizationId")).longValue() : 1L;
        enforceTenantIfRequired(user, orgId);
        Organization org = orgRepository.findById(orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        JobPosting job = new JobPosting();
        job.setOrganization(org);
        job.setTitle((String) body.get("title"));
        job.setDescription((String) body.getOrDefault("description", ""));
        job.setDepartment((String) body.get("department"));
        job.setLocation((String) body.get("location"));
        job.setCreatedBy(user);
        job = jobRepository.save(job);
        logAudit(org, auth.getName(), "CREATE_JOB", "JOB_POSTING", String.valueOf(job.getId()));
        JobDto dto = new JobDto(job.getId(), org.getId(), job.getTitle(), job.getDescription(), job.getDepartment(), job.getLocation(), job.getEmploymentType(), job.getStatus(), job.getVacancies(), job.getCreatedAt());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Job created", dto));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','ORG_ADMIN')")
    @GetMapping("/audit-logs")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AuditLogDto>>> listAuditLogs(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        User user = userService.getAuthenticatedUser(auth.getName());
        if (organizationId == null) {
            if (!tenantAccess.isPlatformAdmin(user)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "organizationId is required for non-admin audit log queries");
            }
            List<AuditLogDto> logs = auditLogRepository.findTop50ByOrderByCreatedAtDesc().stream()
                    .map(l -> new AuditLogDto(l.getId(), l.getOrganization() != null ? l.getOrganization().getId() : null, l.getActorEmail(), l.getAction(), l.getResourceType(), l.getResourceId(), l.getCreatedAt()))
                    .toList();
            return ResponseEntity.ok(ApiResponse.ok(logs));
        }
        enforceTenantIfRequired(user, organizationId);
        List<AuditLogDto> logs = auditLogRepository.findTop50ByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
                .map(l -> new AuditLogDto(l.getId(), l.getOrganization() != null ? l.getOrganization().getId() : null, l.getActorEmail(), l.getAction(), l.getResourceType(), l.getResourceId(), l.getCreatedAt()))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(logs));
    }

    private void enforceTenantIfRequired(User user, Long organizationId) {
        if (tenantAccess.isPlatformAdmin(user)) {
            return;
        }
        // Always enforce strict membership for any non-demo tenant (id != 1) or when strict-isolation=true
        if (strictTenancy || organizationId != 1L) {
            tenantAccess.requireMember(user, organizationId);
        }
    }

    private void logAudit(Organization org, String actorEmail, String action, String type, String id) {
        AuditLog log = new AuditLog();
        log.setOrganization(org);
        log.setActorEmail(actorEmail);
        log.setAction(action);
        log.setResourceType(type);
        log.setResourceId(id);
        auditLogRepository.save(log);
    }
}
