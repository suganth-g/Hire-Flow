package com.hireflow.ai.service;

import com.hireflow.ai.entity.*;
import com.hireflow.ai.repository.*;
import com.hireflow.auth.entity.User;
import com.hireflow.coding.entity.CodeSubmission;
import com.hireflow.coding.repository.CodeSubmissionRepository;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.interview.entity.Interview;
import com.hireflow.interview.repository.InterviewRepository;
import com.hireflow.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class AiIntelligenceService {

    public record SummaryDto(Long id, Long interviewId, int version, String overview, String topicsDiscussed, String technicalStrengths, String improvementAreas, String recommendedNextSteps, boolean aiGenerated, Instant createdAt) {}
    public record CodeAnalysisDto(Long id, Long submissionId, String codeQualitySummary, String timeComplexity, String spaceComplexity, String testAnalysis, String suggestedImprovements, boolean aiGenerated) {}
    public record GenerateQuestionRequest(String jobRole, String topic, String difficulty, String language) {}
    public record QuestionDto(Long id, String jobRole, String topic, String difficulty, String title, String description, String expectedAnswer, String evaluationRubric, Instant createdAt) {}

    private final AiGatewayService aiGateway;
    private final AiInterviewSummaryRepository summaryRepository;
    private final AiCodeAnalysisRepository codeAnalysisRepository;
    private final AiGeneratedQuestionRepository questionRepository;
    private final InterviewRepository interviewRepository;
    private final CodeSubmissionRepository submissionRepository;
    private final UserService userService;

    public AiIntelligenceService(
            AiGatewayService aiGateway,
            AiInterviewSummaryRepository summaryRepository,
            AiCodeAnalysisRepository codeAnalysisRepository,
            AiGeneratedQuestionRepository questionRepository,
            InterviewRepository interviewRepository,
            CodeSubmissionRepository submissionRepository,
            UserService userService) {
        this.aiGateway = aiGateway;
        this.summaryRepository = summaryRepository;
        this.codeAnalysisRepository = codeAnalysisRepository;
        this.questionRepository = questionRepository;
        this.interviewRepository = interviewRepository;
        this.submissionRepository = submissionRepository;
        this.userService = userService;
    }

    public boolean isProviderConfigured() {
        return aiGateway.isConfigured();
    }

    @Transactional
    public SummaryDto generateInterviewSummary(String email, Long interviewId) {
        User user = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));

        int nextVersion = summaryRepository.findByInterviewIdOrderByVersionDesc(interviewId).size() + 1;
        String prompt = "Summarize interview: " + interview.getTitle() + ". Notes: " + (interview.getMeetingNotes() != null ? interview.getMeetingNotes() : "None");
        String aiOverview = aiGateway.complete(
                "You are an objective technical interview assistant. Never invent facts.",
                prompt,
                "AI-assisted summary for '" + interview.getTitle() + "' (Status: " + interview.getStatus() + "). " +
                        (aiGateway.isConfigured() ? "" : "External LLM key (AI_API_KEY) not configured; showing structured metadata summary.")
        );

        AiInterviewSummary s = new AiInterviewSummary();
        s.setInterview(interview);
        s.setVersion(nextVersion);
        s.setOverview(aiOverview);
        s.setTopicsDiscussed(interview.getDescription() != null ? interview.getDescription() : "Technical & Problem Solving");
        s.setTechnicalStrengths("Based on available interview notes: " + (interview.getMeetingNotes() != null ? interview.getMeetingNotes() : "Pending interviewer notes"));
        s.setImprovementAreas("Review edge-case handling and complexity trade-offs.");
        s.setRecommendedNextSteps("Proceed to human interviewer review.");
        s.setAiGenerated(true);
        s.setEditedBy(user);
        s = summaryRepository.save(s);

        return toSummaryDto(s);
    }

    @Transactional(readOnly = true)
    public List<SummaryDto> getInterviewSummaries(Long interviewId) {
        return summaryRepository.findByInterviewIdOrderByVersionDesc(interviewId).stream()
                .map(this::toSummaryDto)
                .toList();
    }

    @Transactional
    public CodeAnalysisDto analyzeSubmission(Long submissionId) {
        CodeSubmission sub = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found"));

        return codeAnalysisRepository.findBySubmissionId(submissionId)
                .map(this::toAnalysisDto)
                .orElseGet(() -> {
                    String deterministicTests = "Deterministic Verdict: " + sub.getVerdict() +
                            " (" + sub.getPassedCases() + "/" + sub.getTotalCases() + " test cases passed, " + sub.getExecutionTimeMs() + "ms).";
                    String aiQuality = aiGateway.complete(
                            "You are a senior code reviewer. Analyze code quality and complexity.",
                            "Language: " + sub.getLanguage().getName() + "\nCode:\n" + sub.getSourceCode(),
                            "Code length: " + sub.getSourceCode().length() + " chars in " + sub.getLanguage().getName() + ". " + deterministicTests
                    );

                    AiCodeAnalysis analysis = new AiCodeAnalysis();
                    analysis.setSubmission(sub);
                    analysis.setCodeQualitySummary(aiQuality);
                    analysis.setTimeComplexity(sub.getProblem().getTimeComplexity() != null ? sub.getProblem().getTimeComplexity() : "O(n)");
                    analysis.setSpaceComplexity(sub.getProblem().getSpaceComplexity() != null ? sub.getProblem().getSpaceComplexity() : "O(n)");
                    analysis.setTestAnalysis(deterministicTests);
                    analysis.setSuggestedImprovements("Ensure boundary conditions and null/empty inputs are handled.");
                    analysis.setAiGenerated(true);
                    return toAnalysisDto(codeAnalysisRepository.save(analysis));
                });
    }

    @Transactional
    public QuestionDto generateQuestion(String email, GenerateQuestionRequest req) {
        User user = userService.getAuthenticatedUser(email);
        String role = req.jobRole() != null ? req.jobRole() : "Software Engineer";
        String topic = req.topic() != null ? req.topic() : "Data Structures";
        String diff = req.difficulty() != null ? req.difficulty().toUpperCase() : "MEDIUM";
        String lang = req.language() != null ? req.language() : "Java";

        String aiDesc = aiGateway.complete(
                "Generate a concise technical interview question.",
                "Role: " + role + ", Topic: " + topic + ", Difficulty: " + diff + ", Language: " + lang,
                "Design and implement a " + diff.toLowerCase() + " " + topic + " solution in " + lang + " suitable for a " + role + " candidate."
        );

        AiGeneratedQuestion q = new AiGeneratedQuestion();
        q.setJobRole(role);
        q.setTopic(topic);
        q.setDifficulty(diff);
        q.setTitle(topic + " (" + diff + ") for " + role);
        q.setDescription(aiDesc);
        q.setExpectedAnswer("Reference solution should demonstrate optimal time/space complexity and clean " + lang + " idioms.");
        q.setEvaluationRubric("1. Correctness (40%) 2. Complexity (30%) 3. Code Clarity & Edge Cases (30%)");
        q.setCreatedBy(user);
        q = questionRepository.save(q);

        return new QuestionDto(q.getId(), q.getJobRole(), q.getTopic(), q.getDifficulty(), q.getTitle(), q.getDescription(), q.getExpectedAnswer(), q.getEvaluationRubric(), q.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<QuestionDto> listGeneratedQuestions() {
        return questionRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(q -> new QuestionDto(q.getId(), q.getJobRole(), q.getTopic(), q.getDifficulty(), q.getTitle(), q.getDescription(), q.getExpectedAnswer(), q.getEvaluationRubric(), q.getCreatedAt()))
                .toList();
    }

    private SummaryDto toSummaryDto(AiInterviewSummary s) {
        return new SummaryDto(s.getId(), s.getInterview().getId(), s.getVersion(), s.getOverview(), s.getTopicsDiscussed(), s.getTechnicalStrengths(), s.getImprovementAreas(), s.getRecommendedNextSteps(), s.isAiGenerated(), s.getCreatedAt());
    }

    private CodeAnalysisDto toAnalysisDto(AiCodeAnalysis a) {
        return new CodeAnalysisDto(a.getId(), a.getSubmission().getId(), a.getCodeQualitySummary(), a.getTimeComplexity(), a.getSpaceComplexity(), a.getTestAnalysis(), a.getSuggestedImprovements(), a.isAiGenerated());
    }
}
