package com.hireflow.ai.service;

import com.hireflow.ai.entity.CodingAiAnalysis;
import com.hireflow.ai.repository.CodingAiAnalysisRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.coding.entity.CodeSubmission;
import com.hireflow.coding.entity.CodingProblem;
import com.hireflow.coding.entity.ProblemTestCase;
import com.hireflow.coding.repository.CodeSubmissionRepository;
import com.hireflow.coding.repository.CodingProblemRepository;
import com.hireflow.coding.repository.ProblemTestCaseRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
public class CodingAiAssistantService {

    private static final Set<String> EVALUATOR_ROLES = Set.of(
            "ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "TECHNICAL_EVALUATOR", "ADMIN"
    );

    public record DraftChallengeRequest(Long organizationId, String topic, String difficulty, String targetRole) {}
    public record AssistCodeRequest(Long organizationId, Long problemId, Long submissionId, String language, String sourceCode, String mode) {}

    public record ChallengeDraftDto(
            String title,
            String difficulty,
            String topic,
            String description,
            String constraints,
            String samplePublicTestCase,
            String edgeCasesToVerify,
            String evaluationRubric
    ) {}

    public record CodingAssistDto(
            Long id,
            Long problemId,
            Long submissionId,
            String analysisType,
            String explanation,
            String timeComplexity,
            String spaceComplexity,
            String debuggingHints,
            String testCaseSuggestions,
            String edgeCases,
            boolean hiddenTestsProtected,
            Instant createdAt
    ) {}

    private final CodingAiAnalysisRepository analysisRepo;
    private final CodingProblemRepository problemRepo;
    private final ProblemTestCaseRepository testCaseRepo;
    private final CodeSubmissionRepository submissionRepo;
    private final TenantAccessService tenantAccess;
    private final AiOrchestrationService orchestration;

    public CodingAiAssistantService(
            CodingAiAnalysisRepository analysisRepo,
            CodingProblemRepository problemRepo,
            ProblemTestCaseRepository testCaseRepo,
            CodeSubmissionRepository submissionRepo,
            TenantAccessService tenantAccess,
            AiOrchestrationService orchestration) {
        this.analysisRepo = analysisRepo;
        this.problemRepo = problemRepo;
        this.testCaseRepo = testCaseRepo;
        this.submissionRepo = submissionRepo;
        this.tenantAccess = tenantAccess;
        this.orchestration = orchestration;
    }

