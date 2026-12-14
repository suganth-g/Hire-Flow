package com.hireflow.coding.service;

import com.hireflow.auth.entity.User;
import com.hireflow.coding.entity.*;
import com.hireflow.coding.repository.*;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.user.service.UserService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class CodingProblemService {

    public record LanguageDto(Long id, String name, String monacoId, String version, String defaultTemplate, int timeLimitMs, int memoryLimitKb) {}
    public record TestCaseDto(Long id, String inputData, String expectedOutput, boolean isPublic) {}
    public record ProblemSummaryDto(Long id, String slug, String title, String difficulty, List<String> topics, int timeLimitMs, int memoryLimitKb) {}
    public record ProblemDetailDto(
            Long id, String slug, String title, String description, String difficulty,
            String constraints, String inputFormat, String outputFormat, String examples,
            String hints, String editorial, String timeComplexity, String spaceComplexity,
            int timeLimitMs, int memoryLimitKb, List<String> topics, List<TestCaseDto> publicTestCases
    ) {}

    public record RunCodeRequest(@NotNull Long languageId, @NotBlank String sourceCode, String customInput) {}
    public record SubmitCodeRequest(@NotNull Long languageId, @NotBlank String sourceCode) {}

    public record TestResultDto(Long testCaseId, String status, String actualOutput, String errorMessage, long executionTimeMs, long memoryUsedKb) {}
    public record SubmissionResponseDto(
            Long id, Long problemId, String problemTitle, String languageName,
            String verdict, int score, int passedCases, int totalCases,
            long executionTimeMs, long memoryUsedKb, String compileOutput, String stderr,
            Instant createdAt, List<TestResultDto> results
    ) {}

    private final CodingLanguageRepository languageRepository;
    private final CodingProblemRepository problemRepository;
    private final ProblemTopicRepository topicRepository;
    private final ProblemTestCaseRepository testCaseRepository;
    private final CodeSubmissionRepository submissionRepository;
    private final SubmissionTestResultRepository testResultRepository;
    private final UserProblemProgressRepository progressRepository;
    private final UserCodingStreakRepository streakRepository;
    private final Judge0ExecutionService executionService;
    private final UserService userService;

    public CodingProblemService(
            CodingLanguageRepository languageRepository,
            CodingProblemRepository problemRepository,
            ProblemTopicRepository topicRepository,
            ProblemTestCaseRepository testCaseRepository,
            CodeSubmissionRepository submissionRepository,
            SubmissionTestResultRepository testResultRepository,
            UserProblemProgressRepository progressRepository,
            UserCodingStreakRepository streakRepository,
            Judge0ExecutionService executionService,
            UserService userService) {
        this.languageRepository = languageRepository;
        this.problemRepository = problemRepository;
        this.topicRepository = topicRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.testResultRepository = testResultRepository;
        this.progressRepository = progressRepository;
        this.streakRepository = streakRepository;
        this.executionService = executionService;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<LanguageDto> getLanguages() {
        return languageRepository.findByEnabledTrueOrderByIdAsc().stream()
                .map(l -> new LanguageDto(l.getId(), l.getName(), l.getMonacoId(), l.getVersion(), l.getDefaultTemplate(), l.getTimeLimitMs(), l.getMemoryLimitKb()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProblemSummaryDto> listProblems(String difficulty, String topic, String search) {
        String d = (difficulty == null || difficulty.isBlank() || "ALL".equalsIgnoreCase(difficulty)) ? null : difficulty.trim();
        String t = (topic == null || topic.isBlank() || "ALL".equalsIgnoreCase(topic)) ? null : topic.trim();
        String s = (search == null || search.isBlank()) ? null : search.trim();

        return problemRepository.searchProblems(d, t, s).stream()
                .map(p -> new ProblemSummaryDto(
                        p.getId(), p.getSlug(), p.getTitle(), p.getDifficulty(),
                        topicRepository.findByProblemId(p.getId()).stream().map(ProblemTopic::getTopic).toList(),
                        p.getTimeLimitMs(), p.getMemoryLimitKb()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProblemDetailDto getProblem(Long id) {
        CodingProblem p = problemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Coding problem not found"));
        List<String> topics = topicRepository.findByProblemId(id).stream().map(ProblemTopic::getTopic).toList();
        List<TestCaseDto> publicCases = testCaseRepository.findByProblemIdAndIsPublicTrue(id).stream()
                .map(tc -> new TestCaseDto(tc.getId(), tc.getInputData(), tc.getExpectedOutput(), true))
                .toList();
        return new ProblemDetailDto(
                p.getId(), p.getSlug(), p.getTitle(), p.getDescription(), p.getDifficulty(),
                p.getConstraints(), p.getInputFormat(), p.getOutputFormat(), p.getExamples(),
                p.getHints(), p.getEditorial(), p.getTimeComplexity(), p.getSpaceComplexity(),
                p.getTimeLimitMs(), p.getMemoryLimitKb(), topics, publicCases
        );
    }

    @Transactional(readOnly = true)
    public Judge0ExecutionService.ExecutionOutcome runCode(Long problemId, RunCodeRequest request) {
        CodingProblem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ResourceNotFoundException("Problem not found"));
        CodingLanguage lang = languageRepository.findById(request.languageId())
                .orElseThrow(() -> new ResourceNotFoundException("Language not found"));

        String stdin = request.customInput();
        String expected = null;
        if (stdin == null || stdin.isBlank()) {
            List<ProblemTestCase> pub = testCaseRepository.findByProblemIdAndIsPublicTrue(problemId);
            if (!pub.isEmpty()) {
                stdin = pub.get(0).getInputData();
                expected = pub.get(0).getExpectedOutput();
            }
        }
        return executionService.execute(lang.getJudge0Id(), request.sourceCode(), stdin, expected, problem.getTimeLimitMs(), problem.getMemoryLimitKb());
    }

    @Transactional
    public SubmissionResponseDto submitCode(String email, Long problemId, SubmitCodeRequest request) {
        User user = userService.getAuthenticatedUser(email);
        CodingProblem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ResourceNotFoundException("Problem not found"));
        CodingLanguage lang = languageRepository.findById(request.languageId())
                .orElseThrow(() -> new ResourceNotFoundException("Language not found"));

        List<ProblemTestCase> allCases = testCaseRepository.findByProblemId(problemId);
        List<TestResultDto> results = new ArrayList<>();
        int passed = 0;
        long maxTime = 0;
        long maxMem = 0;
        String overallVerdict = "ACCEPTED";
        String compileErr = null;
        String stdErr = null;

        for (ProblemTestCase tc : allCases) {
            Judge0ExecutionService.ExecutionOutcome outcome = executionService.execute(
                    lang.getJudge0Id(), request.sourceCode(), tc.getInputData(), tc.getExpectedOutput(),
                    problem.getTimeLimitMs(), problem.getMemoryLimitKb()
            );
            if ("ACCEPTED".equals(outcome.status())) {
                passed++;
            } else if ("ACCEPTED".equals(overallVerdict)) {
                overallVerdict = outcome.status();
            }
            if (outcome.compileOutput() != null && !outcome.compileOutput().isBlank()) compileErr = outcome.compileOutput();
            if (outcome.stderr() != null && !outcome.stderr().isBlank()) stdErr = outcome.stderr();
            maxTime = Math.max(maxTime, outcome.executionTimeMs());
            maxMem = Math.max(maxMem, outcome.memoryUsedKb());

            results.add(new TestResultDto(tc.getId(), outcome.status(), outcome.stdout(), outcome.stderr(), outcome.executionTimeMs(), outcome.memoryUsedKb()));
        }

        int total = allCases.size();
        int score = total == 0 ? 0 : (int) Math.round(((double) passed / total) * 100);

        CodeSubmission sub = new CodeSubmission();
        sub.setProblem(problem);
        sub.setUser(user);
        sub.setLanguage(lang);
        sub.setSourceCode(request.sourceCode());
        sub.setStatus("COMPLETED");
        sub.setVerdict(overallVerdict);
        sub.setScore(score);
        sub.setPassedCases(passed);
        sub.setTotalCases(total);
        sub.setExecutionTimeMs(maxTime);
        sub.setMemoryUsedKb(maxMem);
        sub.setCompileOutput(compileErr);
        sub.setStderr(stdErr);
        sub = submissionRepository.save(sub);

        for (int i = 0; i < allCases.size(); i++) {
            TestResultDto r = results.get(i);
            SubmissionTestResult tr = new SubmissionTestResult();
            tr.setSubmission(sub);
            tr.setTestCase(allCases.get(i));
            tr.setStatus(r.status());
            tr.setActualOutput(r.actualOutput());
            tr.setErrorMessage(r.errorMessage());
            tr.setExecutionTimeMs(r.executionTimeMs());
            tr.setMemoryUsedKb(r.memoryUsedKb());
            testResultRepository.save(tr);
        }

        updateProgressAndStreak(user, problem, overallVerdict, score);

        return new SubmissionResponseDto(
                sub.getId(), problem.getId(), problem.getTitle(), lang.getName(),
                sub.getVerdict(), sub.getScore(), sub.getPassedCases(), sub.getTotalCases(),
                sub.getExecutionTimeMs(), sub.getMemoryUsedKb(), sub.getCompileOutput(), sub.getStderr(),
                sub.getCreatedAt(), results
        );
    }

    @Transactional(readOnly = true)
    public List<SubmissionResponseDto> getMySubmissions(String email) {
        User user = userService.getAuthenticatedUser(email);
        return submissionRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(s -> new SubmissionResponseDto(
                        s.getId(), s.getProblem().getId(), s.getProblem().getTitle(), s.getLanguage().getName(),
                        s.getVerdict(), s.getScore(), s.getPassedCases(), s.getTotalCases(),
                        s.getExecutionTimeMs(), s.getMemoryUsedKb(), s.getCompileOutput(), s.getStderr(),
                        s.getCreatedAt(), List.of()
                ))
                .toList();
    }

    private void updateProgressAndStreak(User user, CodingProblem problem, String verdict, int score) {
        UserProblemProgress progress = progressRepository.findByUserIdAndProblemId(user.getId(), problem.getId())
                .orElseGet(() -> {
                    UserProblemProgress p = new UserProblemProgress();
                    p.setUser(user);
                    p.setProblem(problem);
                    p.setAttempts(0);
                    return p;
                });
        progress.setAttempts(progress.getAttempts() + 1);
        progress.setBestScore(Math.max(progress.getBestScore(), score));
        if ("ACCEPTED".equals(verdict)) {
            progress.setStatus("SOLVED");
        }
        progress.setLastSubmittedAt(Instant.now());
        progressRepository.save(progress);

        UserCodingStreak streak = streakRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserCodingStreak s = new UserCodingStreak();
                    s.setUser(user);
                    return s;
                });
        LocalDate today = LocalDate.now();
        if (streak.getLastActiveDate() == null) {
            streak.setCurrentStreak(1);
        } else if (streak.getLastActiveDate().equals(today.minusDays(1))) {
            streak.setCurrentStreak(streak.getCurrentStreak() + 1);
        } else if (!streak.getLastActiveDate().equals(today)) {
            streak.setCurrentStreak(1);
        }
        streak.setLongestStreak(Math.max(streak.getLongestStreak(), streak.getCurrentStreak()));
        streak.setLastActiveDate(today);
        streakRepository.save(streak);
    }
}
