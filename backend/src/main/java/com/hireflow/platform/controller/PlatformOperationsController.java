package com.hireflow.platform.controller;

import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.billing.repository.OrganizationSubscriptionRepository;
import com.hireflow.common.dto.ApiResponse;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.platform.service.*;
import com.hireflow.platform.service.CustomerSuccessService.CustomerSuccessAnalyticsDto;
import com.hireflow.platform.service.IncidentService.*;
import com.hireflow.platform.service.PlatformMonitoringService.*;
import com.hireflow.platform.service.ReleaseService.*;
import com.hireflow.support.repository.SupportTicketRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/platform")
public class PlatformOperationsController {

    public record AdminUserDto(Long id, String email, String fullName, String status, boolean emailVerified, Set<String> roles, Instant createdAt) {}
    public record AdminOrgDto(Long id, String name, String slug, String industry, String status, String subscriptionPlan, String subscriptionStatus, Instant createdAt) {}
    public record AdminOverviewDto(long totalOrganizations, long totalUsers, long openTickets, long openIncidents, ReleaseDto latestRelease) {}

    private final PlatformMonitoringService monitoringService;
    private final IncidentService incidentService;
    private final ReleaseService releaseService;
    private final CustomerSuccessService customerSuccessService;
    private final OrganizationRepository organizationRepository;
    private final OrganizationSubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final TenantAccessService tenantAccess;

