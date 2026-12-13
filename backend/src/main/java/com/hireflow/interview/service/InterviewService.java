package com.hireflow.interview.service;

import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.interview.entity.Interview;
import com.hireflow.interview.entity.InterviewFeedback;
import com.hireflow.interview.entity.InterviewParticipant;
import com.hireflow.interview.repository.InterviewFeedbackRepository;
import com.hireflow.interview.repository.InterviewParticipantRepository;
import com.hireflow.interview.repository.InterviewRepository;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.user.service.UserService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class InterviewService {

    public record ParticipantRequest(@NotBlank String email, String role) {}

    public record CreateInterviewRequest(
            @NotBlank String title,
            String description,
            @NotNull Instant scheduledAt,
            Integer durationMinutes,
            List<ParticipantRequest> participants
    ) {}

    public record UpdateInterviewRequest(
            String title,
            String description,
            Instant scheduledAt,
            Integer durationMinutes,
            String status,
            String meetingNotes
    ) {}

    public record FeedbackRequest(
            @Min(1) @Max(5) int rating,
            Integer technicalScore,
            Integer communicationScore,
            @NotBlank String comments,
            String recommendation
    ) {}

    public record ParticipantDto(Long id, String email, String role, String invitationStatus) {}

    public record FeedbackDto(
            Long id, String authorName, int rating, Integer technicalScore,
            Integer communicationScore, String comments, String recommendation, Instant createdAt
    ) {}

    public record InterviewDto(
            Long id, String title, String description, String roomId,
            Instant scheduledAt, int durationMinutes, String status,
            String meetingNotes, List<ParticipantDto> participants, List<FeedbackDto> feedback
    ) {}

    private final InterviewRepository interviewRepository;
    private final InterviewParticipantRepository participantRepository;
    private final InterviewFeedbackRepository feedbackRepository;
    private final UserService userService;
    private final NotificationService notificationService;

    public InterviewService(
            InterviewRepository interviewRepository,
            InterviewParticipantRepository participantRepository,
            InterviewFeedbackRepository feedbackRepository,
            UserService userService,
            NotificationService notificationService) {
        this.interviewRepository = interviewRepository;
        this.participantRepository = participantRepository;
        this.feedbackRepository = feedbackRepository;
        this.userService = userService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<InterviewDto> listInterviews(String status) {
        List<Interview> list = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                ? interviewRepository.findByStatusOrderByScheduledAtAsc(status.toUpperCase())
                : interviewRepository.findAllByOrderByScheduledAtAsc();
        return list.stream().map(this::toDto).toList();
    }

    @Transactional
    public InterviewDto createInterview(String email, CreateInterviewRequest request) {
        User creator = userService.getAuthenticatedUser(email);

        Interview interview = new Interview();
        interview.setTitle(request.title().trim());
        interview.setDescription(request.description());
        interview.setRoomId("hf-room-" + UUID.randomUUID().toString().substring(0, 8));
        interview.setScheduledAt(request.scheduledAt());
        interview.setDurationMinutes(request.durationMinutes() != null ? request.durationMinutes() : 45);
        interview.setStatus("SCHEDULED");
        interview.setCreatedBy(creator);
        interview = interviewRepository.save(interview);

        if (request.participants() != null) {
            for (ParticipantRequest p : request.participants()) {
                InterviewParticipant ip = new InterviewParticipant();
                ip.setInterview(interview);
                ip.setEmail(p.email().trim().toLowerCase());
                ip.setRole(p.role() != null ? p.role().toUpperCase() : "CANDIDATE");
                ip.setInvitationStatus("INVITED");
                participantRepository.save(ip);
            }
        }

        notificationService.createNotification(
                creator,
                "Interview Scheduled: " + interview.getTitle(),
                "Room " + interview.getRoomId() + " created for " + interview.getScheduledAt(),
                "INTERVIEW",
                String.valueOf(interview.getId())
        );

        return toDto(interview);
    }

    @Transactional
    public InterviewDto updateInterview(String email, Long id, UpdateInterviewRequest request) {
        User user = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));

        if (request.title() != null && !request.title().isBlank()) interview.setTitle(request.title().trim());
        if (request.description() != null) interview.setDescription(request.description());
        if (request.scheduledAt() != null) interview.setScheduledAt(request.scheduledAt());
        if (request.durationMinutes() != null) interview.setDurationMinutes(request.durationMinutes());
        if (request.status() != null && !request.status().isBlank()) interview.setStatus(request.status().toUpperCase());
        if (request.meetingNotes() != null) interview.setMeetingNotes(request.meetingNotes());

        interview = interviewRepository.save(interview);

        notificationService.createNotification(
                user,
                "Interview Updated: " + interview.getTitle(),
                "Status: " + interview.getStatus() + " | Room: " + interview.getRoomId(),
                "INTERVIEW",
                String.valueOf(interview.getId())
        );

        return toDto(interview);
    }

    @Transactional
    public void cancelInterview(String email, Long id) {
        User user = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        interview.setStatus("CANCELLED");
        interviewRepository.save(interview);

        notificationService.createNotification(
                user,
                "Interview Cancelled: " + interview.getTitle(),
                "Room " + interview.getRoomId() + " has been cancelled.",
                "INTERVIEW",
                String.valueOf(interview.getId())
        );
    }

    @Transactional
    public FeedbackDto addFeedback(String email, Long interviewId, FeedbackRequest request) {
        User author = userService.getAuthenticatedUser(email);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));

        InterviewFeedback fb = new InterviewFeedback();
        fb.setInterview(interview);
        fb.setAuthor(author);
        fb.setRating(request.rating());
        fb.setTechnicalScore(request.technicalScore());
        fb.setCommunicationScore(request.communicationScore());
        fb.setComments(request.comments());
        fb.setRecommendation(request.recommendation() != null ? request.recommendation().toUpperCase() : "PROCEED");
        fb = feedbackRepository.save(fb);

        return new FeedbackDto(
                fb.getId(), author.getFullName(), fb.getRating(),
                fb.getTechnicalScore(), fb.getCommunicationScore(),
                fb.getComments(), fb.getRecommendation(), fb.getCreatedAt()
        );
    }

    private InterviewDto toDto(Interview i) {
        List<ParticipantDto> participants = participantRepository.findByInterviewId(i.getId()).stream()
                .map(p -> new ParticipantDto(p.getId(), p.getEmail(), p.getRole(), p.getInvitationStatus()))
                .toList();
        List<FeedbackDto> feedback = feedbackRepository.findByInterviewIdOrderByCreatedAtDesc(i.getId()).stream()
                .map(f -> new FeedbackDto(
                        f.getId(), f.getAuthor().getFullName(), f.getRating(),
                        f.getTechnicalScore(), f.getCommunicationScore(),
                        f.getComments(), f.getRecommendation(), f.getCreatedAt()
                ))
                .toList();
        return new InterviewDto(
                i.getId(), i.getTitle(), i.getDescription(), i.getRoomId(),
                i.getScheduledAt(), i.getDurationMinutes(), i.getStatus(),
                i.getMeetingNotes(), participants, feedback
        );
    }
}
