package com.hireflow.assessment.service;

import com.hireflow.assessment.entity.*;
import com.hireflow.assessment.repository.*;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.user.service.UserService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Service
public class AssessmentService {

    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("Java", "Python", "C", "C++", "JavaScript");

    public record AssessmentSummaryDto(
            Long id, String title, String description, String difficulty,
            String topic, int durationMinutes, String supportedLanguages, String status
    ) {}

    public record TestCaseDto(Long id, String inputData, String expectedOutput, boolean sample) {}

    public record QuestionDto(
            Long id, String title, String description, String inputExample,
            String outputExample, String constraints, int points, List<TestCaseDto> sampleTestCases
    ) {}

    public record AssessmentDetailDto(
            Long id, String title, String description, String difficulty,
            String topic, int durationMinutes, String supportedLanguages, List<QuestionDto> questions
    ) {}

    public record SubmitCodeRequest(
            @NotNull Long questionId,
            @NotBlank String language,
            @NotBlank String sourceCode,
            Integer timeSpentSeconds
    ) {}

    public record SubmissionDto(
            Long id, Long assessmentId, String assessmentTitle, Long questionId,
            String language, String status, int score, int passedCases,
            int totalCases, Long executionTimeMs, Integer timeSpentSeconds, Instant createdAt
    ) {}

    public record LeaderboardEntryDto(
            Long userId, String fullName, String assessmentTitle,
            String language, int score, Long executionTimeMs
    ) {}

    private final AssessmentRepository assessmentRepository;
    private final QuestionRepository questionRepository;
    private final TestCaseRepository testCaseRepository;
    private final SubmissionRepository submissionRepository;
    private final SubmissionResultRepository submissionResultRepository;
    private final CodeExecutionGateway codeExecutionGateway;
    private final UserService userService;
    private final NotificationService notificationService;

