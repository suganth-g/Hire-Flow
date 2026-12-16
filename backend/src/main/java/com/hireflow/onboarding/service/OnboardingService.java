package com.hireflow.onboarding.service;

import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.billing.service.SubscriptionService;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.repository.OrganizationMembershipRepository;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.onboarding.entity.OrganizationOnboarding;
import com.hireflow.onboarding.entity.TeamInvitation;
import com.hireflow.onboarding.repository.OrganizationOnboardingRepository;
import com.hireflow.onboarding.repository.TeamInvitationRepository;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class OnboardingService {

    private static final Set<String> VALID_TEAM_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER");

    public record RegisterOrgRequest(
            @NotBlank String name,
            String industry,
            String website,
            String companySize,
            String timezone,
            String initialPlanCode
    ) {}

    public record UpdateOnboardingSettingsRequest(
            Long organizationId,
            String industry,
            String website,
            String companySize,
            String timezone,
            String stagesConfig
    ) {}

    public record InviteRequest(
            Long organizationId,
            @NotBlank @Email String email,
            String role
    ) {}

    public record ChecklistStepDto(String key, String label, boolean done, String actionPath) {}

    public record OnboardingStatusDto(
            boolean hasOrganization,
            Long organizationId,
            String organizationName,
            String organizationSlug,
            String industry,
            String website,
            String companySize,
            String timezone,
            String stagesConfig,
            boolean completed,
            int progressPercent,
            List<ChecklistStepDto> checklist
    ) {}

    public record InvitationDto(
            Long id, Long organizationId, String email, String role,
            String token, String status, Instant expiresAt, Instant acceptedAt, Instant createdAt
    ) {}

    public record MemberDto(
            Long id, Long userId, String fullName, String email,
            String role, String status, Instant joinedAt
    ) {}

    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final OrganizationOnboardingRepository onboardingRepository;
    private final TeamInvitationRepository invitationRepository;
    private final JobPostingRepository jobRepository;
    private final UserRepository userRepository;
    private final SubscriptionService subscriptionService;
    private final TenantAccessService tenantAccess;
    private final NotificationService notificationService;
    private final JdbcTemplate jdbcTemplate;

    public OnboardingService(
            OrganizationRepository organizationRepository,
            OrganizationMembershipRepository membershipRepository,
            OrganizationOnboardingRepository onboardingRepository,
            TeamInvitationRepository invitationRepository,
            JobPostingRepository jobRepository,
            UserRepository userRepository,
            SubscriptionService subscriptionService,
            TenantAccessService tenantAccess,
            NotificationService notificationService,
            JdbcTemplate jdbcTemplate) {
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.onboardingRepository = onboardingRepository;
        this.invitationRepository = invitationRepository;
        this.jobRepository = jobRepository;
        this.userRepository = userRepository;
        this.subscriptionService = subscriptionService;
        this.tenantAccess = tenantAccess;
        this.notificationService = notificationService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public OnboardingStatusDto registerOrganization(String email, RegisterOrgRequest req) {
        User user = tenantAccess.getUser(email);

        String baseSlug = req.name().trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (baseSlug.isBlank()) baseSlug = "org";
        String slug = baseSlug + "-" + UUID.randomUUID().toString().substring(0, 6);

        Organization org = new Organization();
        org.setName(req.name().trim());
        org.setSlug(slug);
        org.setIndustry(req.industry());
        org.setWebsite(req.website());
        org.setStatus("ACTIVE");
        org = organizationRepository.save(org);

        OrganizationMembership membership = new OrganizationMembership();
        membership.setOrganization(org);
        membership.setUser(user);
        membership.setRole("ORG_ADMIN");
        membership.setStatus("ACTIVE");
        membershipRepository.save(membership);

        OrganizationOnboarding ob = new OrganizationOnboarding();
        ob.setOrganization(org);
        ob.setCompanySize(req.companySize());
        ob.setTimezone(req.timezone() != null && !req.timezone().isBlank() ? req.timezone() : "UTC");
        ob.setCompletedSteps("REGISTER_ORG");
        onboardingRepository.save(ob);

        // Initialize default retention policy
        jdbcTemplate.update(
                "INSERT INTO organization_retention_settings (organization_id, candidate_retention_days, recording_retention_days, audit_log_retention_days, legal_hold_enabled) VALUES (?, 365, 90, 2555, FALSE)",
                org.getId()
        );

        // Initialize subscription (FREE or Free Trial)
        if (req.initialPlanCode() != null && !"FREE".equalsIgnoreCase(req.initialPlanCode())) {
            subscriptionService.startTrial(email, org.getId(), req.initialPlanCode());
        } else {
            subscriptionService.ensureDefaultSubscription(org);
        }

        tenantAccess.recordAudit(org, user.getEmail(), "REGISTER_ORGANIZATION", "ORGANIZATION", String.valueOf(org.getId()));
        notificationService.createNotification(
                user,
                "Organization Registered: " + org.getName(),
                "Complete your onboarding checklist to launch hiring workflows.",
                "SYSTEM",
                String.valueOf(org.getId())
        );
        return getStatus(email, org.getId());
    }

    @Transactional(readOnly = true)
    public OnboardingStatusDto getStatus(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        List<OrganizationMembership> memberships = tenantAccess.getActiveMemberships(user.getId());
        if (requestedOrgId == null && memberships.isEmpty()) {
            return new OnboardingStatusDto(
                    false, null, null, null, null, null, null, "UTC",
                    "APPLIED,SCREENING,ASSESSMENT,INTERVIEW,OFFER,HIRED", false, 0, List.of()
            );
        }

        Organization org = requestedOrgId != null
                ? tenantAccess.requireMemberOrAuditedAdmin(user, requestedOrgId, "Inspect organization onboarding status")
                : memberships.get(0).getOrganization();

        OrganizationOnboarding ob = onboardingRepository.findByOrganizationId(org.getId())
                .orElseGet(() -> {
                    OrganizationOnboarding created = new OrganizationOnboarding();
                    created.setOrganization(org);
                    return created;
                });

        boolean hasProfile = org.getIndustry() != null && !org.getIndustry().isBlank();
        boolean hasPlan = true;
        boolean hasSettings = ob.getTimezone() != null && !ob.getTimezone().isBlank();
        boolean hasInvited = invitationRepository.countByOrganizationId(org.getId()) > 0
                || membershipRepository.countByOrganizationIdAndStatus(org.getId(), "ACTIVE") > 1;
        boolean hasJob = !jobRepository.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).isEmpty();
        boolean hasStages = ob.getStagesConfig() != null && !ob.getStagesConfig().isBlank();

        List<ChecklistStepDto> checklist = List.of(
                new ChecklistStepDto("REGISTER_ORG", "Register organization workspace", true, "/onboarding"),
                new ChecklistStepDto("VERIFY_EMAIL", "Verify administrator email address", user.isEmailVerified(), "/settings"),
                new ChecklistStepDto("ORG_PROFILE", "Complete company profile & industry", hasProfile, "/onboarding"),
                new ChecklistStepDto("SELECT_PLAN", "Select subscription plan or start trial", hasPlan, "/billing"),
                new ChecklistStepDto("COMPANY_SETTINGS", "Configure timezone & recruitment settings", hasSettings, "/onboarding"),
                new ChecklistStepDto("INVITE_RECRUITERS", "Invite recruiters or interviewers", hasInvited, "/onboarding"),
                new ChecklistStepDto("CREATE_FIRST_JOB", "Publish your first job opening", hasJob, "/jobs"),
                new ChecklistStepDto("CONFIGURE_STAGES", "Configure hiring interview stages", hasStages, "/onboarding")
        );

        long doneCount = checklist.stream().filter(ChecklistStepDto::done).count();
        int percent = (int) Math.round((doneCount * 100.0) / checklist.size());

        return new OnboardingStatusDto(
                true, org.getId(), org.getName(), org.getSlug(), org.getIndustry(), org.getWebsite(),
                ob.getCompanySize(), ob.getTimezone(), ob.getStagesConfig(),
                ob.isCompleted() || percent == 100, percent, checklist
        );
    }

    @Transactional
    public OnboardingStatusDto updateSettings(String email, UpdateOnboardingSettingsRequest req) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, req.organizationId());
        tenantAccess.requireOrgRole(user, org.getId(), Set.of("ORG_ADMIN", "ADMIN"));

        if (req.industry() != null) org.setIndustry(req.industry());
        if (req.website() != null) org.setWebsite(req.website());
        organizationRepository.save(org);

        OrganizationOnboarding ob = onboardingRepository.findByOrganizationId(org.getId())
                .orElseGet(() -> {
                    OrganizationOnboarding created = new OrganizationOnboarding();
                    created.setOrganization(org);
                    return created;
                });
        if (req.companySize() != null) ob.setCompanySize(req.companySize());
        if (req.timezone() != null && !req.timezone().isBlank()) ob.setTimezone(req.timezone());
        if (req.stagesConfig() != null && !req.stagesConfig().isBlank()) ob.setStagesConfig(req.stagesConfig());
        onboardingRepository.save(ob);

        tenantAccess.recordAudit(org, user.getEmail(), "UPDATE_ONBOARDING_SETTINGS", "ORGANIZATION", String.valueOf(org.getId()));
        return getStatus(email, org.getId());
    }

    @Transactional
    public OnboardingStatusDto completeOnboarding(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireOrgRole(user, org.getId(), Set.of("ORG_ADMIN", "ADMIN"));

        OrganizationOnboarding ob = onboardingRepository.findByOrganizationId(org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding record not found"));
        ob.setCompleted(true);
        ob.setCompletedAt(Instant.now());
        onboardingRepository.save(ob);
        tenantAccess.recordAudit(org, user.getEmail(), "COMPLETE_ONBOARDING", "ORGANIZATION", String.valueOf(org.getId()));
        return getStatus(email, org.getId());
    }

    @Transactional
    public InvitationDto createInvitation(String email, InviteRequest req) {
        User inviter = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(inviter, req.organizationId());
        tenantAccess.requireOrgRole(inviter, org.getId(), Set.of("ORG_ADMIN", "RECRUITER", "ADMIN"));

        String normalizedEmail = req.email().trim().toLowerCase();
        String role = req.role() != null ? req.role().trim().toUpperCase() : "RECRUITER";
        if (!VALID_TEAM_ROLES.contains(role)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported team role: " + role);
        }

        long activeSeats = membershipRepository.countByOrganizationIdAndStatus(org.getId(), "ACTIVE");
        subscriptionService.assertCanAddSeat(org.getId(), (int) activeSeats);

        if (invitationRepository.existsByOrganizationIdAndEmailIgnoreCaseAndStatus(org.getId(), normalizedEmail, "PENDING")) {
            throw new ApiException(HttpStatus.CONFLICT, "An active invitation already exists for this email");
        }

        TeamInvitation inv = new TeamInvitation();
        inv.setOrganization(org);
        inv.setEmail(normalizedEmail);
        inv.setRole(role);
        inv.setToken("inv-" + UUID.randomUUID());
        inv.setStatus("PENDING");
        inv.setInvitedBy(inviter);
        inv.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        inv = invitationRepository.save(inv);

        final String inviteToken = inv.getToken();
        final String inviteRole = role;
        userRepository.findByEmail(normalizedEmail).ifPresent(target ->
                notificationService.createNotification(
                        target,
                        "Invitation to join " + org.getName(),
                        "Role: " + inviteRole + ". Open Onboarding to accept your team invitation.",
                        "TEAM_INVITE",
                        inviteToken
                )
        );

        tenantAccess.recordAudit(org, inviter.getEmail(), "INVITE_TEAM_MEMBER:" + role, "TEAM_INVITATION", String.valueOf(inv.getId()));
        return toInvitationDto(inv);
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> listInvitations(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireMemberOrAuditedAdmin(user, org.getId(), "List organization invitations");
        return invitationRepository.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(this::toInvitationDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MemberDto> listMembers(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireMemberOrAuditedAdmin(user, org.getId(), "List organization members");
        return membershipRepository.findByOrganizationIdOrderByJoinedAtAsc(org.getId()).stream()
                .map(m -> new MemberDto(
                        m.getId(), m.getUser().getId(), m.getUser().getFullName(),
                        m.getUser().getEmail(), m.getRole(), m.getStatus(), m.getJoinedAt()
                ))
                .toList();
    }

    @Transactional
    public MemberDto acceptInvitation(String email, String token) {
        User user = tenantAccess.getUser(email);
        TeamInvitation inv = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        if (!"PENDING".equalsIgnoreCase(inv.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invitation is no longer pending");
        }
        if (inv.getExpiresAt().isBefore(Instant.now())) {
            inv.setStatus("EXPIRED");
            invitationRepository.save(inv);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invitation has expired");
        }
        if (!inv.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Invitation email does not match authenticated user");
        }

        Organization org = inv.getOrganization();
        OrganizationMembership membership = membershipRepository.findByOrganizationIdAndUserId(org.getId(), user.getId())
                .orElseGet(() -> {
                    OrganizationMembership created = new OrganizationMembership();
                    created.setOrganization(org);
                    created.setUser(user);
                    return created;
                });
        membership.setRole(inv.getRole());
        membership.setStatus("ACTIVE");
        membership = membershipRepository.save(membership);

        inv.setStatus("ACCEPTED");
        inv.setAcceptedAt(Instant.now());
        invitationRepository.save(inv);

        tenantAccess.recordAudit(org, user.getEmail(), "ACCEPT_TEAM_INVITATION", "ORGANIZATION_MEMBERSHIP", String.valueOf(membership.getId()));
        return new MemberDto(
                membership.getId(), user.getId(), user.getFullName(),
                user.getEmail(), membership.getRole(), membership.getStatus(), membership.getJoinedAt()
        );
    }

    @Transactional
    public void revokeInvitation(String email, Long invitationId) {
        User user = tenantAccess.getUser(email);
        TeamInvitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        tenantAccess.requireOrgRole(user, inv.getOrganization().getId(), Set.of("ORG_ADMIN", "ADMIN"));
        inv.setStatus("REVOKED");
        invitationRepository.save(inv);
        tenantAccess.recordAudit(inv.getOrganization(), user.getEmail(), "REVOKE_INVITATION", "TEAM_INVITATION", String.valueOf(invitationId));
    }

    private InvitationDto toInvitationDto(TeamInvitation inv) {
        return new InvitationDto(
                inv.getId(), inv.getOrganization().getId(), inv.getEmail(), inv.getRole(),
                inv.getToken(), inv.getStatus(), inv.getExpiresAt(), inv.getAcceptedAt(), inv.getCreatedAt()
        );
    }
}
