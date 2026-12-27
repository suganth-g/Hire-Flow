package com.hireflow.workflow.service;

import com.hireflow.common.exception.ApiException;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.ConditionRuleDto;
import com.hireflow.workflow.entity.WorkflowAuditEvent;
import com.hireflow.workflow.repository.WorkflowAuditEventRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Enforces workflow security invariants:
 * - Restricted, validated condition allow-list (never executes arbitrary scripts/SpEL)
 * - Strict prohibition on automated final hire/reject decisions
 * - Safe template variable escaping and audit trail recording
 */
@Service
public class WorkflowGovernanceService {

    public static final Set<String> ALLOWED_NODE_TYPES = Set.of(
            "START",
            "APPLICATION_RECEIVED",
            "RESUME_REVIEW",
            "ELIGIBILITY_CHECK",
            "RECRUITER_SCREENING",
            "CODING_ASSESSMENT",
            "TECHNICAL_INTERVIEW",
            "HR_INTERVIEW",
            "HIRING_MANAGER_REVIEW",
            "APPROVAL",
            "OFFER_PREPARATION",
            "MANUAL_DECISION",
            "NOTIFICATION",
            "END"
    );

    public static final Set<String> ALLOWED_CONDITION_FIELDS = Set.of(
            "application.stage",
            "candidate.skillsCount",
            "candidate.experienceYears",
            "match.score",
            "assessment.passed",
            "assessment.score",
            "interview.rating",
            "interview.feedbackCount",
            "job.department",
            "job.employmentType",
            "job.vacancies"
    );

    public static final Set<String> ALLOWED_OPERATORS = Set.of(
            "EQUALS", "NOT_EQUALS", "IN", "GREATER_THAN", "GREATER_THAN_OR_EQUAL", "LESS_THAN", "CONTAINS"
    );

    public static final Set<String> ALLOWED_RULE_ACTIONS = Set.of(
            "CREATE_TASK",
            "ASSIGN_REVIEWER",
            "ASSIGN_ASSESSMENT",
            "SCHEDULE_INTERVIEW",
            "NOTIFY_TEAM",
            "NOTIFY_CANDIDATE",
            "CREATE_APPROVAL_REQUEST",
            "ESCALATE",
            "PREPARE_OFFER_PACKET"
    );

    private static final Pattern UNSAFE_EXPR_PATTERN = Pattern.compile(
            "(?i)(<script|javascript:|\\$\\{|#\\{|T\\(|java\\.lang|Runtime\\.|ProcessBuilder|eval\\(|Function\\()",
            Pattern.CASE_INSENSITIVE
    );

    private final WorkflowAuditEventRepository auditRepo;

    public WorkflowGovernanceService(WorkflowAuditEventRepository auditRepo) {
        this.auditRepo = auditRepo;
    }

    @Transactional
    public void recordAudit(
            Long orgId, String actorEmail, String category,
            String eventType, String resourceType, String resourceId,
            String severity, String details) {
        WorkflowAuditEvent evt = new WorkflowAuditEvent();
        evt.setOrganizationId(orgId);
        evt.setActorEmail(actorEmail != null ? actorEmail : "system@hireflow.local");
        evt.setCategory(category);
        evt.setEventType(eventType);
        evt.setResourceType(resourceType);
        evt.setResourceId(resourceId);
        evt.setSeverity(severity != null ? severity : "INFO");
        evt.setDetails(details != null ? details : "");
        auditRepo.save(evt);
    }

