package com.hireflow.ecosystem.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.ecosystem.service.DeveloperAndOAuthService;
import com.hireflow.ecosystem.service.PublicApiAuthFilter;
import com.hireflow.ecosystem.service.PublicApiAuthFilter.PublicApiPrincipal;
import com.hireflow.ecosystem.service.WebhookEcosystemService;
import com.hireflow.enterprise.entity.JobPosting;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.repository.OrganizationRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

/**
 * Versioned Public REST API (v2) strictly protected by PublicApiAuthFilter
 * (scoped X-API-Key or OAuth 2.0 Bearer access token) and explicit scope checks.
 * Never grants unrestricted access by default; strictly tenant-scoped.
 */
@RestController
@RequestMapping({"/api/public/v2", "/api/v2/public"})
public class PublicApiV2Controller {

    public record PagedResult<T>(List<T> items, int page, int size, long totalItems, String apiVersion, Long organizationId) {}

    private final OrganizationRepository orgRepo;
    private final JobPostingRepository jobRepo;
    private final JdbcTemplate jdbcTemplate;

    public PublicApiV2Controller(
            OrganizationRepository orgRepo,
            JobPostingRepository jobRepo,
            JdbcTemplate jdbcTemplate) {
        this.orgRepo = orgRepo;
        this.jobRepo = jobRepo;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/meta/openapi")
    public ResponseEntity<ApiResponse<Map<String, Object>>> openApiReference() {
        List<Map<String, String>> endpoints = List.of(
                Map.of("method", "GET", "path", "/api/public/v2/organizations/current", "scope", "jobs:read", "description", "Current tenant organization summary"),
                Map.of("method", "GET", "path", "/api/public/v2/users", "scope", "candidates:read", "description", "Paginated organization members"),
                Map.of("method", "GET", "path", "/api/public/v2/jobs", "scope", "jobs:read", "description", "Paginated, filterable, sortable organization job postings"),
                Map.of("method", "POST", "path", "/api/public/v2/jobs", "scope", "jobs:write", "description", "Create a job posting in the authorized organization"),
                Map.of("method", "GET", "path", "/api/public/v2/candidates", "scope", "candidates:read", "description", "Paginated candidates who applied to organization jobs"),
                Map.of("method", "GET", "path", "/api/public/v2/applications", "scope", "applications:read", "description", "Paginated recruitment applications with stage filtering"),
                Map.of("method", "GET", "path", "/api/public/v2/interviews", "scope", "interviews:read", "description", "Interviews created by members of the authorized organization"),
                Map.of("method", "POST", "path", "/api/public/v2/interviews", "scope", "interviews:write", "description", "Schedule a new interview in the authorized organization"),
                Map.of("method", "GET", "path", "/api/public/v2/assessments", "scope", "assessments:read", "description", "Published coding assessments catalog"),
                Map.of("method", "GET", "path", "/api/public/v2/workflows", "scope", "workflows:read", "description", "Configured organization workflow automations"),
                Map.of("method", "GET", "path", "/api/public/v2/reports/summary", "scope", "reports:read", "description", "Aggregated recruitment metrics for the authorized organization"),
                Map.of("method", "GET", "path", "/api/public/v2/notifications", "scope", "notifications:read", "description", "Recent organization member notifications")
        );
        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("openapi", "3.0.3");
        spec.put("title", "HireFlow Public Ecosystem API");
        spec.put("version", "2026-12 (v2)");
        spec.put("authentication", List.of("X-API-Key", "Authorization: Bearer <oauth_access_token>"));
        spec.put("supportedScopes", DeveloperAndOAuthService.SUPPORTED_SCOPES);
        spec.put("supportedWebhookEvents", WebhookEcosystemService.SUPPORTED_EVENTS);
        spec.put("deprecationPolicy", "v2 is current; future deprecations emit Deprecation and Sunset headers >= 90 days prior.");
        spec.put("endpoints", endpoints);
        return ResponseEntity.ok(ApiResponse.ok(spec));
    }

    @GetMapping("/organizations/current")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> currentOrg(HttpServletRequest req) {
        PublicApiPrincipal p = requireScope(req, "jobs:read");
        Organization org = orgRepo.findById(p.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "id", org.getId(),
                "name", org.getName(),
                "slug", org.getSlug(),
                "industry", org.getIndustry() != null ? org.getIndustry() : "",
                "website", org.getWebsite() != null ? org.getWebsite() : "",
                "status", org.getStatus()
        )));
    }

    @GetMapping("/users")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listUsers(
            HttpServletRequest req,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "candidates:read");
        int safeSize = clampSize(size);
        int offset = Math.max(0, page) * safeSize;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT u.id, u.email, u.full_name, m.role, m.status FROM organization_memberships m "
                        + "JOIN users u ON u.id = m.user_id WHERE m.organization_id = ? ORDER BY u.id ASC LIMIT ? OFFSET ?",
                p.organizationId(), safeSize, offset);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM organization_memberships WHERE organization_id = ?",
                Long.class, p.organizationId());
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(rows, page, safeSize, total != null ? total : 0L, "v2", p.organizationId())));
    }

    @GetMapping("/jobs")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listJobs(
            HttpServletRequest req,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "desc") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "jobs:read");
        int safeSize = clampSize(size);
        List<JobPosting> filtered = jobRepo.findByOrganizationIdOrderByCreatedAtDesc(p.organizationId()).stream()
                .filter(j -> status == null || status.isBlank() || status.equalsIgnoreCase(j.getStatus()))
                .filter(j -> search == null || search.isBlank() || j.getTitle().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
                .toList();
        if ("asc".equalsIgnoreCase(sort)) {
            filtered = new ArrayList<>(filtered);
            Collections.reverse(filtered);
        }
        List<Map<String, Object>> pageRows = slice(filtered, page, safeSize).stream()
                .map(j -> Map.<String, Object>of(
                        "id", j.getId(),
                        "organizationId", p.organizationId(),
                        "title", j.getTitle(),
                        "department", j.getDepartment() != null ? j.getDepartment() : "",
                        "location", j.getLocation() != null ? j.getLocation() : "",
                        "status", j.getStatus(),
                        "vacancies", j.getVacancies(),
                        "createdAt", j.getCreatedAt()
                )).toList();
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(pageRows, page, safeSize, filtered.size(), "v2", p.organizationId())));
    }

    @PostMapping("/jobs")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createJob(
            HttpServletRequest req,
            @RequestBody Map<String, Object> body) {
        PublicApiPrincipal p = requireScope(req, "jobs:write");
        String title = body.get("title") != null ? String.valueOf(body.get("title")).trim() : "";
        if (title.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Job title is required");
        }
        Organization org = orgRepo.findById(p.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        JobPosting job = new JobPosting();
        job.setOrganization(org);
        job.setTitle(title);
        job.setDescription(body.get("description") != null ? String.valueOf(body.get("description")) : "");
        job.setDepartment(body.get("department") != null ? String.valueOf(body.get("department")) : null);
        job.setLocation(body.get("location") != null ? String.valueOf(body.get("location")) : null);
        job.setVacancies(body.get("vacancies") instanceof Number n ? Math.max(1, n.intValue()) : 1);
        job = jobRepo.save(job);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Job created via Public API v2", Map.of(
                "id", job.getId(),
                "organizationId", p.organizationId(),
                "title", job.getTitle(),
                "status", job.getStatus()
        )));
    }

    @GetMapping("/candidates")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listCandidates(
            HttpServletRequest req,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "candidates:read");
        int safeSize = clampSize(size);
        int offset = Math.max(0, page) * safeSize;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT DISTINCT u.id, u.full_name, u.email, ca.stage, jp.title AS job_title "
                        + "FROM candidate_applications ca "
                        + "JOIN job_postings jp ON jp.id = ca.job_id "
                        + "JOIN users u ON u.id = ca.candidate_id "
                        + "WHERE jp.organization_id = ? ORDER BY u.id DESC LIMIT ? OFFSET ?",
                p.organizationId(), safeSize, offset);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT ca.candidate_id) FROM candidate_applications ca "
                        + "JOIN job_postings jp ON jp.id = ca.job_id WHERE jp.organization_id = ?",
                Long.class, p.organizationId());
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(rows, page, safeSize, total != null ? total : 0L, "v2", p.organizationId())));
    }

    @GetMapping("/applications")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listApplications(
            HttpServletRequest req,
            @RequestParam(required = false) String stage,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "applications:read");
        int safeSize = clampSize(size);
        int offset = Math.max(0, page) * safeSize;
        List<Map<String, Object>> rows = (stage != null && !stage.isBlank())
                ? jdbcTemplate.queryForList(
                        "SELECT ca.id, ca.job_id, jp.title AS job_title, ca.candidate_id, ca.stage, ca.applied_at "
                                + "FROM candidate_applications ca JOIN job_postings jp ON jp.id = ca.job_id "
                                + "WHERE jp.organization_id = ? AND UPPER(ca.stage) = UPPER(?) ORDER BY ca.applied_at DESC LIMIT ? OFFSET ?",
                        p.organizationId(), stage.trim(), safeSize, offset)
                : jdbcTemplate.queryForList(
                        "SELECT ca.id, ca.job_id, jp.title AS job_title, ca.candidate_id, ca.stage, ca.applied_at "
                                + "FROM candidate_applications ca JOIN job_postings jp ON jp.id = ca.job_id "
                                + "WHERE jp.organization_id = ? ORDER BY ca.applied_at DESC LIMIT ? OFFSET ?",
                        p.organizationId(), safeSize, offset);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM candidate_applications ca JOIN job_postings jp ON jp.id = ca.job_id WHERE jp.organization_id = ?",
                Long.class, p.organizationId());
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(rows, page, safeSize, total != null ? total : 0L, "v2", p.organizationId())));
    }

    @GetMapping("/interviews")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listInterviews(
            HttpServletRequest req,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "interviews:read");
        int safeSize = clampSize(size);
        int offset = Math.max(0, page) * safeSize;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT i.id, i.title, i.room_id, i.scheduled_at, i.duration_minutes, i.status "
                        + "FROM interviews i JOIN organization_memberships m ON m.user_id = i.created_by "
                        + "WHERE m.organization_id = ? AND m.status = 'ACTIVE' ORDER BY i.scheduled_at DESC LIMIT ? OFFSET ?",
                p.organizationId(), safeSize, offset);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM interviews i JOIN organization_memberships m ON m.user_id = i.created_by "
                        + "WHERE m.organization_id = ? AND m.status = 'ACTIVE'",
                Long.class, p.organizationId());
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(rows, page, safeSize, total != null ? total : 0L, "v2", p.organizationId())));
    }

    @PostMapping("/interviews")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> scheduleInterview(
            HttpServletRequest req,
            @RequestBody Map<String, Object> body) {
        PublicApiPrincipal p = requireScope(req, "interviews:write");
        String title = body.get("title") != null ? String.valueOf(body.get("title")).trim() : "";
        if (title.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Interview title is required");
        }
        String scheduledAt = body.get("scheduledAt") != null ? String.valueOf(body.get("scheduledAt")) : Instant.now().plusSeconds(86400).toString();
        int duration = body.get("durationMinutes") instanceof Number n ? Math.max(15, n.intValue()) : 45;
        String roomId = "room-" + UUID.randomUUID().toString().substring(0, 10);
        Long creatorId = jdbcTemplate.query(
                "SELECT user_id FROM organization_memberships WHERE organization_id = ? AND status = 'ACTIVE' ORDER BY joined_at ASC LIMIT 1",
                rs -> rs.next() ? rs.getLong(1) : null, p.organizationId());
        jdbcTemplate.update(
                "INSERT INTO interviews (title, description, room_id, scheduled_at, duration_minutes, status, created_by) VALUES (?, ?, ?, ?, ?, 'SCHEDULED', ?)",
                title, body.getOrDefault("description", ""), roomId, java.sql.Timestamp.from(Instant.parse(scheduledAt)), duration, creatorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Interview scheduled via Public API v2", Map.of(
                "roomId", roomId,
                "title", title,
                "scheduledAt", scheduledAt,
                "durationMinutes", duration,
                "organizationId", p.organizationId()
        )));
    }

    @GetMapping("/assessments")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listAssessments(
            HttpServletRequest req,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "assessments:read");
        int safeSize = clampSize(size);
        int offset = Math.max(0, page) * safeSize;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, title, difficulty, topic, duration_minutes, status FROM assessments WHERE status = 'PUBLISHED' ORDER BY id ASC LIMIT ? OFFSET ?",
                safeSize, offset);
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM assessments WHERE status = 'PUBLISHED'", Long.class);
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(rows, page, safeSize, total != null ? total : 0L, "v2", p.organizationId())));
    }

    @GetMapping("/workflows")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listWorkflows(
            HttpServletRequest req,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "workflows:read");
        int safeSize = clampSize(size);
        int offset = Math.max(0, page) * safeSize;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, name, trigger_event, action_type, version, require_human_approval, enabled FROM workflow_automations WHERE organization_id = ? ORDER BY created_at DESC LIMIT ? OFFSET ?",
                p.organizationId(), safeSize, offset);
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM workflow_automations WHERE organization_id = ?", Long.class, p.organizationId());
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(rows, page, safeSize, total != null ? total : 0L, "v2", p.organizationId())));
    }

    @GetMapping("/reports/summary")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> reportsSummary(HttpServletRequest req) {
        PublicApiPrincipal p = requireScope(req, "reports:read");
        Long jobsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM job_postings WHERE organization_id = ?", Long.class, p.organizationId());
        Long appsCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM candidate_applications ca JOIN job_postings jp ON jp.id = ca.job_id WHERE jp.organization_id = ?",
                Long.class, p.organizationId());
        Long tasksCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM recruitment_tasks WHERE organization_id = ?", Long.class, p.organizationId());
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "organizationId", p.organizationId(),
                "totalJobs", jobsCount != null ? jobsCount : 0L,
                "totalApplications", appsCount != null ? appsCount : 0L,
                "totalRecruitmentTasks", tasksCount != null ? tasksCount : 0L,
                "generatedAt", Instant.now()
        )));
    }

    @GetMapping("/notifications")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResult<Map<String, Object>>>> listNotifications(
            HttpServletRequest req,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PublicApiPrincipal p = requireScope(req, "notifications:read");
        int safeSize = clampSize(size);
        int offset = Math.max(0, page) * safeSize;
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT n.id, n.title, n.message, n.type, n.is_read, n.created_at "
                        + "FROM notifications n JOIN organization_memberships m ON m.user_id = n.user_id "
                        + "WHERE m.organization_id = ? AND m.status = 'ACTIVE' ORDER BY n.created_at DESC LIMIT ? OFFSET ?",
                p.organizationId(), safeSize, offset);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notifications n JOIN organization_memberships m ON m.user_id = n.user_id WHERE m.organization_id = ? AND m.status = 'ACTIVE'",
                Long.class, p.organizationId());
        return ResponseEntity.ok(ApiResponse.ok(new PagedResult<>(rows, page, safeSize, total != null ? total : 0L, "v2", p.organizationId())));
    }

    private PublicApiPrincipal requireScope(HttpServletRequest req, String requiredScope) {
        Object attr = req.getAttribute(PublicApiAuthFilter.ATTR_PUBLIC_PRINCIPAL);
        if (!(attr instanceof PublicApiPrincipal p)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Public API authentication required");
        }
        if (!p.hasScope(requiredScope)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Missing required scope: " + requiredScope);
        }
        return p;
    }

    private int clampSize(int size) {
        return Math.max(1, Math.min(size, 100));
    }

    private <T> List<T> slice(List<T> all, int page, int size) {
        int start = Math.max(0, page) * size;
        if (start >= all.size()) return List.of();
        int end = Math.min(all.size(), start + size);
        return all.subList(start, end);
    }
}
