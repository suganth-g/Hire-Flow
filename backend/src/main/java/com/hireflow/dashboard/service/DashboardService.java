package com.hireflow.dashboard.service;

import com.hireflow.assessment.entity.Submission;
import com.hireflow.assessment.repository.AssessmentRepository;
import com.hireflow.assessment.repository.SubmissionRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.interview.entity.Interview;
import com.hireflow.interview.repository.InterviewRepository;
import com.hireflow.notification.repository.NotificationRepository;
import com.hireflow.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class DashboardService {

    public record RecentActivityDto(String type, String title, String subtitle, Instant timestamp) {}

    public record DashboardStatsDto(
            long totalAssessments,
            long completedAssessments,
            long pendingAssessments,
            double averageScore,
            long upcomingInterviews,
            long completedInterviews,
            long unreadNotifications,
            List<RecentActivityDto> recentActivities
    ) {}

    private final AssessmentRepository assessmentRepository;
    private final SubmissionRepository submissionRepository;
    private final InterviewRepository interviewRepository;
    private final NotificationRepository notificationRepository;
    private final UserService userService;

    public DashboardService(
            AssessmentRepository assessmentRepository,
            SubmissionRepository submissionRepository,
            InterviewRepository interviewRepository,
            NotificationRepository notificationRepository,
            UserService userService) {
        this.assessmentRepository = assessmentRepository;
        this.submissionRepository = submissionRepository;
        this.interviewRepository = interviewRepository;
        this.notificationRepository = notificationRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public DashboardStatsDto getDashboard(String email) {
        User user = userService.getAuthenticatedUser(email);

        long totalAssessments = assessmentRepository.count();
        List<Submission> userSubmissions = submissionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        long completedAssessments = userSubmissions.stream()
                .map(s -> s.getAssessment().getId())
                .distinct()
                .count();
        long pendingAssessments = Math.max(0, totalAssessments - completedAssessments);

        double averageScore = userSubmissions.isEmpty()
                ? 0.0
                : Math.round(userSubmissions.stream().mapToInt(Submission::getScore).average().orElse(0.0) * 10.0) / 10.0;

        List<Interview> allInterviews = interviewRepository.findAllByOrderByScheduledAtAsc();
        long upcomingInterviews = allInterviews.stream()
                .filter(i -> "SCHEDULED".equalsIgnoreCase(i.getStatus()))
                .count();
        long completedInterviews = allInterviews.stream()
                .filter(i -> "COMPLETED".equalsIgnoreCase(i.getStatus()))
                .count();

        long unreadNotifications = notificationRepository.countByUserIdAndReadFalse(user.getId());

        List<RecentActivityDto> activities = new ArrayList<>();
        userSubmissions.stream().limit(5).forEach(s -> activities.add(
                new RecentActivityDto(
                        "SUBMISSION",
                        "Submitted " + s.getAssessment().getTitle(),
                        s.getLanguage() + " • Score: " + s.getScore() + " (" + s.getStatus() + ")",
                        s.getCreatedAt()
                )
        ));
        allInterviews.stream().limit(5).forEach(i -> activities.add(
                new RecentActivityDto(
                        "INTERVIEW",
                        i.getTitle(),
                        "Room: " + i.getRoomId() + " • " + i.getStatus(),
                        i.getScheduledAt()
                )
        ));

        return new DashboardStatsDto(
                totalAssessments,
                completedAssessments,
                pendingAssessments,
                averageScore,
                upcomingInterviews,
                completedInterviews,
                unreadNotifications,
                activities
        );
    }
}
