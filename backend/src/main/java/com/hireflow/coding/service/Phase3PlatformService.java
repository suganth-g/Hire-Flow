package com.hireflow.coding.service;

import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.coding.entity.*;
import com.hireflow.coding.repository.*;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.user.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class Phase3PlatformService {

    public record ContestDto(Long id, String title, String description, Instant startTime, Instant endTime, String status, long participantsCount, boolean registered, List<Long> problemIds) {}
    public record GlobalLeaderboardDto(Long userId, String fullName, long problemsSolved, long acceptedSubmissions, double accuracy, int currentStreak, int rating) {}
    public record CodingAnalyticsDto(
            long problemsSolved, long problemsAttempted, long totalSubmissions,
            double acceptanceRate, int currentStreak, int longestStreak,
            Map<String, Long> difficultyDistribution, Map<String, Long> languageDistribution
    ) {}
    public record PlagiarismReportDto(Long id, Long problemId, String problemTitle, Long submissionAId, Long submissionBId, double similarityScore, String status, String reviewerNotes) {}
    public record CreateProblemRequest(String title, String slug, String description, String difficulty, String constraints, String topic, String sampleInput, String sampleOutput) {}

    private final ContestRepository contestRepository;
    private final ContestProblemRepository contestProblemRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final ContestRankingRepository rankingRepository;
    private final CodeSubmissionRepository submissionRepository;
    private final UserProblemProgressRepository progressRepository;
    private final UserCodingStreakRepository streakRepository;
    private final CodingProblemRepository problemRepository;
    private final ProblemTopicRepository topicRepository;
    private final ProblemTestCaseRepository testCaseRepository;
    private final PlagiarismReportRepository plagiarismRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    public Phase3PlatformService(
            ContestRepository contestRepository,
            ContestProblemRepository contestProblemRepository,
            ContestRegistrationRepository registrationRepository,
            ContestRankingRepository rankingRepository,
            CodeSubmissionRepository submissionRepository,
            UserProblemProgressRepository progressRepository,
            UserCodingStreakRepository streakRepository,
            CodingProblemRepository problemRepository,
            ProblemTopicRepository topicRepository,
            ProblemTestCaseRepository testCaseRepository,
            PlagiarismReportRepository plagiarismRepository,
            UserRepository userRepository,
            UserService userService) {
        this.contestRepository = contestRepository;
        this.contestProblemRepository = contestProblemRepository;
        this.registrationRepository = registrationRepository;
        this.rankingRepository = rankingRepository;
        this.submissionRepository = submissionRepository;
        this.progressRepository = progressRepository;
        this.streakRepository = streakRepository;
        this.problemRepository = problemRepository;
        this.topicRepository = topicRepository;
        this.testCaseRepository = testCaseRepository;
        this.plagiarismRepository = plagiarismRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<ContestDto> listContests(String email) {
        User user = userService.getAuthenticatedUser(email);
        return contestRepository.findAllByOrderByStartTimeDesc().stream()
                .map(c -> new ContestDto(
                        c.getId(), c.getTitle(), c.getDescription(), c.getStartTime(), c.getEndTime(),
                        c.getStatus(), registrationRepository.countByContestId(c.getId()),
                        registrationRepository.existsByContestIdAndUserId(c.getId(), user.getId()),
                        contestProblemRepository.findByContestIdOrderByOrderIndexAsc(c.getId()).stream()
                                .map(cp -> cp.getProblem().getId()).toList()
                ))
                .toList();
    }

    @Transactional
    public void registerForContest(String email, Long contestId) {
        User user = userService.getAuthenticatedUser(email);
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ResourceNotFoundException("Contest not found"));
        if (Instant.now().isAfter(contest.getEndTime())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Contest has already ended");
        }
        if (registrationRepository.existsByContestIdAndUserId(contestId, user.getId())) {
            return;
        }
        ContestRegistration reg = new ContestRegistration();
        reg.setContest(contest);
        reg.setUser(user);
        registrationRepository.save(reg);
    }

    public record ContestRankingDto(Long userId, String fullName, int totalPoints, int problemsSolved, long penaltySeconds, int rankPosition) {}

    @Transactional(readOnly = true)
    public List<ContestRankingDto> getContestRankings(Long contestId) {
        return rankingRepository.findByContestIdOrderByTotalPointsDescPenaltySecondsAsc(contestId).stream()
                .map(r -> new ContestRankingDto(r.getUser().getId(), r.getUser().getFullName(), r.getTotalPoints(), r.getProblemsSolved(), r.getPenaltySeconds(), r.getRankPosition()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GlobalLeaderboardDto> getGlobalLeaderboard() {
        List<User> users = userRepository.findAll();
        List<GlobalLeaderboardDto> board = new ArrayList<>();
        for (User u : users) {
            List<CodeSubmission> subs = submissionRepository.findByUserIdOrderByCreatedAtDesc(u.getId());
            long solved = progressRepository.findByUserId(u.getId()).stream()
                    .filter(p -> "SOLVED".equals(p.getStatus())).count();
            long accepted = subs.stream().filter(s -> "ACCEPTED".equals(s.getVerdict())).count();
            double accuracy = subs.isEmpty() ? 0.0 : Math.round(((double) accepted / subs.size()) * 1000.0) / 10.0;
            int streak = streakRepository.findByUserId(u.getId()).map(UserCodingStreak::getCurrentStreak).orElse(0);
            int rating = (int) (1200 + solved * 50 + accepted * 10);
            board.add(new GlobalLeaderboardDto(u.getId(), u.getFullName(), solved, accepted, accuracy, streak, rating));
        }
        board.sort(Comparator.comparingInt(GlobalLeaderboardDto::rating).reversed());
        return board;
    }

    @Transactional(readOnly = true)
    public CodingAnalyticsDto getAnalytics(String email) {
        User user = userService.getAuthenticatedUser(email);
        List<UserProblemProgress> progress = progressRepository.findByUserId(user.getId());
        List<CodeSubmission> subs = submissionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        long solved = progress.stream().filter(p -> "SOLVED".equals(p.getStatus())).count();
        long attempted = progress.size();
        long totalSubs = subs.size();
        long acceptedSubs = subs.stream().filter(s -> "ACCEPTED".equals(s.getVerdict())).count();
        double acceptanceRate = totalSubs == 0 ? 0.0 : Math.round(((double) acceptedSubs / totalSubs) * 1000.0) / 10.0;

        UserCodingStreak streak = streakRepository.findByUserId(user.getId()).orElse(null);
        int currentStreak = streak != null ? streak.getCurrentStreak() : 0;
        int longestStreak = streak != null ? streak.getLongestStreak() : 0;

        Map<String, Long> diffDist = new HashMap<>();
        for (UserProblemProgress p : progress) {
            if ("SOLVED".equals(p.getStatus())) {
                diffDist.merge(p.getProblem().getDifficulty(), 1L, Long::sum);
            }
        }

        Map<String, Long> langDist = new HashMap<>();
        for (CodeSubmission s : subs) {
            langDist.merge(s.getLanguage().getName(), 1L, Long::sum);
        }

        return new CodingAnalyticsDto(solved, attempted, totalSubs, acceptanceRate, currentStreak, longestStreak, diffDist, langDist);
    }

    @Transactional
    public List<PlagiarismReportDto> scanPlagiarism(Long problemId) {
        CodingProblem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ResourceNotFoundException("Problem not found"));
        List<CodeSubmission> subs = submissionRepository.findByProblemIdOrderByCreatedAtDesc(problemId);
        List<PlagiarismReportDto> created = new ArrayList<>();

        for (int i = 0; i < subs.size(); i++) {
            for (int j = i + 1; j < subs.size(); j++) {
                CodeSubmission a = subs.get(i);
                CodeSubmission b = subs.get(j);
                if (a.getUser().getId().equals(b.getUser().getId())) continue;
                double sim = computeTokenSimilarity(a.getSourceCode(), b.getSourceCode());
                if (sim >= 0.75) {
                    PlagiarismReport report = new PlagiarismReport();
                    report.setProblem(problem);
                    report.setSubmissionA(a);
                    report.setSubmissionB(b);
                    report.setSimilarityScore(Math.round(sim * 1000.0) / 10.0);
                    report.setStatus("PENDING_REVIEW");
                    report = plagiarismRepository.save(report);
                    created.add(new PlagiarismReportDto(report.getId(), problemId, problem.getTitle(), a.getId(), b.getId(), report.getSimilarityScore(), report.getStatus(), report.getReviewerNotes()));
                }
            }
        }
        return created;
    }

    @Transactional(readOnly = true)
    public List<PlagiarismReportDto> listPlagiarismReports() {
        return plagiarismRepository.findAllByOrderBySimilarityScoreDesc().stream()
                .map(r -> new PlagiarismReportDto(r.getId(), r.getProblem().getId(), r.getProblem().getTitle(), r.getSubmissionA().getId(), r.getSubmissionB().getId(), r.getSimilarityScore(), r.getStatus(), r.getReviewerNotes()))
                .toList();
    }

    @Transactional
    public CodingProblem createProblem(CreateProblemRequest req) {
        CodingProblem p = new CodingProblem();
        p.setTitle(req.title());
        p.setSlug(req.slug() != null && !req.slug().isBlank() ? req.slug() : req.title().toLowerCase().replaceAll("[^a-z0-9]+", "-"));
        p.setDescription(req.description());
        p.setDifficulty(req.difficulty() != null ? req.difficulty().toUpperCase() : "MEDIUM");
        p.setConstraints(req.constraints());
        p = problemRepository.save(p);

        if (req.topic() != null && !req.topic().isBlank()) {
            ProblemTopic pt = new ProblemTopic();
            pt.setProblem(p);
            pt.setTopic(req.topic());
            topicRepository.save(pt);
        }
        if (req.sampleInput() != null && req.sampleOutput() != null) {
            ProblemTestCase tc = new ProblemTestCase();
            tc.setProblem(p);
            tc.setInputData(req.sampleInput());
            tc.setExpectedOutput(req.sampleOutput());
            tc.setPublic(true);
            testCaseRepository.save(tc);
        }
        return p;
    }

    private double computeTokenSimilarity(String codeA, String codeB) {
        Set<String> tokensA = new HashSet<>(Arrays.asList(codeA.replaceAll("\\s+", " ").trim().split("[^a-zA-Z0-9_]+")));
        Set<String> tokensB = new HashSet<>(Arrays.asList(codeB.replaceAll("\\s+", " ").trim().split("[^a-zA-Z0-9_]+")));
        tokensA.remove("");
        tokensB.remove("");
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0;
        Set<String> intersection = new HashSet<>(tokensA);
        intersection.retainAll(tokensB);
        Set<String> union = new HashSet<>(tokensA);
        union.addAll(tokensB);
        return (double) intersection.size() / union.size();
    }
}