    @Transactional
    public ChallengeDraftDto generateChallengeDraft(String actorEmail, DraftChallengeRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), EVALUATOR_ROLES);

        String topic = req.topic() != null && !req.topic().isBlank() ? req.topic().trim() : "Algorithms & Data Structures";
        String diff = req.difficulty() != null && !req.difficulty().isBlank() ? req.difficulty().trim().toUpperCase(Locale.ROOT) : "MEDIUM";
        String role = req.targetRole() != null && !req.targetRole().isBlank() ? req.targetRole().trim() : "Backend Engineer";

        String fallback = "Given a stream of events for a " + role + " workload, compute balanced throughput windows using " + topic + ".";
        AiOrchestrationService.OrchestrationResult ai = orchestration.executeTask(
                org.getId(), actor.getId(), actorEmail, "CODING_DRAFT", "CODING_ASSISTANT",
                "Generate coding draft for topic=" + topic + ", difficulty=" + diff + ", role=" + role,
                fallback);

        return new ChallengeDraftDto(
                topic + " Production Challenge (" + diff + ")",
                diff,
                topic,
                ai.output(),
                "1 <= N <= 10^5, Time Limit: 2000ms, Memory Limit: 256MB",
                "Input: n=4, items=[2,7,11,15], target=9 | Public Output: [0,1]",
                "Empty input, single element, duplicate values, negative numbers, max bounds.",
                "Correctness (50%), Optimal Time/Space Complexity (30%), Edge-case Safety & Code Clarity (20%)."
        );
    }

    @Transactional
    public CodingAssistDto assistOnCode(String actorEmail, AssistCodeRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Long orgId = null;
        boolean isEvaluator;
        if (req.organizationId() != null) {
            Organization org = tenantAccess.requireMemberOrAuditedAdmin(actor, req.organizationId(), "Coding AI assist");
            orgId = org.getId();
            isEvaluator = hasEvaluatorRole(actor, orgId);
        } else {
            var memberships = tenantAccess.getActiveMemberships(actor.getId());
            if (!memberships.isEmpty()) {
                orgId = memberships.get(0).getOrganization().getId();
                isEvaluator = hasEvaluatorRole(actor, orgId);
            } else {
                isEvaluator = tenantAccess.isPlatformAdmin(actor);
            }
        }

        CodingProblem problem = req.problemId() != null
                ? problemRepo.findById(req.problemId()).orElseThrow(() -> new ResourceNotFoundException("Problem not found"))
                : null;
        CodeSubmission submission = req.submissionId() != null
                ? submissionRepo.findById(req.submissionId()).orElseThrow(() -> new ResourceNotFoundException("Submission not found"))
                : null;

        if (submission != null && !isEvaluator && !Objects.equals(submission.getUser().getId(), actor.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You may only request AI hints on your own submission");
        }
        if (submission != null && problem == null) {
            problem = submission.getProblem();
        }

        String code = req.sourceCode() != null && !req.sourceCode().isBlank()
                ? req.sourceCode()
                : (submission != null ? submission.getSourceCode() : "");
        String mode = req.mode() != null && !req.mode().isBlank() ? req.mode().trim().toUpperCase(Locale.ROOT) : "HINTS_AND_COMPLEXITY";
        if ("INTERVIEWER_REPORT".equals(mode) && !isEvaluator) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only authorized evaluators may generate interviewer coding reports");
        }

        // Security rule: NEVER include hidden (non-public) test cases in prompt or response
        List<ProblemTestCase> publicTests = problem != null
                ? testCaseRepo.findByProblemIdAndIsPublicTrue(problem.getId())
                : List.of();
        String publicTestSummary = publicTests.isEmpty()
                ? "Public examples only (hidden evaluation suite intentionally withheld)."
                : "Public cases checked (" + publicTests.size() + " visible examples; hidden evaluation tests protected).";

        ComplexityEstimate complexity = estimateComplexity(code);
        String fallbackExplanation = buildSafeExplanation(problem, submission, mode, code, isEvaluator);

        AiOrchestrationService.OrchestrationResult ai = orchestration.executeTask(
                orgId, actor.getId(), actorEmail, "CODING_ASSISTANT_" + mode, "CODING_ASSISTANT",
                "Mode=" + mode + " | Problem=" + (problem != null ? problem.getTitle() : "Custom")
                        + " | Lang=" + (req.language() != null ? req.language() : "auto")
                        + " | CodeLen=" + code.length(),
                fallbackExplanation);

        CodingAiAnalysis saved = new CodingAiAnalysis();
        saved.setOrganizationId(orgId);
        saved.setUserId(actor.getId());
        saved.setProblemId(problem != null ? problem.getId() : null);
        saved.setSubmissionId(submission != null ? submission.getId() : null);
        saved.setAnalysisType(mode);
        saved.setExplanation(ai.output());
        saved.setTimeComplexity(complexity.time());
        saved.setSpaceComplexity(complexity.space());
        saved.setDebuggingHints("1. Verify loop boundaries and null/empty collections. 2. Check integer overflow on large constraints. 3. Test using custom sample cases without modifying hidden evaluation behavior.");
        saved.setTestCaseSuggestions(publicTestSummary);
        saved.setEdgeCases("Minimum boundary (n=0/1), sorted/reverse-sorted input, duplicate keys, maximum constraint size.");
        saved.setHiddenTestsProtected(true);
        saved = analysisRepo.save(saved);

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<CodingAssistDto> myHistory(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        if (orgId != null) {
            tenantAccess.requireMemberOrAuditedAdmin(actor, orgId, "Coding AI history");
        }
        return analysisRepo.findByUserIdOrderByCreatedAtDesc(actor.getId()).stream()
                .filter(a -> orgId == null || Objects.equals(a.getOrganizationId(), orgId))
                .map(this::toDto)
                .toList();
    }

    private String buildSafeExplanation(CodingProblem problem, CodeSubmission sub, String mode, String code, boolean isEvaluator) {
        String pTitle = problem != null ? problem.getTitle() : "Coding Task";
        if ("INTERVIEWER_REPORT".equals(mode) && isEvaluator && sub != null) {
            return String.format(
                    "Interviewer Technical Summary for '%s': Deterministic Judge Verdict = %s (%d/%d tests passed, %dms). Focus evaluation on algorithmic approach and boundary guards.",
                    pTitle, sub.getVerdict(), sub.getPassedCases(), sub.getTotalCases(),
                    sub.getExecutionTimeMs() != null ? sub.getExecutionTimeMs() : 0L);
        }
        return String.format(
                "Conceptual guidance for '%s': Break the problem into invariant state transitions and verify time/space bounds (%d chars reviewed). Hidden test cases remain strictly protected.",
                pTitle, code.length());
    }

    private ComplexityEstimate estimateComplexity(String code) {
        if (code == null || code.isBlank()) {
            return new ComplexityEstimate("O(1) baseline", "O(1) baseline");
        }
        long loopCount = code.lines()
                .filter(l -> l.contains("for ") || l.contains("for(") || l.contains("while ") || l.contains("while("))
                .count();
        String time = loopCount >= 2 ? "O(n^2) heuristic (nested/multiple loops detected)"
                : (loopCount == 1 ? "O(n) heuristic (single pass loop detected)" : "O(1) heuristic");
        boolean allocatesCollection = code.contains("HashMap") || code.contains("ArrayList") || code.contains("dict") || code.contains("new int[");
        String space = allocatesCollection ? "O(n) auxiliary structure detected" : "O(1) auxiliary space";
        return new ComplexityEstimate(time, space);
    }

    private boolean hasEvaluatorRole(User user, Long orgId) {
        if (tenantAccess.isPlatformAdmin(user)) return true;
        return tenantAccess.getActiveMemberships(user.getId()).stream()
                .anyMatch(m -> Objects.equals(m.getOrganization().getId(), orgId) && EVALUATOR_ROLES.contains(m.getRole()));
    }

    private CodingAssistDto toDto(CodingAiAnalysis a) {
        return new CodingAssistDto(
                a.getId(), a.getProblemId(), a.getSubmissionId(), a.getAnalysisType(),
                a.getExplanation(), a.getTimeComplexity(), a.getSpaceComplexity(),
                a.getDebuggingHints(), a.getTestCaseSuggestions(), a.getEdgeCases(),
                a.isHiddenTestsProtected(), a.getCreatedAt()
        );
    }

    private record ComplexityEstimate(String time, String space) {}
}
