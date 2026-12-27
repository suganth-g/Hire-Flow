package com.hireflow.workflow.service;

import com.hireflow.assessment.entity.Assessment;
import com.hireflow.assessment.repository.AssessmentRepository;
import com.hireflow.assessment.repository.SubmissionRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.interview.entity.Interview;
import com.hireflow.interview.entity.InterviewParticipant;
import com.hireflow.interview.repository.InterviewFeedbackRepository;
import com.hireflow.interview.repository.InterviewParticipantRepository;
import com.hireflow.interview.repository.InterviewRepository;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.entity.InterviewAssessmentAssignment;
import com.hireflow.workflow.repository.InterviewAssessmentAssignmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Integrates Phase 18 hiring automation with existing HireFlow Interview and Assessment modules.
 * Checks interviewer availability, schedules panels using local DB state (no fake external calendars),
 * assigns coding assessments, and tracks overdue feedback & evaluations.
 */
@Service
public class InterviewAssessmentAutomationService {

    private static final Set<String> OPS_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "ADMIN");

    private final InterviewAssessmentAssignmentRepository assignmentRepo;
    private final InterviewRepository interviewRepo;
    private final InterviewParticipantRepository participantRepo;
    private final InterviewFeedbackRepository feedbackRepo;
    private final AssessmentRepository assessmentRepo;
    private final SubmissionRepository submissionRepo;
    private final UserRepository userRepo;
    private final TenantAccessService tenantAccess;
    private final NotificationService notificationService;
    private final WorkflowGovernanceService governance;
    private final JdbcTemplate jdbcTemplate;

    public InterviewAssessmentAutomationService(
            InterviewAssessmentAssignmentRepository assignmentRepo,
            InterviewRepository interviewRepo,
            InterviewParticipantRepository participantRepo,
            InterviewFeedbackRepository feedbackRepo,
            AssessmentRepository assessmentRepo,
            SubmissionRepository submissionRepo,
            UserRepository userRepo,
            TenantAccessService tenantAccess,
            NotificationService notificationService,
            WorkflowGovernanceService governance,
            JdbcTemplate jdbcTemplate) {
        this.assignmentRepo = assignmentRepo;
        this.interviewRepo = interviewRepo;
        this.participantRepo = participantRepo;
        this.feedbackRepo = feedbackRepo;
        this.assessmentRepo = assessmentRepo;
        this.submissionRepo = submissionRepo;
        this.userRepo = userRepo;
        this.tenantAccess = tenantAccess;
        this.notificationService = notificationService;
        this.governance = governance;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<AssignmentOperationDto> listAssignments(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return assignmentRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AvailabilityCheckDto> checkAvailability(String actorEmail, Long orgId, List<String> emails, Instant requestedAt) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), OPS_ROLES);

        Instant checkTime = requestedAt != null ? requestedAt : Instant.now().plus(1, ChronoUnit.DAYS);
        String dayName = checkTime.atZone(ZoneOffset.UTC).getDayOfWeek().name();
        List<AvailabilityCheckDto> result = new ArrayList<>();

        for (String rawEmail : emails) {
            if (rawEmail == null || rawEmail.isBlank()) continue;
            String em = rawEmail.trim().toLowerCase(Locale.ROOT);
            Optional<User> uOpt = userRepo.findByEmail(em);
            boolean hasWindows = false;
            if (uOpt.isPresent()) {
                Integer cnt = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM interviewer_availability WHERE user_id = ? AND UPPER(day_of_week) = ?",
                        Integer.class, uOpt.get().getId(), dayName);
                hasWindows = cnt != null && cnt > 0;
            }
            boolean conflict = interviewRepo.findByStatusOrderByScheduledAtAsc("SCHEDULED").stream()
                    .anyMatch(iv -> {
                        Instant end = iv.getScheduledAt().plus(iv.getDurationMinutes(), ChronoUnit.MINUTES);
                        boolean overlaps = !checkTime.isBefore(iv.getScheduledAt()) && checkTime.isBefore(end);
                        return overlaps && participantRepo.findByInterviewId(iv.getId()).stream()
                                .anyMatch(p -> em.equalsIgnoreCase(p.getEmail()));
                    });

            String detail = conflict
                    ? "Conflict detected against an existing SCHEDULED interview"
                    : (hasWindows ? "Available on configured " + dayName + " UTC window" : "No conflicting interview found; no explicit availability slots recorded");
            result.add(new AvailabilityCheckDto(em, uOpt.isPresent(), hasWindows, conflict, detail));
        }
        return result;
    }

    @Transactional
    public AssignmentOperationDto schedulePanelInterview(String actorEmail, ScheduleAutomatedInterviewRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), OPS_ROLES);

        if (req.candidateEmail() == null || req.candidateEmail().isBlank() || req.scheduledAt() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "candidateEmail and scheduledAt are required");
        }
        List<String> panel = req.panelEmails() != null ? req.panelEmails() : List.of(actorEmail);
        int duration = req.durationMinutes() != null ? Math.max(15, req.durationMinutes()) : 45;

        Interview iv = new Interview();
        iv.setTitle(req.title() != null && !req.title().isBlank() ? req.title().trim() : "Panel Interview — " + req.candidateEmail());
        iv.setDescription("Scheduled via HireFlow Workflow Operations");
        iv.setRoomId("hf-wf-" + UUID.randomUUID().toString().substring(0, 8));
        iv.setScheduledAt(req.scheduledAt());
        iv.setDurationMinutes(duration);
        iv.setStatus("SCHEDULED");
        iv.setCreatedBy(actor);
        iv = interviewRepo.save(iv);

        saveParticipant(iv, req.candidateEmail().trim().toLowerCase(Locale.ROOT), "CANDIDATE");
        for (String p : panel) {
            if (p != null && !p.isBlank()) {
                saveParticipant(iv, p.trim().toLowerCase(Locale.ROOT), "INTERVIEWER");
            }
        }

        int slaHours = req.feedbackSlaHours() != null ? Math.max(1, req.feedbackSlaHours()) : 24;
        InterviewAssessmentAssignment op = new InterviewAssessmentAssignment();
        op.setOrganizationId(org.getId());
        op.setExecutionId(req.executionId());
        op.setApplicationId(req.applicationId());
        op.setAssignmentType("INTERVIEW_PANEL");
        op.setInterviewId(iv.getId());
        op.setCandidateEmail(req.candidateEmail().trim().toLowerCase(Locale.ROOT));
        op.setPanelEmails(String.join(",", panel));
        op.setEvaluatorEmail(panel.isEmpty() ? actorEmail : panel.get(0));
        op.setStatus("SCHEDULED");
        op.setDueAt(req.scheduledAt().plus(duration, ChronoUnit.MINUTES).plus(slaHours, ChronoUnit.HOURS));
        op.setNotes("Interview #" + iv.getId() + " room=" + iv.getRoomId());
        op = assignmentRepo.save(op);

        notificationService.createNotification(actor,
                "Panel Interview Scheduled: " + iv.getTitle(),
                "Room " + iv.getRoomId() + " created for " + req.candidateEmail(),
                "INTERVIEW_AUTOMATION", String.valueOf(iv.getId()));

        governance.recordAudit(org.getId(), actorEmail, "ASSIGNMENT", "PANEL_INTERVIEW_SCHEDULED", "INTERVIEW",
                String.valueOf(iv.getId()), "INFO", "Scheduled panel interview for " + req.candidateEmail());
        return toDto(op);
    }

    @Transactional
    public AssignmentOperationDto assignCodingAssessment(String actorEmail, AssignAssessmentRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), OPS_ROLES);

        if (req.assessmentId() == null || req.candidateEmail() == null || req.candidateEmail().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "assessmentId and candidateEmail are required");
        }
        Assessment assessment = assessmentRepo.findById(req.assessmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Coding assessment not found"));

        int slaHours = req.evaluationSlaHours() != null ? Math.max(1, req.evaluationSlaHours()) : 48;
        InterviewAssessmentAssignment op = new InterviewAssessmentAssignment();
        op.setOrganizationId(org.getId());
        op.setExecutionId(req.executionId());
        op.setApplicationId(req.applicationId());
        op.setAssignmentType("CODING_ASSESSMENT");
        op.setAssessmentId(assessment.getId());
        op.setCandidateEmail(req.candidateEmail().trim().toLowerCase(Locale.ROOT));
        op.setEvaluatorEmail(req.evaluatorEmail() != null && !req.evaluatorEmail().isBlank() ? req.evaluatorEmail().trim() : actorEmail);
        op.setStatus("ASSIGNED");
        op.setDueAt(Instant.now().plus(slaHours, ChronoUnit.HOURS));
        op.setNotes(req.notes() != null ? req.notes().trim() : "Assigned assessment: " + assessment.getTitle());
        op = assignmentRepo.save(op);

        Instant dueAt = op.getDueAt();
        userRepo.findByEmail(op.getCandidateEmail().toLowerCase(Locale.ROOT)).ifPresent(candidate ->
                notificationService.createNotification(candidate,
                        "Coding Assessment Assigned: " + assessment.getTitle(),
                        "Please complete assessment '" + assessment.getTitle() + "' before " + dueAt,
                        "ASSESSMENT_ASSIGNMENT", String.valueOf(assessment.getId())));

        governance.recordAudit(org.getId(), actorEmail, "ASSIGNMENT", "CODING_ASSESSMENT_ASSIGNED", "ASSESSMENT",
                String.valueOf(assessment.getId()), "INFO", "Assigned assessment #" + assessment.getId() + " to " + op.getCandidateEmail());
        return toDto(op);
    }

    @Transactional
    public AssignmentOperationDto refreshStatus(String actorEmail, Long assignmentId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        InterviewAssessmentAssignment op = assignmentRepo.findByIdAndOrganizationId(assignmentId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found in organization"));

        if ("INTERVIEW_PANEL".equals(op.getAssignmentType()) && op.getInterviewId() != null) {
            boolean hasFeedback = !feedbackRepo.findByInterviewIdOrderByCreatedAtDesc(op.getInterviewId()).isEmpty();
            if (hasFeedback) {
                op.setFeedbackSubmitted(true);
                op.setStatus("COMPLETED");
            } else if (op.getDueAt() != null && op.getDueAt().isBefore(Instant.now())) {
                op.setStatus("OVERDUE");
            }
        } else if ("CODING_ASSESSMENT".equals(op.getAssignmentType()) && op.getAssessmentId() != null) {
            Optional<User> cand = userRepo.findByEmail(op.getCandidateEmail().toLowerCase(Locale.ROOT));
            boolean submitted = cand.isPresent() && !submissionRepo.findByUserIdOrderByCreatedAtDesc(cand.get().getId())
                    .stream().filter(s -> s.getAssessment() != null && op.getAssessmentId().equals(s.getAssessment().getId()))
                    .toList().isEmpty();
            if (submitted) {
                op.setFeedbackSubmitted(true);
                op.setStatus("COMPLETED");
            } else if (op.getDueAt() != null && op.getDueAt().isBefore(Instant.now())) {
                op.setStatus("OVERDUE");
            }
        }
        return toDto(assignmentRepo.save(op));
    }

    private void saveParticipant(Interview iv, String email, String role) {
        InterviewParticipant p = new InterviewParticipant();
        p.setInterview(iv);
        p.setEmail(email);
        p.setRole(role);
        p.setInvitationStatus("INVITED");
        userRepo.findByEmail(email.trim().toLowerCase(Locale.ROOT)).ifPresent(p::setUser);
        participantRepo.save(p);
    }

    private AssignmentOperationDto toDto(InterviewAssessmentAssignment a) {
        return new AssignmentOperationDto(
                a.getId(), a.getOrganizationId(), a.getExecutionId(), a.getApplicationId(),
                a.getAssignmentType(), a.getInterviewId(), a.getAssessmentId(),
                a.getCandidateEmail(), a.getPanelEmails(), a.getEvaluatorEmail(),
                a.getStatus(), a.getDueAt(), a.isFeedbackSubmitted(), a.isEscalated(),
                a.getNotes(), a.getCreatedAt()
        );
    }
}
