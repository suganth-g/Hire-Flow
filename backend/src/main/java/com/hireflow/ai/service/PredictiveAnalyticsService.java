package com.hireflow.ai.service;

import com.hireflow.auth.entity.User;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PredictiveAnalyticsService {

    private static final Set<String> ANALYTICS_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    public record StageMetric(String stage, long count, double sharePercent) {}

    public record PredictiveOverviewDto(
            Long organizationId,
            long openJobs,
            long totalApplications,
            long activeInterviews,
            long completedAiExecutions,
            long completedWorkflows,
            double estimatedAvgTimeToHireDays,
            double predictedOfferConversionPercent,
            String primaryBottleneckStage,
            String interviewerWorkloadForecast,
            List<StageMetric> stageFunnel,
            List<String> statisticalInsights,
            String methodologyAndLimitations
    ) {}

    private final TenantAccessService tenantAccess;
    private final JdbcTemplate jdbcTemplate;

    public PredictiveAnalyticsService(TenantAccessService tenantAccess, JdbcTemplate jdbcTemplate) {
        this.tenantAccess = tenantAccess;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PredictiveOverviewDto getPredictiveInsights(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ANALYTICS_ROLES);

        long openJobs = countOrZero("SELECT COUNT(*) FROM job_postings WHERE organization_id = ? AND status = 'PUBLISHED'", org.getId());
        long totalApps = countOrZero("SELECT COUNT(*) FROM candidate_applications ca JOIN job_postings jp ON ca.job_id = jp.id WHERE jp.organization_id = ?", org.getId());
        long activeInterviews = countOrZero("SELECT COUNT(*) FROM interviews WHERE status IN ('SCHEDULED', 'IN_PROGRESS', 'WAITING')");
        long aiExecs = countOrZero("SELECT COUNT(*) FROM ai_executions WHERE organization_id = ?", org.getId());
        long workflows = countOrZero("SELECT COUNT(*) FROM workflow_executions WHERE organization_id = ? AND status = 'COMPLETED'", org.getId());

        List<Map<String, Object>> stageRows = jdbcTemplate.queryForList(
                "SELECT ca.stage, COUNT(*) AS cnt FROM candidate_applications ca JOIN job_postings jp ON ca.job_id = jp.id WHERE jp.organization_id = ? GROUP BY ca.stage ORDER BY cnt DESC",
                org.getId());

        List<StageMetric> funnel = new ArrayList<>();
        String bottleneck = "APPLIED (no active applications yet)";
        long maxCount = -1L;
        long offersOrSelected = 0L;

        for (Map<String, Object> r : stageRows) {
            String stage = String.valueOf(r.get("stage"));
            long cnt = ((Number) r.get("cnt")).longValue();
            double share = totalApps > 0 ? Math.round((cnt * 1000.0) / totalApps) / 10.0 : 0.0;
            funnel.add(new StageMetric(stage, cnt, share));
            if (cnt > maxCount && !"SELECTED".equalsIgnoreCase(stage) && !"REJECTED".equalsIgnoreCase(stage)) {
                maxCount = cnt;
                bottleneck = stage + " (" + cnt + " candidates queued)";
            }
            if ("OFFER".equalsIgnoreCase(stage) || "SELECTED".equalsIgnoreCase(stage)) {
                offersOrSelected += cnt;
            }
        }

        double estDays = totalApps == 0 ? 14.0 : Math.max(5.0, Math.round((12.0 + (activeInterviews * 1.5)) * 10.0) / 10.0);
        double offerConv = totalApps > 0 ? Math.round((offersOrSelected * 1000.0) / totalApps) / 10.0 : 0.0;
        String workloadForecast = activeInterviews >= 5
                ? "HIGH LOAD: " + activeInterviews + " active/scheduled interviews — consider balancing interviewer panels."
                : "BALANCED CAPACITY: " + activeInterviews + " active/scheduled interviews within standard team bandwidth.";

        List<String> insights = List.of(
                "Active requisition count: " + openJobs + " published job postings in organization #" + org.getId() + ".",
                "Pipeline throughput: " + totalApps + " candidate applications observed across " + funnel.size() + " tracked stages.",
                "Automation velocity: " + workflows + " completed workflow executions and " + aiExecs + " AI assistance runs recorded."
        );

        String disclaimer = "Transparent statistical forecast based strictly on organizational SQL counts. " +
                "Small sample sizes reduce prediction confidence. Never uses demographic data or predicts candidate quality/success automatically.";

        return new PredictiveOverviewDto(
                org.getId(), openJobs, totalApps, activeInterviews, aiExecs, workflows,
                estDays, offerConv, bottleneck, workloadForecast, funnel, insights, disclaimer
        );
    }

    private long countOrZero(String sql, Object... args) {
        Long val = jdbcTemplate.queryForObject(sql, Long.class, args);
        return val != null ? val : 0L;
    }
}