    public PlatformOperationsController(
            PlatformMonitoringService monitoringService,
            IncidentService incidentService,
            ReleaseService releaseService,
            CustomerSuccessService customerSuccessService,
            OrganizationRepository organizationRepository,
            OrganizationSubscriptionRepository subscriptionRepository,
            UserRepository userRepository,
            SupportTicketRepository supportTicketRepository,
            TenantAccessService tenantAccess) {
        this.monitoringService = monitoringService;
        this.incidentService = incidentService;
        this.releaseService = releaseService;
        this.customerSuccessService = customerSuccessService;
        this.organizationRepository = organizationRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.userRepository = userRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.tenantAccess = tenantAccess;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/health")
    public ResponseEntity<ApiResponse<SystemHealthDashboardDto>> health(
            @RequestParam(defaultValue = "false") boolean record) {
        return ResponseEntity.ok(ApiResponse.ok(monitoringService.checkAllServices(record)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<ApiTrafficMetricsDto>> metrics() {
        return ResponseEntity.ok(ApiResponse.ok(monitoringService.getApiTrafficMetrics()));
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPPORT_AGENT')")
    @GetMapping("/incidents")
    public ResponseEntity<ApiResponse<List<IncidentDto>>> listIncidents() {
        return ResponseEntity.ok(ApiResponse.ok(incidentService.listIncidents()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/incidents")
    public ResponseEntity<ApiResponse<IncidentDto>> createIncident(
            Authentication auth,
            @Valid @RequestBody CreateIncidentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Incident created", incidentService.createIncident(auth.getName(), request)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/incidents/{id}")
    public ResponseEntity<ApiResponse<IncidentDto>> updateIncident(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody UpdateIncidentRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Incident updated", incidentService.updateIncident(auth.getName(), id, request)));
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPPORT_AGENT')")
    @GetMapping("/incidents/{id}/events")
    public ResponseEntity<ApiResponse<List<IncidentEventDto>>> incidentEvents(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(incidentService.getEvents(id)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/incidents/{id}/events")
    public ResponseEntity<ApiResponse<IncidentEventDto>> addIncidentEvent(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody AddIncidentEventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Incident event added", incidentService.addEvent(auth.getName(), id, request)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/releases")
    public ResponseEntity<ApiResponse<List<ReleaseDto>>> listReleases() {
        return ResponseEntity.ok(ApiResponse.ok(releaseService.listReleases()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/releases")
    public ResponseEntity<ApiResponse<ReleaseDto>> recordRelease(
            Authentication auth,
            @Valid @RequestBody CreateReleaseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Release recorded", releaseService.recordRelease(auth.getName(), request)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/releases/{id}/smoke-test")
    public ResponseEntity<ApiResponse<ReleaseDto>> smokeTest(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Smoke test completed", releaseService.runSmokeTest(auth.getName(), id)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/releases/{id}/rollback")
    public ResponseEntity<ApiResponse<ReleaseDto>> rollback(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(ApiResponse.ok("Rollback status recorded", releaseService.markRollback(auth.getName(), id, reason)));
    }

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<CustomerSuccessAnalyticsDto>> customerSuccessAnalytics(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate) {
        return ResponseEntity.ok(ApiResponse.ok(
                customerSuccessService.getCustomerSuccessAnalytics(auth.getName(), organizationId, startDate, endDate)
        ));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/overview")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<AdminOverviewDto>> adminOverview() {
        long orgs = organizationRepository.count();
        long users = userRepository.count();
        long openTickets = supportTicketRepository.findAll().stream()
                .filter(t -> !"RESOLVED".equalsIgnoreCase(t.getStatus()) && !"CLOSED".equalsIgnoreCase(t.getStatus()))
                .count();
        long openIncidents = monitoringService.checkAllServices(false).openIncidents();
        ReleaseDto latest = releaseService.listReleases().stream().findFirst().orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(new AdminOverviewDto(orgs, users, openTickets, openIncidents, latest)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/users")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AdminUserDto>>> listUsers() {
        List<AdminUserDto> users = userRepository.findAll().stream()
                .map(u -> new AdminUserDto(
                        u.getId(), u.getEmail(), u.getFullName(), u.getStatus(), u.isEmailVerified(),
                        u.getRoles().stream().map(Role::getName).collect(Collectors.toSet()),
                        u.getCreatedAt()
                ))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(users));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/users/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<AdminUserDto>> updateUserStatus(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String status = body.getOrDefault("status", "").trim().toUpperCase();
        if (!Set.of("ACTIVE", "SUSPENDED", "DISABLED").contains(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid user status: " + status);
        }
        User u = userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        u.setStatus(status);
        u = userRepository.save(u);
        tenantAccess.recordAudit(null, auth.getName(), "ADMIN_USER_STATUS:" + status, "USER", String.valueOf(id));
        return ResponseEntity.ok(ApiResponse.ok("User status updated", new AdminUserDto(
                u.getId(), u.getEmail(), u.getFullName(), u.getStatus(), u.isEmailVerified(),
                u.getRoles().stream().map(Role::getName).collect(Collectors.toSet()),
                u.getCreatedAt()
        )));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/organizations")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AdminOrgDto>>> listAdminOrganizations() {
        List<AdminOrgDto> orgs = organizationRepository.findAll().stream()
                .map(org -> {
                    var sub = subscriptionRepository.findByOrganizationId(org.getId()).orElse(null);
                    return new AdminOrgDto(
                            org.getId(), org.getName(), org.getSlug(), org.getIndustry(), org.getStatus(),
                            sub != null ? (sub.getPlanCode() != null ? sub.getPlanCode() : sub.getPlanName()) : "NONE",
                            sub != null ? sub.getStatus() : "NONE",
                            org.getCreatedAt()
                    );
                })
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(orgs));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/organizations/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<AdminOrgDto>> updateOrgStatus(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String status = body.getOrDefault("status", "").trim().toUpperCase();
        if (!Set.of("ACTIVE", "SUSPENDED", "PENDING").contains(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid organization status: " + status);
        }
        Organization org = organizationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        org.setStatus(status);
        org = organizationRepository.save(org);
        tenantAccess.recordAudit(org, auth.getName(), "ADMIN_ORG_STATUS:" + status, "ORGANIZATION", String.valueOf(id));
        var sub = subscriptionRepository.findByOrganizationId(org.getId()).orElse(null);
        return ResponseEntity.ok(ApiResponse.ok("Organization status updated", new AdminOrgDto(
                org.getId(), org.getName(), org.getSlug(), org.getIndustry(), org.getStatus(),
                sub != null ? sub.getPlanCode() : "NONE",
                sub != null ? sub.getStatus() : "NONE",
                org.getCreatedAt()
        )));
    }
}