    public AssessmentService(
            AssessmentRepository assessmentRepository,
            QuestionRepository questionRepository,
            TestCaseRepository testCaseRepository,
            SubmissionRepository submissionRepository,
            SubmissionResultRepository submissionResultRepository,
            CodeExecutionGateway codeExecutionGateway,
            UserService userService,
            NotificationService notificationService) {
        this.assessmentRepository = assessmentRepository;
        this.questionRepository = questionRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.submissionResultRepository = submissionResultRepository;
        this.codeExecutionGateway = codeExecutionGateway;
        this.userService = userService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<AssessmentSummaryDto> listAssessments(String difficulty, String topic, String search) {
        String d = (difficulty == null || difficulty.isBlank() || "ALL".equalsIgnoreCase(difficulty)) ? null : difficulty.trim();
        String t = (topic == null || topic.isBlank() || "ALL".equalsIgnoreCase(topic)) ? null : topic.trim();
        String s = (search == null || search.isBlank()) ? null : search.trim();

        return assessmentRepository.searchAssessments(d, t, s).stream()
                .map(a -> new AssessmentSummaryDto(
                        a.getId(), a.getTitle(), a.getDescription(), a.getDifficulty(),
                        a.getTopic(), a.getDurationMinutes(), a.getSupportedLanguages(), a.getStatus()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public AssessmentDetailDto getAssessmentDetail(Long id) {
        Assessment a = assessmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found"));

        List<QuestionDto> questions = questionRepository.findByAssessmentIdOrderByOrderIndexAsc(id).stream()
                .map(q -> {
                    List<TestCaseDto> samples = testCaseRepository.findByQuestionId(q.getId()).stream()
                            .filter(TestCase::isSample)
                            .map(tc -> new TestCaseDto(tc.getId(), tc.getInputData(), tc.getExpectedOutput(), true))
                            .toList();
                    return new QuestionDto(
                            q.getId(), q.getTitle(), q.getDescription(), q.getInputExample(),
                            q.getOutputExample(), q.getConstraints(), q.getPoints(), samples
                    );
                })
                .toList();

        return new AssessmentDetailDto(
                a.getId(), a.getTitle(), a.getDescription(), a.getDifficulty(),
                a.getTopic(), a.getDurationMinutes(), a.getSupportedLanguages(), questions
        );
    }

    @Transactional
    public SubmissionDto submitCode(String email, Long assessmentId, SubmitCodeRequest request) {
        if (!SUPPORTED_LANGUAGES.contains(request.language())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported language: " + request.language());
        }

        User user = userService.getAuthenticatedUser(email);
        Assessment assessment = assessmentRepository.findById(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found"));
        Question question = questionRepository.findById(request.questionId())
                .orElseThrow(() -> new ResourceNotFoundException("Question not found"));

        List<TestCase> testCases = testCaseRepository.findByQuestionId(question.getId());
        List<CodeExecutionGateway.CaseEvaluation> evals =
                codeExecutionGateway.evaluate(request.language(), request.sourceCode(), testCases);

        int passedCount = (int) evals.stream().filter(CodeExecutionGateway.CaseEvaluation::passed).count();
        int totalCount = testCases.size();
        int score = totalCount == 0 ? 0 : (int) Math.round(((double) passedCount / totalCount) * question.getPoints());
        long totalTimeMs = evals.stream().mapToLong(CodeExecutionGateway.CaseEvaluation::executionTimeMs).sum();
        String status = (totalCount > 0 && passedCount == totalCount) ? "ACCEPTED" : "PARTIAL_OR_FAILED";

        Submission submission = new Submission();
        submission.setAssessment(assessment);
        submission.setQuestion(question);
        submission.setUser(user);
        submission.setLanguage(request.language());
        submission.setSourceCode(request.sourceCode());
        submission.setStatus(status);
        submission.setScore(score);
        submission.setPassedCases(passedCount);
        submission.setTotalCases(totalCount);
        submission.setExecutionTimeMs(totalTimeMs);
        submission.setTimeSpentSeconds(request.timeSpentSeconds() != null ? request.timeSpentSeconds() : 0);
        submission = submissionRepository.save(submission);

        for (int i = 0; i < testCases.size(); i++) {
            CodeExecutionGateway.CaseEvaluation eval = evals.get(i);
            SubmissionResult sr = new SubmissionResult();
            sr.setSubmission(submission);
            sr.setTestCase(testCases.get(i));
            sr.setPassed(eval.passed());
            sr.setActualOutput(eval.actualOutput());
            sr.setErrorMessage(eval.errorMessage());
            sr.setExecutionTimeMs(eval.executionTimeMs());
            submissionResultRepository.save(sr);
        }

        notificationService.createNotification(
                user,
                "Assessment Submitted: " + assessment.getTitle(),
                "Your " + request.language() + " submission scored " + score + " points (" + passedCount + "/" + totalCount + " test cases passed).",
                "ASSESSMENT",
                String.valueOf(submission.getId())
        );

        return new SubmissionDto(
                submission.getId(), assessment.getId(), assessment.getTitle(), question.getId(),
                submission.getLanguage(), submission.getStatus(), submission.getScore(),
                submission.getPassedCases(), submission.getTotalCases(),
                submission.getExecutionTimeMs(), submission.getTimeSpentSeconds(), submission.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<SubmissionDto> getSubmissionHistory(String email) {
        User user = userService.getAuthenticatedUser(email);
        return submissionRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(s -> new SubmissionDto(
                        s.getId(), s.getAssessment().getId(), s.getAssessment().getTitle(),
                        s.getQuestion().getId(), s.getLanguage(), s.getStatus(),
                        s.getScore(), s.getPassedCases(), s.getTotalCases(),
                        s.getExecutionTimeMs(), s.getTimeSpentSeconds(), s.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntryDto> getLeaderboard() {
        return submissionRepository.findTop20ByOrderByScoreDescExecutionTimeMsAsc().stream()
                .map(s -> new LeaderboardEntryDto(
                        s.getUser().getId(),
                        s.getUser().getFullName(),
                        s.getAssessment().getTitle(),
                        s.getLanguage(),
                        s.getScore(),
                        s.getExecutionTimeMs()
                ))
                .toList();
    }
}
