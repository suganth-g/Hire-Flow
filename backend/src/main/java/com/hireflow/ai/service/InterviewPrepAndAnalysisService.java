package com.hireflow.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.ai.entity.InterviewAiAnalysis;
import com.hireflow.ai.entity.InterviewAiPreparation;
import com.hireflow.ai.repository.InterviewAiAnalysisRepository;
import com.hireflow.ai.repository.InterviewAiPreparationRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.interview.entity.Interview;
import com.hireflow.interview.entity.InterviewFeedback;
import com.hireflow.interview.repository.InterviewFeedbackRepository;
import com.hireflow.interview.repository.InterviewRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class InterviewPrepAndAnalysisService {

    private static final Set<String> INTERVIEWER_ROLES = Set.of(
            "ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "TECHNICAL_EVALUATOR", "ADMIN"
    );

    public record PrepRequest(Long organizationId, Long interviewId, String jobRole, String difficulty, String focusTopics) {}
    public record UpdatePrepRequest(Long organizationId, String customQuestionsJson, String interviewerNotes) {}
    public record AnalyzeRequest(Long organizationId, Long interviewId, String candidateResponsesText) {}
    public record ReviewAnalysisRequest(Long organizationId, String editedNotes, String reviewStatus) {}

    public record PrepDto(
            Long id, Long interviewId, Long organizationId, String jobRole, String difficulty,
            String suggestedQuestionsJson, String customQuestionsJson, String interviewerNotes,
            String prepSummary, String createdByEmail, Instant updatedAt
    ) {}

    public record AnalysisDto(
            Long id, Long interviewId, Long organizationId, String summaryText, String conceptCoverage,
            String evidenceCitations, String competencyFeedback, String missingDetails,
            String followupQuestions, String confidenceLevel, String limitationsNote,
            String humanReviewStatus, String reviewedByEmail, String editedNotes, Instant updatedAt
    ) {}

    private final InterviewAiPreparationRepository prepRepo;
    private final InterviewAiAnalysisRepository analysisRepo;
    private final InterviewRepository interviewRepo;
    private final InterviewFeedbackRepository feedbackRepo;
    private final TenantAccessService tenantAccess;
    private final AiOrchestrationService orchestration;
    private final ObjectMapper objectMapper;

    public InterviewPrepAndAnalysisService(
            InterviewAiPreparationRepository prepRepo,
            InterviewAiAnalysisRepository analysisRepo,
            InterviewRepository interviewRepo,
            InterviewFeedbackRepository feedbackRepo,
            TenantAccessService tenantAccess,
            AiOrchestrationService orchestration,
            ObjectMapper objectMapper) {
        this.prepRepo = prepRepo;
        this.analysisRepo = analysisRepo;
        this.interviewRepo = interviewRepo;
        this.feedbackRepo = feedbackRepo;
        this.tenantAccess = tenantAccess;
        this.orchestration = orchestration;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PrepDto generatePreparation(String actorEmail, PrepRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), INTERVIEWER_ROLES);

        Interview interview = interviewRepo.findById(req.interviewId())
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        String role = req.jobRole() != null && !req.jobRole().isBlank() ? req.jobRole().trim() : interview.getTitle();
        String diff = req.difficulty() != null && !req.difficulty().isBlank() ? req.difficulty().trim().toUpperCase(Locale.ROOT) : "MEDIUM";
        String focus = req.focusTopics() != null && !req.focusTopics().isBlank() ? req.focusTopics().trim() : "Architecture, Problem Solving & Collaboration";

        List<Map<String, String>> questions = List.of(
                Map.of("category", "TECHNICAL", "question", "Explain how you would design idempotent REST workflows and database transactions for " + role + ".", "expected", "Idempotency keys, DB constraints, rollback boundaries, retry safety."),
                Map.of("category", "TECHNICAL", "question", "Walk through debugging a slow SQL query and N+1 ORM issue under " + focus + ".", "expected", "EXPLAIN ANALYZE, indexing strategy, projection DTOs, batching."),
                Map.of("category", "BEHAVIORAL", "question", "Describe a time you resolved conflicting technical priorities while protecting production stability.", "expected", "Stakeholder communication, tradeoff clarity, post-mortem follow-through."),
                Map.of("category", "SYSTEM_DESIGN", "question", "Design a multi-tenant notification & background processing service for " + role + ".", "expected", "Tenant scoping, bounded queues, dead-letter handling, observability."),
                Map.of("category", "FOLLOW_UP", "question", "Which single metric would you instrument first to detect silent degradation?", "expected", "Latency percentiles, error rate, queue lag alerts.")
        );

        String defaultJson;
        try {
            defaultJson = objectMapper.writeValueAsString(questions);
        } catch (Exception ex) {
            defaultJson = "[]";
        }

        AiOrchestrationService.OrchestrationResult ai = orchestration.executeTask(
                org.getId(), actor.getId(), actorEmail, "INTERVIEW_PREP", "INTERVIEW_PREP",
                "Role: " + role + " | Difficulty: " + diff + " | Focus: " + focus,
                "Structured " + diff + " interview guide generated for '" + role + "' covering Technical, Behavioral, and System Design probes.");

        InterviewAiPreparation prep = new InterviewAiPreparation();
        prep.setInterviewId(interview.getId());
        prep.setOrganizationId(org.getId());
        prep.setJobRole(role);
        prep.setDifficulty(diff);
        prep.setSuggestedQuestionsJson(defaultJson);
        prep.setCustomQuestionsJson(defaultJson);
        prep.setPrepSummary(ai.output());
        prep.setCreatedByEmail(actorEmail);
        prep = prepRepo.save(prep);

        tenantAccess.recordAudit(org, actorEmail, "AI_INTERVIEW_PREP_GENERATED", "INTERVIEW", String.valueOf(interview.getId()));
        return toPrepDto(prep);
    }

    @Transactional
    public PrepDto updatePreparation(String actorEmail, Long prepId, UpdatePrepRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), INTERVIEWER_ROLES);

        InterviewAiPreparation prep = prepRepo.findByIdAndOrganizationId(prepId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Interview preparation not found in this organization"));

        if (req.customQuestionsJson() != null) prep.setCustomQuestionsJson(req.customQuestionsJson());
        if (req.interviewerNotes() != null) prep.setInterviewerNotes(req.interviewerNotes());
        prep = prepRepo.save(prep);
        tenantAccess.recordAudit(org, actorEmail, "AI_INTERVIEW_PREP_UPDATED", "INTERVIEW_PREP", String.valueOf(prepId));
        return toPrepDto(prep);
    }

    @Transactional(readOnly = true)
    public PrepDto getLatestPreparation(String actorEmail, Long interviewId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), INTERVIEWER_ROLES);

        InterviewAiPreparation prep = prepRepo.findTopByInterviewIdAndOrganizationIdOrderByCreatedAtDesc(interviewId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No interview preparation generated yet for interview #" + interviewId));
        return toPrepDto(prep);
    }

    @Transactional
    public AnalysisDto analyzeResponses(String actorEmail, AnalyzeRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), INTERVIEWER_ROLES);

        Interview interview = interviewRepo.findById(req.interviewId())
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        List<InterviewFeedback> feedbacks = feedbackRepo.findByInterviewIdOrderByCreatedAtDesc(interview.getId());

        StringBuilder evidence = new StringBuilder();
        if (req.candidateResponsesText() != null && !req.candidateResponsesText().isBlank()) {
            evidence.append("[Provided Response Excerpt] ").append(req.candidateResponsesText().trim());
        }
        if (interview.getMeetingNotes() != null && !interview.getMeetingNotes().isBlank()) {
            evidence.append(" | [Interviewer Meeting Notes] ").append(interview.getMeetingNotes().trim());
        }
        if (!feedbacks.isEmpty()) {
            evidence.append(" | [Feedback Records: ").append(feedbacks.size()).append(" entries]");
        }

        if (evidence.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide interview notes or response text before running evidence analysis");
        }

        String text = evidence.toString();
        String lower = text.toLowerCase(Locale.ROOT);
        List<String> covered = new ArrayList<>();
        if (lower.contains("sql") || lower.contains("database") || lower.contains("index")) covered.add("Database & Query Optimization");
        if (lower.contains("api") || lower.contains("rest") || lower.contains("transaction")) covered.add("API & Transaction Design");
        if (lower.contains("test") || lower.contains("security") || lower.contains("auth")) covered.add("Testing & Security Practices");
        if (covered.isEmpty()) covered.add("General Technical Discussion (limited explicit keywords)");

        String deterministicSummary = "Evidence-grounded synthesis for '" + interview.getTitle() + "': Observed coverage across "
                + String.join(", ", covered) + ". Human interviewer verification required.";

        AiOrchestrationService.OrchestrationResult ai = orchestration.executeTask(
                org.getId(), actor.getId(), actorEmail, "INTERVIEW_ANALYSIS", "INTERVIEW_ANALYSIS",
                text, deterministicSummary);

        InterviewAiAnalysis analysis = new InterviewAiAnalysis();
        analysis.setInterviewId(interview.getId());
        analysis.setOrganizationId(org.getId());
        analysis.setSummaryText(ai.output());
        analysis.setConceptCoverage(String.join(", ", covered));
        analysis.setEvidenceCitations(text.length() > 800 ? text.substring(0, 800) + "..." : text);
        analysis.setCompetencyFeedback("Structured Competency Notes: Verify architectural depth, error-handling assumptions, and edge-case reasoning against rubric.");
        analysis.setMissingDetails(text.length() < 120
                ? "Limited source transcript/notes (<120 chars); collect concrete scalability and failure-recovery examples."
                : "Confirm production trade-offs and ownership boundaries in follow-up review.");
        analysis.setFollowupQuestions("1) How did you measure correctness after deployment? 2) What failure mode was hardest to reproduce?");
        analysis.setConfidenceLevel(text.length() >= 200 ? "MEDIUM_HIGH" : "LOW_LIMITED_SOURCE");
        analysis.setLimitationsNote("Decision-support only: Derived strictly from recorded interview text. Does NOT assess emotion, honesty, personality, or issue hiring decisions.");
        analysis.setHumanReviewStatus("PENDING_HUMAN_REVIEW");
        analysis = analysisRepo.save(analysis);

        tenantAccess.recordAudit(org, actorEmail, "AI_INTERVIEW_ANALYSIS_CREATED", "INTERVIEW_ANALYSIS", String.valueOf(analysis.getId()));
        return toAnalysisDto(analysis);
    }

    @Transactional
    public AnalysisDto reviewAnalysis(String actorEmail, Long analysisId, ReviewAnalysisRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), INTERVIEWER_ROLES);

        InterviewAiAnalysis analysis = analysisRepo.findByIdAndOrganizationId(analysisId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Interview analysis not found in this organization"));
        if (req.editedNotes() != null) analysis.setEditedNotes(req.editedNotes().trim());
        analysis.setHumanReviewStatus(req.reviewStatus() != null && !req.reviewStatus().isBlank()
                ? req.reviewStatus().trim().toUpperCase(Locale.ROOT) : "APPROVED_BY_INTERVIEWER");
        analysis.setReviewedByEmail(actorEmail);
        analysis = analysisRepo.save(analysis);

        orchestration.recordApproval(org.getId(), null, "INTERVIEW_ANALYSIS", String.valueOf(analysisId),
                true, actorEmail, req.editedNotes());
        return toAnalysisDto(analysis);
    }

    @Transactional(readOnly = true)
    public List<AnalysisDto> listAnalyses(String actorEmail, Long interviewId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), INTERVIEWER_ROLES);
        return analysisRepo.findByInterviewIdAndOrganizationIdOrderByCreatedAtDesc(interviewId, org.getId())
                .stream().map(this::toAnalysisDto).toList();
    }

    private PrepDto toPrepDto(InterviewAiPreparation p) {
        return new PrepDto(p.getId(), p.getInterviewId(), p.getOrganizationId(), p.getJobRole(), p.getDifficulty(),
                p.getSuggestedQuestionsJson(), p.getCustomQuestionsJson(), p.getInterviewerNotes(),
                p.getPrepSummary(), p.getCreatedByEmail(), p.getUpdatedAt());
    }

    private AnalysisDto toAnalysisDto(InterviewAiAnalysis a) {
        return new AnalysisDto(a.getId(), a.getInterviewId(), a.getOrganizationId(), a.getSummaryText(),
                a.getConceptCoverage(), a.getEvidenceCitations(), a.getCompetencyFeedback(),
                a.getMissingDetails(), a.getFollowupQuestions(), a.getConfidenceLevel(),
                a.getLimitationsNote(), a.getHumanReviewStatus(), a.getReviewedByEmail(),
                a.getEditedNotes(), a.getUpdatedAt());
    }
}
