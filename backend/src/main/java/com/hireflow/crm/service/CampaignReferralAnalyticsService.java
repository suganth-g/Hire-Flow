package com.hireflow.crm.service;

import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.crm.dto.CrmPhase19Dtos.*;
import com.hireflow.crm.entity.*;
import com.hireflow.crm.repository.*;
import com.hireflow.enterprise.entity.JobPosting;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.notification.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class CampaignReferralAnalyticsService {

    private static final Set<String> CRM_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "ADMIN");
    private static final Set<String> ADMIN_EDIT_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    private final RecruitmentCampaignRepository campaignRepo;
    private final CampaignMembershipRepository campMemRepo;
    private final EmployeeReferralRepository referralRepo;
    private final CrmRecruiterTaskRepository taskRepo;
    private final CandidateCrmProfileRepository profileRepo;
    private final TalentPoolRepository poolRepo;
    private final TalentPoolMembershipRepository poolMemRepo;
    private final CandidateSourceRepository sourceRepo;
    private final CandidateEngagementEventRepository engagementRepo;
    private final CandidateConsentRecordRepository consentRepo;
    private final CrmAuditEventRepository auditRepo;
    private final JobPostingRepository jobRepo;
    private final UserRepository userRepo;
    private final CandidateCrmService crmService;
    private final TalentPoolAndSourcingService sourcingService;
    private final EngagementAndPrivacyService engagementPrivacyService;
    private final NotificationService notificationService;
    private final TenantAccessService tenantAccess;
    private final CrmAuditAndScoringHelper helper;

    public CampaignReferralAnalyticsService(
            RecruitmentCampaignRepository campaignRepo,
            CampaignMembershipRepository campMemRepo,
            EmployeeReferralRepository referralRepo,
            CrmRecruiterTaskRepository taskRepo,
            CandidateCrmProfileRepository profileRepo,
            TalentPoolRepository poolRepo,
            TalentPoolMembershipRepository poolMemRepo,
            CandidateSourceRepository sourceRepo,
            CandidateEngagementEventRepository engagementRepo,
            CandidateConsentRecordRepository consentRepo,
            CrmAuditEventRepository auditRepo,
            JobPostingRepository jobRepo,
            UserRepository userRepo,
            CandidateCrmService crmService,
            TalentPoolAndSourcingService sourcingService,
            EngagementAndPrivacyService engagementPrivacyService,
            NotificationService notificationService,
            TenantAccessService tenantAccess,
            CrmAuditAndScoringHelper helper) {
        this.campaignRepo = campaignRepo;
        this.campMemRepo = campMemRepo;
        this.referralRepo = referralRepo;
        this.taskRepo = taskRepo;
        this.profileRepo = profileRepo;
        this.poolRepo = poolRepo;
        this.poolMemRepo = poolMemRepo;
        this.sourceRepo = sourceRepo;
        this.engagementRepo = engagementRepo;
        this.consentRepo = consentRepo;
        this.auditRepo = auditRepo;
        this.jobRepo = jobRepo;
        this.userRepo = userRepo;
        this.crmService = crmService;
        this.sourcingService = sourcingService;
        this.engagementPrivacyService = engagementPrivacyService;
        this.notificationService = notificationService;
        this.tenantAccess = tenantAccess;
        this.helper = helper;
    }

    // --- 1. Recruitment Campaigns ---
    @Transactional(readOnly = true)
    public List<CampaignDto> listCampaigns(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);
        return campaignRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId()).stream()
                .map(this::toCampaignDto)
                .toList();
    }

    @Transactional
    public CampaignDto saveCampaign(String actorEmail, Long campaignId, SaveCampaignRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        if (req.name() == null || req.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Campaign name is required");
        }
        helper.assertSafeInput("campaign.name", req.name());

        RecruitmentCampaign c = campaignId != null
                ? campaignRepo.findByIdAndOrganizationId(campaignId, org.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Campaign not found in organization"))
                : new RecruitmentCampaign();

        c.setOrganizationId(org.getId());
        c.setName(req.name().trim());
        c.setCampaignType(req.campaignType() != null && !req.campaignType().isBlank()
                ? req.campaignType().trim().toUpperCase(Locale.ROOT) : "GENERAL_TALENT");
        c.setObjective(req.objective() != null ? req.objective().trim() : "");
        c.setTargetPoolIds(joinLongs(req.targetPoolIds()));
        c.setAssociatedJobIds(joinLongs(req.associatedJobIds()));
        c.setAssignedRecruiterEmails(req.assignedRecruiters() != null ? String.join(",", req.assignedRecruiters()) : actorEmail);
        if (c.getId() == null) {
            c.setStatus("DRAFT");
            c.setCreatedByEmail(actorEmail);
        }
        c = campaignRepo.save(c);

        helper.recordAudit(org.getId(), actorEmail, "CAMPAIGN", campaignId == null ? "CAMPAIGN_CREATED" : "CAMPAIGN_UPDATED",
                "RECRUITMENT_CAMPAIGN", String.valueOf(c.getId()), "INFO", "Saved campaign '" + c.getName() + "'");
        return toCampaignDto(c);
    }

    @Transactional
    public CampaignDto updateCampaignStatus(String actorEmail, Long campaignId, Long orgId, String status) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        RecruitmentCampaign c = campaignRepo.findByIdAndOrganizationId(campaignId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found in organization"));
        String st = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("DRAFT", "ACTIVE", "PAUSED", "COMPLETED", "ARCHIVED").contains(st)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid campaign status: " + st);
        }
        c.setStatus(st);
        if ("ACTIVE".equals(st) && c.getStartsAt() == null) c.setStartsAt(Instant.now());
        if ("COMPLETED".equals(st)) c.setEndsAt(Instant.now());
        c = campaignRepo.save(c);

        helper.recordAudit(org.getId(), actorEmail, "CAMPAIGN", "CAMPAIGN_STATUS_" + st,
                "RECRUITMENT_CAMPAIGN", String.valueOf(c.getId()), "INFO", "Campaign status set to " + st);
        return toCampaignDto(c);
    }

    @Transactional
    public Map<String, Object> addCandidatesAndDispatchCampaign(
            String actorEmail, Long campaignId, Long orgId, List<Long> candidateProfileIds,
            String channel, String subject, String message) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        RecruitmentCampaign c = campaignRepo.findByIdAndOrganizationId(campaignId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found in organization"));
        if (!"ACTIVE".equals(c.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Campaign must be ACTIVE to dispatch consented outreach");
        }

        int targeted = 0;
        int dispatched = 0;
        int suppressed = 0;
        for (Long cid : candidateProfileIds) {
            CandidateCrmProfile cp = profileRepo.findByIdAndOrganizationId(cid, org.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Candidate #" + cid + " not found in organization"));

            CampaignMembership mem = campMemRepo.findByCampaignIdAndCandidateProfileId(c.getId(), cp.getId())
                    .orElseGet(() -> {
                        CampaignMembership m = new CampaignMembership();
                        m.setOrganizationId(org.getId());
                        m.setCampaignId(c.getId());
                        m.setCandidateProfileId(cp.getId());
                        m.setAddedByEmail(actorEmail);
                        return m;
                    });
            targeted++;

            EngagementEventDto ev = engagementPrivacyService.sendOutreach(actorEmail, new SendOutreachRequest(
                    org.getId(), cp.getId(), channel != null ? channel : "IN_APP", null, subject, message, true
            ));
            if ("SUPPRESSED_BY_CONSENT".equals(ev.deliveryStatus())) {
                mem.setEngagementState("SUPPRESSED_BY_PREFERENCE");
                suppressed++;
            } else {
                mem.setEngagementState("CONTACTED");
                mem.setLastContactedAt(Instant.now());
                dispatched++;
            }
            campMemRepo.save(mem);
        }
        return Map.of("campaignId", c.getId(), "targeted", targeted, "attemptedOrSent", dispatched, "suppressedByConsent", suppressed);
    }

    // --- 2. Employee Referrals (Strict Referrer Confidentiality) ---
    @Transactional(readOnly = true)
    public ReferralDashboardDto getReferralDashboard(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        boolean canSeeConfidential = hasAnyRole(actor, ADMIN_EDIT_ROLES);
        List<EmployeeReferral> all = canSeeConfidential
                ? referralRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId())
                : referralRepo.findByOrganizationIdAndReferrerEmailOrderByCreatedAtDesc(org.getId(), actorEmail);

        long pending = all.stream().filter(r -> "SUBMITTED".equals(r.getReferralStatus())).count();
        long review = all.stream().filter(r -> "UNDER_REVIEW".equals(r.getReferralStatus())).count();
        long interview = all.stream().filter(r -> "INTERVIEWING".equals(r.getReferralStatus())).count();
        long completed = all.stream().filter(r -> Set.of("COMPLETED", "HIRED", "NOT_SELECTED").contains(r.getReferralStatus())).count();

        List<ReferralDto> dtos = all.stream().map(r -> toReferralDto(r, org.getId(), canSeeConfidential)).toList();
        return new ReferralDashboardDto(all.size(), pending, review, interview, completed, dtos);
    }

    @Transactional
    public ReferralDto submitReferral(String actorEmail, SubmitReferralRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireMember(actor, org.getId());

        if (req.candidateName() == null || req.candidateName().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "candidateName is required");
        }
        String normEmail = helper.normalizeEmail(req.candidateEmail());
        helper.assertSafeInput("referral.comments", req.comments());

        JobPosting job = null;
        if (req.jobId() != null) {
            job = jobRepo.findById(req.jobId())
                    .orElseThrow(() -> new ResourceNotFoundException("Job posting not found"));
            if (!Objects.equals(job.getOrganization().getId(), org.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Cannot refer candidate to another organization's job");
            }
        }

        // Link existing CRM profile or create safely without duplicating email
        CandidateCrmProfile profile = profileRepo.findByOrganizationIdAndNormalizedEmail(org.getId(), normEmail).orElse(null);
        if (profile == null) {
            CandidateCrmProfile np = new CandidateCrmProfile();
            np.setOrganizationId(org.getId());
            np.setFullName(req.candidateName().trim());
            np.setEmail(normEmail);
            np.setNormalizedEmail(normEmail);
            np.setPhone(req.phone());
            np.setNormalizedPhone(helper.normalizePhone(req.phone()));
            np.setSkills(req.skills());
            np.setPrimarySource("EMPLOYEE_REFERRAL");
            np.setEngagementStatus("NEW");
            np.setCreatedByEmail(actorEmail);
            profile = profileRepo.save(np);
        }

        EmployeeReferral ref = new EmployeeReferral();
        ref.setOrganizationId(org.getId());
        ref.setReferrerUserId(actor.getId());
        ref.setReferrerEmail(actorEmail);
        ref.setCandidateProfileId(profile.getId());
        ref.setCandidateName(req.candidateName().trim());
        ref.setCandidateEmail(normEmail);
        ref.setJobId(job != null ? job.getId() : null);
        ref.setAssignedRecruiterEmail(profile.getAssignedRecruiterEmail());
        ref.setReferralStatus("SUBMITTED");
        ref.setReferrerComments(req.comments());
        ref = referralRepo.save(ref);

        CandidateSource src = new CandidateSource();
        src.setOrganizationId(org.getId());
        src.setCandidateProfileId(profile.getId());
        src.setSourceType("EMPLOYEE_REFERRAL");
        src.setSourceName("Employee Referral by " + actorEmail);
        src.setReferrerEmail(actorEmail);
        src.setConversionStage("SOURCED");
        sourceRepo.save(src);

        notificationService.createNotification(actor, "Referral Received: " + ref.getCandidateName(),
                "Your referral has been logged for recruiter review.", "REFERRAL", String.valueOf(ref.getId()));
        helper.recordAudit(org.getId(), actorEmail, "REFERRAL", "REFERRAL_SUBMITTED",
                "EMPLOYEE_REFERRAL", String.valueOf(ref.getId()), "INFO", "Referred candidate " + normEmail);

        return toReferralDto(ref, org.getId(), hasAnyRole(actor, ADMIN_EDIT_ROLES));
    }

    @Transactional
    public ReferralDto updateReferralStatus(String actorEmail, Long referralId, Long orgId, String status, String assignedRecruiter) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        EmployeeReferral ref = referralRepo.findByIdAndOrganizationId(referralId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Referral not found in organization"));
        String st = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("SUBMITTED", "UNDER_REVIEW", "INTERVIEWING", "COMPLETED", "NOT_SELECTED").contains(st)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid referral status: " + st);
        }
        ref.setReferralStatus(st);
        if (assignedRecruiter != null && !assignedRecruiter.isBlank()) {
            ref.setAssignedRecruiterEmail(assignedRecruiter.trim().toLowerCase(Locale.ROOT));
        }
        ref = referralRepo.save(ref);

        if ("INTERVIEWING".equals(st) && ref.getCandidateProfileId() != null) {
            sourceRepo.findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(org.getId(), ref.getCandidateProfileId())
                    .stream().filter(s -> "EMPLOYEE_REFERRAL".equals(s.getSourceType())).findFirst()
                    .ifPresent(s -> {
                        s.setConversionStage("INTERVIEWED");
                        sourceRepo.save(s);
                    });
        }
        helper.recordAudit(org.getId(), actorEmail, "REFERRAL", "REFERRAL_STATUS_UPDATED",
                "EMPLOYEE_REFERRAL", String.valueOf(ref.getId()), "INFO", "Updated status=" + st);
        return toReferralDto(ref, org.getId(), true);
    }

    // --- 3. Recruiter Tasks, Reminders & Productivity ---
    @Transactional(readOnly = true)
    public List<RecruiterTaskDto> listTasks(String actorEmail, Long orgId, String status, String assigneeEmail) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        List<CrmRecruiterTask> list = assigneeEmail != null && !assigneeEmail.isBlank()
                ? taskRepo.findByOrganizationIdAndAssignedToEmailOrderByDueAtAscCreatedAtDesc(org.getId(), assigneeEmail.trim().toLowerCase(Locale.ROOT))
                : taskRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());

        String st = status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)
                ? status.trim().toUpperCase(Locale.ROOT) : null;
        return list.stream()
                .filter(t -> st == null || st.equalsIgnoreCase(t.getStatus()))
                .map(t -> toTaskDto(t, org.getId()))
                .toList();
    }

    @Transactional
    public RecruiterTaskDto createTask(String actorEmail, CreateRecruiterTaskRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        if (req.title() == null || req.title().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Task title is required");
        }
        if (req.candidateProfileId() != null) {
            profileRepo.findByIdAndOrganizationId(req.candidateProfileId(), org.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));
        }

        CrmRecruiterTask task = new CrmRecruiterTask();
        task.setOrganizationId(org.getId());
        task.setCandidateProfileId(req.candidateProfileId());
        task.setCampaignId(req.campaignId());
        task.setTaskKind(req.taskKind() != null && !req.taskKind().isBlank() ? req.taskKind().trim().toUpperCase(Locale.ROOT) : "FOLLOW_UP");
        task.setTitle(req.title().trim());
        task.setDescription(req.description());
        task.setAssignedToEmail(req.assignedToEmail() != null && !req.assignedToEmail().isBlank()
                ? req.assignedToEmail().trim().toLowerCase(Locale.ROOT) : actorEmail);
        task.setPriority(req.priority() != null && !req.priority().isBlank() ? req.priority().trim().toUpperCase(Locale.ROOT) : "MEDIUM");
        task.setStatus("PENDING");
        task.setDueAt(req.dueAt() != null ? req.dueAt() : Instant.now().plus(2, ChronoUnit.DAYS));
        task.setCreatedByEmail(actorEmail);
        task = taskRepo.save(task);
        return toTaskDto(task, org.getId());
    }

    @Transactional
    public RecruiterTaskDto completeTask(String actorEmail, Long taskId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        CrmRecruiterTask task = taskRepo.findByIdAndOrganizationId(taskId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter task not found in organization"));
        task.setStatus("COMPLETED");
        task.setCompletedAt(Instant.now());
        task = taskRepo.save(task);

        if (task.getCandidateProfileId() != null) {
            crmService.logActivityInternal(org.getId(), task.getCandidateProfileId(), "FOLLOW_UP",
                    "Completed task: " + task.getTitle(), task.getDescription(), "COMPLETED", actorEmail);
        }
        return toTaskDto(task, org.getId());
    }

    @Scheduled(fixedDelay = 300000)
    @Transactional
    public void sendDueTaskReminders() {
        List<CrmRecruiterTask> due = taskRepo.findByStatusAndReminderSentFalseAndDueAtBefore("PENDING", Instant.now());
        for (CrmRecruiterTask t : due) {
            userRepo.findByEmail(t.getAssignedToEmail().toLowerCase(Locale.ROOT)).ifPresent(u ->
                    notificationService.createNotification(u,
                            "CRM Follow-Up Due: " + t.getTitle(),
                            "Assigned " + t.getTaskKind() + " is due (" + t.getDueAt() + ").",
                            "CRM_REMINDER", String.valueOf(t.getId())));
            t.setReminderSent(true);
            taskRepo.save(t);
        }
    }

    // --- 4. Database-Backed CRM Analytics & Audit Events ---
    @Transactional(readOnly = true)
    public CrmAnalyticsDto getAnalytics(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        List<CandidateCrmProfile> profiles = profileRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId());
        long archived = profiles.stream().filter(p -> "ARCHIVED".equalsIgnoreCase(p.getEngagementStatus())).count();
        long active = profiles.size() - archived;
        Instant thirtyDaysAgo = Instant.now().minus(30, ChronoUnit.DAYS);
        long newLast30 = profiles.stream().filter(p -> p.getCreatedAt().isAfter(thirtyDaysAgo)).count();

        Map<String, Long> bySource = new LinkedHashMap<>();
        Map<String, Long> topSkills = new LinkedHashMap<>();
        for (CandidateCrmProfile p : profiles) {
            bySource.merge(p.getPrimarySource(), 1L, Long::sum);
            if (p.getSkills() != null) {
                for (String sk : p.getSkills().split(",")) {
                    String clean = sk.trim();
                    if (!clean.isBlank()) topSkills.merge(clean, 1L, Long::sum);
                }
            }
        }

        List<TalentPool> pools = poolRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId());
        Map<String, Long> byPool = new LinkedHashMap<>();
        for (TalentPool tp : pools) {
            byPool.put(tp.getName(), poolMemRepo.countByPoolId(tp.getId()));
        }

        List<RecruitmentCampaign> campaigns = campaignRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId());
        long activeCampaigns = campaigns.stream().filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus())).count();

        List<EmployeeReferral> refs = referralRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        Map<String, Long> refStatusCounts = new LinkedHashMap<>();
        for (EmployeeReferral r : refs) {
            refStatusCounts.merge(r.getReferralStatus(), 1L, Long::sum);
        }

        Map<String, Long> deliveryCounts = new LinkedHashMap<>();
        for (CandidateEngagementEvent ev : engagementRepo.findByOrganizationIdOrderByOccurredAtDesc(org.getId())) {
            deliveryCounts.merge(ev.getDeliveryStatus(), 1L, Long::sum);
        }

        List<CrmRecruiterTask> tasks = taskRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        long openTasks = tasks.stream().filter(t -> "PENDING".equals(t.getStatus())).count();
        long compTasks = tasks.stream().filter(t -> "COMPLETED".equals(t.getStatus())).count();

        long withdrawnCount = 0;
        for (CandidateCrmProfile p : profiles) {
            boolean withdrawn = consentRepo.findByOrganizationIdAndCandidateProfileIdOrderByRecordedAtDesc(org.getId(), p.getId())
                    .stream().anyMatch(c -> !c.isGranted());
            if (withdrawn) withdrawnCount++;
        }

        Map<String, Map<String, Long>> byRecruiter = new LinkedHashMap<>();
        for (CandidateCrmProfile p : profiles) {
            String rec = p.getAssignedRecruiterEmail() != null ? p.getAssignedRecruiterEmail() : "Unassigned";
            byRecruiter.computeIfAbsent(rec, k -> new HashMap<>()).merge("candidates", 1L, Long::sum);
        }
        for (CrmRecruiterTask t : tasks) {
            String rec = t.getAssignedToEmail();
            byRecruiter.computeIfAbsent(rec, k -> new HashMap<>())
                    .merge("PENDING".equals(t.getStatus()) ? "openTasks" : "completedTasks", 1L, Long::sum);
        }
        List<Map<String, Object>> workload = new ArrayList<>();
        for (Map.Entry<String, Map<String, Long>> e : byRecruiter.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("recruiterEmail", e.getKey());
            row.put("assignedCandidates", e.getValue().getOrDefault("candidates", 0L));
            row.put("openTasks", e.getValue().getOrDefault("openTasks", 0L));
            row.put("completedTasks", e.getValue().getOrDefault("completedTasks", 0L));
            workload.add(row);
        }

        return new CrmAnalyticsDto(
                profiles.size(), active, archived, newLast30, pools.size(), activeCampaigns, refs.size(),
                openTasks, compTasks, withdrawnCount, bySource, byPool, topSkills,
                deliveryCounts, refStatusCounts, sourcingService.computeSourceFunnel(org.getId()),
                workload, Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public List<CrmAuditEvent> listAuditEvents(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);
        return auditRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream().limit(100).toList();
    }

    private CampaignDto toCampaignDto(RecruitmentCampaign c) {
        return new CampaignDto(
                c.getId(), c.getOrganizationId(), c.getName(), c.getCampaignType(), c.getObjective(),
                c.getStatus(), parseLongs(c.getTargetPoolIds()), parseLongs(c.getAssociatedJobIds()),
                c.getAssignedRecruiterEmails() != null
                        ? Arrays.stream(c.getAssignedRecruiterEmails().split(",")).map(String::trim).filter(s -> !s.isBlank()).toList()
                        : List.of(),
                campMemRepo.countByCampaignId(c.getId()), c.getApplicationsGenerated(),
                c.getInterviewConversions(), c.getCreatedByEmail(), c.getUpdatedAt()
        );
    }

    private ReferralDto toReferralDto(EmployeeReferral r, Long orgId, boolean canSeeConfidential) {
        String jobTitle = r.getJobId() != null
                ? jobRepo.findById(r.getJobId()).filter(j -> Objects.equals(j.getOrganization().getId(), orgId))
                        .map(JobPosting::getTitle).orElse("Job #" + r.getJobId())
                : "General Talent Referral";
        // Strictly conceal confidential internal recruiter notes/assignments from standard non-recruiter referrers
        return new ReferralDto(
                r.getId(), r.getOrganizationId(),
                canSeeConfidential ? r.getCandidateProfileId() : null,
                r.getCandidateName(),
                canSeeConfidential ? r.getCandidateEmail() : maskEmail(r.getCandidateEmail()),
                r.getJobId(), jobTitle, r.getReferrerEmail(),
                canSeeConfidential ? r.getAssignedRecruiterEmail() : null,
                r.getReferralStatus(),
                canSeeConfidential ? r.getReferrerComments() : "[Confidential evaluation & notes protected]",
                !canSeeConfidential,
                r.getCreatedAt()
        );
    }

    private RecruiterTaskDto toTaskDto(CrmRecruiterTask t, Long orgId) {
        String candName = t.getCandidateProfileId() != null
                ? profileRepo.findByIdAndOrganizationId(t.getCandidateProfileId(), orgId).map(CandidateCrmProfile::getFullName).orElse(null)
                : null;
        return new RecruiterTaskDto(t.getId(), t.getOrganizationId(), t.getCandidateProfileId(), candName,
                t.getCampaignId(), t.getTaskKind(), t.getTitle(), t.getDescription(),
                t.getAssignedToEmail(), t.getPriority(), t.getStatus(), t.getDueAt(),
                t.isReminderSent(), t.getCompletedAt(), t.getCreatedAt());
    }

    private boolean hasAnyRole(User actor, Set<String> roleSet) {
        return actor.getRoles().stream().anyMatch(r -> roleSet.contains(r.getName().toUpperCase(Locale.ROOT)));
    }

    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String joinLongs(List<Long> list) {
        if (list == null || list.isEmpty()) return "";
        return String.join(",", list.stream().map(String::valueOf).toList());
    }

    private List<Long> parseLongs(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        List<Long> out = new ArrayList<>();
        for (String p : csv.split(",")) {
            try {
                if (!p.isBlank()) out.add(Long.parseLong(p.trim()));
            } catch (NumberFormatException ignored) {}
        }
        return out;
    }
}