    public String validateNodeType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Workflow node type is required");
        }
        String norm = rawType.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_NODE_TYPES.contains(norm)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported workflow node type: " + norm);
        }
        return norm;
    }

    public void validateRuleAction(String rawAction) {
        if (rawAction == null || rawAction.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rule actionType is required");
        }
        String norm = rawAction.trim().toUpperCase(Locale.ROOT);
        if (norm.contains("AUTO_REJECT") || norm.contains("AUTO_HIRE") || norm.equals("REJECT_CANDIDATE") || norm.equals("HIRE_CANDIDATE")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Automated final hiring or rejection decisions are prohibited; use MANUAL_DECISION or APPROVAL instead");
        }
        if (!ALLOWED_RULE_ACTIONS.contains(norm)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported workflow rule actionType: " + norm);
        }
    }

    public void validateCondition(Long orgId, String actorEmail, String field, String operator, String value) {
        if ((field == null || field.isBlank()) && (operator == null || operator.isBlank()) && (value == null || value.isBlank())) {
            return;
        }
        if (field == null || !ALLOWED_CONDITION_FIELDS.contains(field.trim())) {
            if (orgId != null) {
                recordAudit(orgId, actorEmail, "SECURITY", "UNSAFE_CONDITION_REJECTED", "WORKFLOW_RULE", null,
                        "WARN", "Rejected non-allowlisted condition field: " + field);
            }
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Unsupported workflow condition field '" + field + "'. Only allowlisted safe fields are permitted.");
        }
        if (operator == null || !ALLOWED_OPERATORS.contains(operator.trim().toUpperCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported workflow condition operator: " + operator);
        }
        if (value != null && UNSAFE_EXPR_PATTERN.matcher(value).find()) {
            if (orgId != null) {
                recordAudit(orgId, actorEmail, "SECURITY", "EXPRESSION_INJECTION_BLOCKED", "WORKFLOW_RULE", null,
                        "CRITICAL", "Blocked unsafe script pattern in workflow condition value");
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsafe expression syntax detected in condition value");
        }
    }

    public void validateConditionList(Long orgId, String actorEmail, List<ConditionRuleDto> rules) {
        if (rules == null) {
            return;
        }
        for (ConditionRuleDto r : rules) {
            validateCondition(orgId, actorEmail, r.field(), r.operator(), r.value());
        }
    }

    public boolean evaluateCondition(String field, String operator, String expectedValue, Map<String, Object> context) {
        if (field == null || field.isBlank() || operator == null || operator.isBlank()) {
            return true;
        }
        Object actualObj = context != null ? context.get(field) : null;
        if (actualObj == null && context != null) {
            String flatKey = field.replace('.', '_');
            actualObj = context.get(flatKey);
        }
        if (actualObj == null) {
            return false;
        }
        String actualStr = String.valueOf(actualObj).trim();
        String op = operator.trim().toUpperCase(Locale.ROOT);
        String expStr = expectedValue != null ? expectedValue.trim() : "";

        return switch (op) {
            case "EQUALS" -> actualStr.equalsIgnoreCase(expStr);
            case "NOT_EQUALS" -> !actualStr.equalsIgnoreCase(expStr);
            case "CONTAINS" -> actualStr.toLowerCase(Locale.ROOT).contains(expStr.toLowerCase(Locale.ROOT));
            case "IN" -> Arrays.stream(expStr.split(","))
                    .map(String::trim)
                    .anyMatch(v -> v.equalsIgnoreCase(actualStr));
            case "GREATER_THAN" -> parseDouble(actualStr) > parseDouble(expStr);
            case "GREATER_THAN_OR_EQUAL" -> parseDouble(actualStr) >= parseDouble(expStr);
            case "LESS_THAN" -> parseDouble(actualStr) < parseDouble(expStr);
            default -> false;
        };
    }

    public void assertSafeText(String label, String text) {
        if (text != null && UNSAFE_EXPR_PATTERN.matcher(text).find()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsafe script or injection syntax detected in " + label);
        }
    }

    public String sanitizeVariableValue(String value) {
        if (value == null) return "";
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public String toSlug(String raw) {
        String base = raw.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        return base.isBlank() ? "workflow-" + UUID.randomUUID().toString().substring(0, 8) : base;
    }

    private double parseDouble(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException ex) {
            return 0.0;
        }
    }
}
