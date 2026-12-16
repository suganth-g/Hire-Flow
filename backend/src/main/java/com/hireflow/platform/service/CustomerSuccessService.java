package com.hireflow.platform.service;

import com.hireflow.auth.entity.User;
import com.hireflow.billing.entity.Invoice;
import com.hireflow.billing.entity.OrganizationSubscription;
import com.hireflow.billing.repository.InvoiceRepository;
import com.hireflow.billing.repository.OrganizationSubscriptionRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CustomerSuccessService {

    public record CustomerSuccessAnalyticsDto(
            Long scopedOrganizationId,
            Instant rangeStart,
            Instant rangeEnd,
            long totalOrganizations,
            long activeOrganizations,
            long newOrganizationsInRange,
            long activeRecruiters,
            long activeCandidates,
            long jobsCreated,
            long applicationsReceived,
            long interviewsCompleted,
            long codingAssessments,
            long codingSubmissions,
            long subscriptionCancellations,
            long verifiedMrrCents,
            long verifiedPaidInvoices,
            String mrrVerificationNote,
            Map<String, Long> subscriptionDistribution,
            Map<String, Long> featureAdoption,
            long aiUsageCalls,
            long aiTokensUsed
    ) {}

    private final JdbcTemplate jdbcTemplate;
    private final TenantAccessService tenantAccess;
    private final OrganizationSubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;

    public CustomerSuccessService(
            JdbcTemplate jdbcTemplate,
            TenantAccessService tenantAccess,
            OrganizationSubscriptionRepository subscriptionRepository,
            InvoiceRepository invoiceRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAccess = tenantAccess;
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional
    public CustomerSuccessAnalyticsDto getCustomerSuccessAnalytics(
            String email, Long organizationId, Instant start, Instant end) {
        User user = tenantAccess.getUser(email);

        if (organizationId != null) {
            tenantAccess.requireMemberOrAuditedAdmin(user, organizationId, "Customer success analytics query");
        } else if (!tenantAccess.isPlatformAdmin(user)) {
            var org = tenantAccess.resolveOrganization(user, null);
            organizationId = org.getId();
        }

        Instant rangeEnd = end != null ? end : Instant.now();
        Instant rangeStart = start != null ? start : rangeEnd.minus(30, ChronoUnit.DAYS);
        Timestamp tsStart = Timestamp.from(rangeStart);
        Timestamp tsEnd = Timestamp.from(rangeEnd);

        long totalOrgs = organizationId != null ? 1L : queryLong("SELECT COUNT(*) FROM organizations");
        long activeOrgs = organizationId != null
                ? queryLong("SELECT COUNT(*) FROM organizations WHERE id = ? AND status = 'ACTIVE'", organizationId)
                : queryLong("SELECT COUNT(*) FROM organizations WHERE status = 'ACTIVE'");
        long newOrgs = organizationId != null
                ? queryLong("SELECT COUNT(*) FROM organizations WHERE id = ? AND created_at BETWEEN ? AND ?", organizationId, tsStart, tsEnd)
                : queryLong("SELECT COUNT(*) FROM organizations WHERE created_at BETWEEN ? AND ?", tsStart, tsEnd);

        long activeRecruiters = organizationId != null
                ? queryLong("SELECT COUNT(*) FROM organization_memberships WHERE organization_id = ? AND status = 'ACTIVE'", organizationId)
                : queryLong("SELECT COUNT(*) FROM organization_memberships WHERE status = 'ACTIVE'");

        long activeCandidates = organizationId != null
                ? queryLong("SELECT COUNT(DISTINCT ca.candidate_id) FROM candidate_applications ca JOIN job_postings jp ON ca.job_id = jp.id WHERE jp.organization_id = ?", organizationId)
                : queryLong("SELECT COUNT(DISTINCT u.id) FROM users u JOIN user_roles ur ON u.id = ur.user_id JOIN roles r ON ur.role_id = r.id WHERE r.name = 'STUDENT' AND u.status = 'ACTIVE'");

        long jobsCreated = organizationId != null
                ? queryLong("SELECT COUNT(*) FROM job_postings WHERE organization_id = ? AND created_at BETWEEN ? AND ?", organizationId, tsStart, tsEnd)
                : queryLong("SELECT COUNT(*) FROM job_postings WHERE created_at BETWEEN ? AND ?", tsStart, tsEnd);

        long applications = organizationId != null
                ? queryLong("SELECT COUNT(*) FROM candidate_applications ca JOIN job_postings jp ON ca.job_id = jp.id WHERE jp.organization_id = ? AND ca.applied_at BETWEEN ? AND ?", organizationId, tsStart, tsEnd)
                : queryLong("SELECT COUNT(*) FROM candidate_applications WHERE applied_at BETWEEN ? AND ?", tsStart, tsEnd);

        long interviewsCompleted = queryLong("SELECT COUNT(*) FROM interviews WHERE status = 'COMPLETED' AND updated_at BETWEEN ? AND ?", tsStart, tsEnd);
        long assessments = queryLong("SELECT COUNT(*) FROM assessments");
        long submissions = queryLong("SELECT COUNT(*) FROM code_submissions WHERE created_at BETWEEN ? AND ?", tsStart, tsEnd);

        List<OrganizationSubscription> subs = organizationId != null
                ? subscriptionRepository.findByOrganizationId(organizationId).map(List::of).orElse(List.of())
                : subscriptionRepository.findAll();

        Map<String, Long> dist = new LinkedHashMap<>();
        long cancelled = 0L;
        for (OrganizationSubscription s : subs) {
            String code = s.getPlanCode() != null ? s.getPlanCode() : s.getPlanName();
            dist.merge(code, 1L, Long::sum);
            if ("CANCELLED".equalsIgnoreCase(s.getStatus())) {
                cancelled++;
            }
        }

        List<Invoice> invoices = organizationId != null
                ? invoiceRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId)
                : invoiceRepository.findAll();
        List<Invoice> paidInvoices = invoices.stream()
                .filter(inv -> "PAID".equalsIgnoreCase(inv.getStatus()) && inv.getAmountCents() > 0)
                .toList();
        long verifiedMrrCents = paidInvoices.stream()
                .filter(inv -> inv.getPaidAt() != null && !inv.getPaidAt().isBefore(rangeStart) && !inv.getPaidAt().isAfter(rangeEnd))
                .mapToLong(Invoice::getAmountCents)
                .sum();

        String mrrNote = paidInvoices.isEmpty()
                ? "No verified paid gateway invoices recorded in selected period."
                : "Calculated strictly from verified PAID gateway invoices.";

        Map<String, Long> adoption = new LinkedHashMap<>();
        adoption.put("aiSummaries", queryLong("SELECT COUNT(*) FROM ai_interview_summaries"));
        adoption.put("liveInterviewRooms", queryLong("SELECT COUNT(*) FROM interview_rooms"));
        adoption.put("codingSubmissions", submissions);
        adoption.put("webhooksConfigured", organizationId != null
                ? queryLong("SELECT COUNT(*) FROM webhook_endpoints WHERE organization_id = ?", organizationId)
                : queryLong("SELECT COUNT(*) FROM webhook_endpoints"));
        adoption.put("apiKeysIssued", organizationId != null
                ? queryLong("SELECT COUNT(*) FROM api_keys WHERE organization_id = ? AND revoked = FALSE", organizationId)
                : queryLong("SELECT COUNT(*) FROM api_keys WHERE revoked = FALSE"));

        long aiCalls = queryLong("SELECT COUNT(*) FROM ai_usage_logs WHERE created_at BETWEEN ? AND ?", tsStart, tsEnd);
        long aiTokens = queryLong("SELECT COALESCE(SUM(tokens_used), 0) FROM ai_usage_logs WHERE created_at BETWEEN ? AND ?", tsStart, tsEnd);

        return new CustomerSuccessAnalyticsDto(
                organizationId, rangeStart, rangeEnd,
                totalOrgs, activeOrgs, newOrgs,
                activeRecruiters, activeCandidates, jobsCreated, applications,
                interviewsCompleted, assessments, submissions,
                cancelled, verifiedMrrCents, paidInvoices.size(), mrrNote,
                dist, adoption, aiCalls, aiTokens
        );
    }

    private long queryLong(String sql, Object... args) {
        Long val = jdbcTemplate.queryForObject(sql, Long.class, args);
        return val != null ? val : 0L;
    }
}
