package com.hireflow.analytics.service;

import com.hireflow.ai.repository.AiInterviewSummaryRepository;
import com.hireflow.ai.service.AiGatewayService;
import com.hireflow.analytics.entity.RecommendationRecord;
import com.hireflow.analytics.repository.RecommendationRecordRepository;
import com.hireflow.assessment.repository.AssessmentRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.coding.repository.CodeSubmissionRepository;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.interview.entity.Interview;
import com.hireflow.interview.repository.InterviewRepository;
import com.hireflow.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsPhase6Service {

    public record EnterpriseAnalyticsDto(
            long totalUsers,
            long totalInterviews,
            long completedInterviews,
            long upcomingInterviews,
            long cancelledInterviews,
            long totalAssessments,
            long totalCodeSubmissions,
            long aiSummariesGenerated,
            Instant generatedAt
    ) {}

    public record RecommendationDto(
            Long id, String title, String reason, String supportingEvidence,
            String learningObjective, String difficulty, int estimatedMinutes,
            String relatedSkill, String status, Instant createdAt
    ) {}

    public record ForecastDto(
            String metric, String historicalPeriod, String forecastPeriod,
            long historicalCount, long predictedCount, String method, String limitations
    ) {}

    private final UserRepository userRepository;
    private final InterviewRepository interviewRepository;
    private final AssessmentRepository assessmentRepository;
    private final CodeSubmissionRepository codeSubmissionRepository;
    private final AiInterviewSummaryRepository summaryRepository;
    private final RecommendationRecordRepository recommendationRepository;
    private final AiGatewayService aiGateway;
    private final UserService userService;

    public AnalyticsPhase6Service(
            UserRepository userRepository,
            InterviewRepository interviewRepository,
            AssessmentRepository assessmentRepository,
            CodeSubmissionRepository codeSubmissionRepository,
            AiInterviewSummaryRepository summaryRepository,
            RecommendationRecordRepository recommendationRepository,
            AiGatewayService aiGateway,
            UserService userService) {
        this.userRepository = userRepository;
        this.interviewRepository = interviewRepository;
        this.assessmentRepository = assessmentRepository;
        this.codeSubmissionRepository = codeSubmissionRepository;
        this.summaryRepository = summaryRepository;
        this.recommendationRepository = recommendationRepository;
        this.aiGateway = aiGateway;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public EnterpriseAnalyticsDto getDashboardAnalytics() {
        List<Interview> interviews = interviewRepository.findAll();
        long completed = interviews.stream().filter(i -> "COMPLETED".equalsIgnoreCase(i.getStatus())).count();
        long upcoming = interviews.stream().filter(i -> "SCHEDULED".equalsIgnoreCase(i.getStatus())).count();
        long cancelled = interviews.stream().filter(i -> "CANCELLED".equalsIgnoreCase(i.getStatus())).count();

        return new EnterpriseAnalyticsDto(
                userRepository.count(),
                interviews.size(),
                completed,
                upcoming,
                cancelled,
                assessmentRepository.count(),
                codeSubmissionRepository.count(),
                summaryRepository.count(),
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getRecruitmentFunnel() {
        long registered = userRepository.count();
        long submissions = codeSubmissionRepository.count();
        long interviews = interviewRepository.count();
        long summaries = summaryRepository.count();
        return List.of(
                Map.of("stage", "Registered Users", "count", registered),
                Map.of("stage", "Coding Submissions", "count", submissions),
                Map.of("stage", "Interviews Scheduled", "count", interviews),
                Map.of("stage", "AI Summaries Generated", "count", summaries)
        );
    }

    @Transactional
    public RecommendationDto generateRecommendation(String email) {
        User user = userService.getAuthenticatedUser(email);
        long subCount = codeSubmissionRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size();
        String evidence = "Based on " + subCount + " recorded coding submissions.";
        String reason = aiGateway.complete(
                "Recommend one concise DSA or system design study goal.",
                evidence,
                "Strengthen algorithmic problem solving and edge-case testing based on your recent activity."
        );

        RecommendationRecord rec = new RecommendationRecord();
        rec.setUser(user);
        rec.setTitle("Practice Medium Array & Hashing Problems");
        rec.setReason(reason);
        rec.setSupportingEvidence(evidence);
        rec.setLearningObjective("Improve O(n) hash map lookup patterns and boundary checks.");
        rec.setDifficulty("MEDIUM");
        rec.setEstimatedMinutes(45);
        rec.setRelatedSkill("Data Structures & Algorithms");
        rec.setStatus("PENDING");
        rec = recommendationRepository.save(rec);
        return toDto(rec);
    }

    @Transactional(readOnly = true)
    public List<RecommendationDto> listRecommendations(String email) {
        User user = userService.getAuthenticatedUser(email);
        return recommendationRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public RecommendationDto updateRecommendationStatus(String email, Long id, String status) {
        User user = userService.getAuthenticatedUser(email);
        RecommendationRecord rec = recommendationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));
        rec.setStatus(status.toUpperCase());
        return toDto(recommendationRepository.save(rec));
    }

    @Transactional(readOnly = true)
    public List<ForecastDto> getOperationalForecasts() {
        long interviews = interviewRepository.count();
        long submissions = codeSubmissionRepository.count();
        return List.of(
                new ForecastDto(
                        "Upcoming Interview Workload",
                        "Current Quarter",
                        "Next 30 Days",
                        interviews,
                        Math.max(1, Math.round(interviews * 1.15)),
                        "Linear Historical Trend",
                        "Forecast confidence depends on historical volume; not a guaranteed outcome."
                ),
                new ForecastDto(
                        "Coding Assessment Volume",
                        "Current Quarter",
                        "Next 30 Days",
                        submissions,
                        Math.max(1, Math.round(submissions * 1.2)),
                        "Linear Historical Trend",
                        "Based on current submission count."
                )
        );
    }

    private RecommendationDto toDto(RecommendationRecord r) {
        return new RecommendationDto(
                r.getId(), r.getTitle(), r.getReason(), r.getSupportingEvidence(),
                r.getLearningObjective(), r.getDifficulty(), r.getEstimatedMinutes(),
                r.getRelatedSkill(), r.getStatus(), r.getCreatedAt()
        );
    }
}
