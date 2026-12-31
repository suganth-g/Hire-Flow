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
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class CandidateCrmService {

    private static final Set<String> CRM_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "ADMIN");
    private static final Set<String> EDIT_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    private final CandidateCrmProfileRepository profileRepo;
    private final CandidateTagRepository tagRepo;
    private final CandidateNoteRepository noteRepo;
    private final CandidateActivityRepository activityRepo;
    private final CandidateRelationshipRepository relRepo;
    private final CandidateSourceRepository sourceRepo;
    private final TalentPoolMembershipRepository poolMembershipRepo;
    private final TalentPoolRepository poolRepo;
    private final CandidateCommunicationPreferenceRepository prefRepo;
    private final CandidateConsentRecordRepository consentRepo;
    private final CandidateEngagementEventRepository engagementRepo;
    private final CrmRecruiterTaskRepository taskRepo;
    private final UserRepository userRepo;
    private final JobPostingRepository jobRepo;
    private final TenantAccessService tenantAccess;
    private final CrmAuditAndScoringHelper helper;
    private final JdbcTemplate jdbcTemplate;

    public CandidateCrmService(
            CandidateCrmProfileRepository profileRepo,
            CandidateTagRepository tagRepo,
            CandidateNoteRepository noteRepo,
            CandidateActivityRepository activityRepo,
            CandidateRelationshipRepository relRepo,
            CandidateSourceRepository sourceRepo,
            TalentPoolMembershipRepository poolMembershipRepo,
            TalentPoolRepository poolRepo,
            CandidateCommunicationPreferenceRepository prefRepo,
            CandidateConsentRecordRepository consentRepo,
            CandidateEngagementEventRepository engagementRepo,
            CrmRecruiterTaskRepository taskRepo,
            UserRepository userRepo,
            JobPostingRepository jobRepo,
            TenantAccessService tenantAccess,
            CrmAuditAndScoringHelper helper,
            JdbcTemplate jdbcTemplate) {
        this.profileRepo = profileRepo;
        this.tagRepo = tagRepo;
        this.noteRepo = noteRepo;
        this.activityRepo = activityRepo;
        this.relRepo = relRepo;
        this.sourceRepo = sourceRepo;
        this.poolMembershipRepo = poolMembershipRepo;
        this.poolRepo = poolRepo;
        this.prefRepo = prefRepo;
        this.consentRepo = consentRepo;
        this.engagementRepo = engagementRepo;
        this.taskRepo = taskRepo;
        this.userRepo = userRepo;
        this.jobRepo = jobRepo;
        this.tenantAccess = tenantAccess;
        this.helper = helper;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PagedResult<CandidateCrmSummaryDto> listCandidates(
            String actorEmail, Long orgId, String search, String status, String source, int page, int size, String sortDir) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        String st = status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)
                ? status.trim().toUpperCase(Locale.ROOT) : null;
        String src = source != null && !source.isBlank() && !"ALL".equalsIgnoreCase(source)
                ? source.trim().toUpperCase(Locale.ROOT) : null;

        List<CandidateCrmProfile> all = profileRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId());
        if ("ASC".equalsIgnoreCase(sortDir)) {
            all = new ArrayList<>(all);
            all.sort(Comparator.comparing(CandidateCrmProfile::getUpdatedAt));
        }

        List<CandidateCrmProfile> filtered = all.stream().filter(p -> {
            if (st != null && !st.equalsIgnoreCase(p.getEngagementStatus())) return false;
            if (st == null && "ARCHIVED".equalsIgnoreCase(p.getEngagementStatus())) return false;
            if (src != null && !src.equalsIgnoreCase(p.getPrimarySource())) return false;
            if (!q.isBlank()) {
                String corpus = (p.getFullName() + " " + p.getEmail() + " " + safe(p.getHeadline())
                        + " " + safe(p.getSkills()) + " " + safe(p.getLocation())).toLowerCase(Locale.ROOT);
                return corpus.contains(q);
            }
            return true;
        }).toList();

        int safeSize = Math.max(1, Math.min(50, size));
        int totalPages = Math.max(1, (int) Math.ceil((double) filtered.size() / safeSize));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int from = safePage * safeSize;
        int to = Math.min(filtered.size(), from + safeSize);

        List<CandidateCrmSummaryDto> items = filtered.subList(from, to).stream()
                .map(p -> toSummaryDto(p, null))
                .toList();

        return new PagedResult<>(items, safePage, safeSize, filtered.size(), totalPages);
    }

    @Transactional
    public CandidateCrmSummaryDto createCandidate(String actorEmail, CreateCandidateCrmRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), EDIT_ROLES);

        if (req.fullName() == null || req.fullName().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Candidate fullName is required");
        }
        helper.assertSafeInput("fullName", req.fullName());
        helper.assertSafeInput("headline", req.headline());
        String normEmail = helper.normalizeEmail(req.email());

        Optional<CandidateCrmProfile> existingByEmail = profileRepo.findByOrganizationIdAndNormalizedEmail(org.getId(), normEmail);
        if (existingByEmail.isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Duplicate candidate profile prevented: email '" + normEmail + "' already exists as profile #"
                            + existingByEmail.get().getId() + ". Auto-merge is disabled for safety.");
        }

        String normPhone = helper.normalizePhone(req.phone());
        String duplicateWarning = null;
        if (normPhone != null) {
            List<CandidateCrmProfile> phoneMatches = profileRepo.findByOrganizationIdAndNormalizedPhone(org.getId(), normPhone);
            if (!phoneMatches.isEmpty()) {
                duplicateWarning = "Potential duplicate warning: phone number matches existing profile #"
                        + phoneMatches.get(0).getId() + " (" + phoneMatches.get(0).getEmail() + "). Kept separate pending manual review.";
            }
        }

        CandidateCrmProfile p = new CandidateCrmProfile();
        p.setOrganizationId(org.getId());
        userRepo.findByEmail(normEmail).ifPresent(u -> p.setUserId(u.getId()));
        p.setFullName(req.fullName().trim());
        p.setEmail(normEmail);
        p.setNormalizedEmail(normEmail);
        p.setPhone(req.phone() != null ? req.phone().trim() : null);
        p.setNormalizedPhone(normPhone);
        p.setLocation(req.location() != null ? req.location().trim() : null);
        p.setHeadline(req.headline() != null ? req.headline().trim() : null);
        p.setAvatarUrl(req.avatarUrl());
        p.setResumeUrl(req.resumeUrl());
        p.setPortfolioUrl(req.portfolioUrl());
        p.setLinkedinUrl(req.linkedinUrl());
        p.setGithubUrl(req.githubUrl());
        p.setCurrentCompany(req.currentCompany() != null ? req.currentCompany().trim() : null);
        p.setCurrentTitle(req.currentTitle() != null ? req.currentTitle().trim() : null);
        p.setSkills(req.skills() != null ? req.skills().trim() : null);
        p.setWorkExperience(req.workExperience() != null ? req.workExperience().trim() : null);
        p.setEducation(req.education() != null ? req.education().trim() : null);
        p.setExperienceYears(req.experienceYears() != null ? Math.max(0, req.experienceYears()) : 0);
        p.setAvailabilityStatus(req.availabilityStatus() != null && !req.availabilityStatus().isBlank()
                ? req.availabilityStatus().trim().toUpperCase(Locale.ROOT) : "UNSPECIFIED");
        p.setInterestLevel(req.interestLevel() != null && !req.interestLevel().isBlank()
                ? req.interestLevel().trim().toUpperCase(Locale.ROOT) : "WARM");
        p.setPrimarySource(req.primarySource() != null && !req.primarySource().isBlank()
                ? req.primarySource().trim().toUpperCase(Locale.ROOT) : "DIRECT_APPLICATION");
        p.setAssignedRecruiterEmail(req.assignedRecruiterEmail() != null && !req.assignedRecruiterEmail().isBlank()
                ? req.assignedRecruiterEmail().trim().toLowerCase(Locale.ROOT) : actorEmail);
        p.setEngagementStatus("NEW");
        p.setProfileVisibility(req.profileVisibility() != null && !req.profileVisibility().isBlank()
                ? req.profileVisibility().trim().toUpperCase(Locale.ROOT) : "ORG_RESTRICTED");
        p.setCreatedByEmail(actorEmail);
        p.setLastEngagedAt(Instant.now());
        CandidateCrmProfile saved = profileRepo.save(p);

        // Initialize default communication preferences
        CandidateCommunicationPreference pref = new CandidateCommunicationPreference();
        pref.setOrganizationId(org.getId());
        pref.setCandidateProfileId(saved.getId());
        pref.setEmailOptIn(true);
        pref.setInAppOptIn(true);
        pref.setCampaignOptIn(true);
        pref.setDoNotContact(false);
        pref.setUpdatedByEmail(actorEmail);
        prefRepo.save(pref);

        // Record primary source attribution
        CandidateSource src = new CandidateSource();
        src.setOrganizationId(org.getId());
        src.setCandidateProfileId(saved.getId());
        src.setSourceType(saved.getPrimarySource());
        src.setSourceName(req.sourceName() != null && !req.sourceName().isBlank() ? req.sourceName().trim() : saved.getPrimarySource());
        src.setCampaignName(req.campaignName());
        src.setConversionStage("SOURCED");
        sourceRepo.save(src);

        if (req.tags() != null) {
            for (String t : req.tags()) {
                addTagInternal(org.getId(), saved.getId(), t, actorEmail);
            }
        }
        helper.recomputeEngagementIndicator(saved, pref);
        helper.recordAudit(org.getId(), actorEmail, "CRM", "CANDIDATE_CREATED", "CANDIDATE_CRM_PROFILE",
                String.valueOf(saved.getId()), "INFO", "Created CRM profile for " + saved.getEmail());

        return toSummaryDto(saved, duplicateWarning);
    }

    @Transactional
    public CandidateCrmSummaryDto updateCandidate(String actorEmail, Long profileId, UpdateCandidateCrmRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), EDIT_ROLES);

        CandidateCrmProfile p = profileRepo.findByIdAndOrganizationId(profileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        if (req.fullName() != null && !req.fullName().isBlank()) p.setFullName(req.fullName().trim());
        if (req.phone() != null) {
            p.setPhone(req.phone().trim());
            p.setNormalizedPhone(helper.normalizePhone(req.phone()));
        }
        if (req.location() != null) p.setLocation(req.location().trim());
        if (req.headline() != null) p.setHeadline(req.headline().trim());
        if (req.avatarUrl() != null) p.setAvatarUrl(req.avatarUrl());
        if (req.resumeUrl() != null) p.setResumeUrl(req.resumeUrl());
        if (req.portfolioUrl() != null) p.setPortfolioUrl(req.portfolioUrl());
        if (req.linkedinUrl() != null) p.setLinkedinUrl(req.linkedinUrl());
        if (req.githubUrl() != null) p.setGithubUrl(req.githubUrl());
        if (req.currentCompany() != null) p.setCurrentCompany(req.currentCompany().trim());
        if (req.currentTitle() != null) p.setCurrentTitle(req.currentTitle().trim());
        if (req.skills() != null) p.setSkills(req.skills().trim());
        if (req.workExperience() != null) p.setWorkExperience(req.workExperience().trim());
        if (req.education() != null) p.setEducation(req.education().trim());
        if (req.experienceYears() != null) p.setExperienceYears(Math.max(0, req.experienceYears()));
        if (req.availabilityStatus() != null && !req.availabilityStatus().isBlank()) {
            p.setAvailabilityStatus(req.availabilityStatus().trim().toUpperCase(Locale.ROOT));
        }
        if (req.interestLevel() != null && !req.interestLevel().isBlank()) {
            p.setInterestLevel(req.interestLevel().trim().toUpperCase(Locale.ROOT));
        }
        if (req.assignedRecruiterEmail() != null) {
            p.setAssignedRecruiterEmail(req.assignedRecruiterEmail().trim().toLowerCase(Locale.ROOT));
        }
        if (req.engagementStatus() != null && !req.engagementStatus().isBlank()) {
            p.setEngagementStatus(req.engagementStatus().trim().toUpperCase(Locale.ROOT));
        }
        if (req.profileVisibility() != null && !req.profileVisibility().isBlank()) {
            p.setProfileVisibility(req.profileVisibility().trim().toUpperCase(Locale.ROOT));
        }

        CandidateCrmProfile saved = profileRepo.save(p);
        CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), saved.getId()).orElse(null);
        helper.recomputeEngagementIndicator(saved, pref);
        helper.recordAudit(org.getId(), actorEmail, "CRM", "CANDIDATE_UPDATED", "CANDIDATE_CRM_PROFILE",
                String.valueOf(saved.getId()), "INFO", "Updated CRM profile #" + saved.getId());
        return toSummaryDto(saved, null);
    }

    @Transactional
    public CandidateCrmSummaryDto archiveOrRestore(String actorEmail, Long profileId, Long orgId, boolean archive) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), EDIT_ROLES);

        CandidateCrmProfile p = profileRepo.findByIdAndOrganizationId(profileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));
        if (archive) {
            p.setEngagementStatus("ARCHIVED");
            p.setArchivedAt(Instant.now());
        } else {
            p.setEngagementStatus("NURTURING");
            p.setArchivedAt(null);
        }
        p = profileRepo.save(p);
        helper.recordAudit(org.getId(), actorEmail, "CRM", archive ? "CANDIDATE_ARCHIVED" : "CANDIDATE_RESTORED",
                "CANDIDATE_CRM_PROFILE", String.valueOf(p.getId()), "INFO",
                (archive ? "Archived" : "Restored") + " candidate CRM profile #" + p.getId());
        return toSummaryDto(p, null);
    }

    @Transactional(readOnly = true)
    public CandidateCrmDetailDto getCandidateDetail(String actorEmail, Long profileId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        CandidateCrmProfile p = profileRepo.findByIdAndOrganizationId(profileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        List<CandidateNoteDto> notes = noteRepo.findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(org.getId(), p.getId())
                .stream().map(n -> new CandidateNoteDto(n.getId(), n.getAuthorEmail(), n.getNoteBody(), n.getVisibility(), n.getCreatedAt()))
                .toList();
        List<CandidateActivityDto> acts = activityRepo.findByOrganizationIdAndCandidateProfileIdOrderByOccurredAtDesc(org.getId(), p.getId())
                .stream().map(a -> new CandidateActivityDto(a.getId(), a.getActivityType(), a.getSubject(), a.getDetails(), a.getOutcome(), a.getActorEmail(), a.getOccurredAt()))
                .toList();
        List<CandidateRelationshipDto> rels = relRepo.findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(org.getId(), p.getId())
                .stream().map(r -> new CandidateRelationshipDto(r.getId(), r.getRelatedResourceType(), r.getRelatedResourceId(), r.getRelationshipLabel(), r.getStatus(), r.getCreatedAt()))
                .toList();
        List<CandidateSourceDto> sources = sourceRepo.findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(org.getId(), p.getId())
                .stream().map(s -> new CandidateSourceDto(s.getId(), s.getCandidateProfileId(), s.getSourceType(), s.getSourceName(), s.getCampaignName(), s.getReferrerEmail(), s.getConversionStage(), s.getNotes(), s.getCreatedAt()))
                .toList();
        List<TalentPoolSummaryDto> pools = poolMembershipRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), p.getId())
                .stream()
                .map(m -> poolRepo.findByIdAndOrganizationId(m.getPoolId(), org.getId()).orElse(null))
                .filter(Objects::nonNull)
                .map(tp -> new TalentPoolSummaryDto(
                        tp.getId(), tp.getOrganizationId(), tp.getName(), tp.getCategory(), tp.isCustomCategory(),
                        tp.getDescription(), tp.getTags(), tp.getVisibility(),
                        Arrays.stream(tp.getAllowedRoles().split(",")).map(String::trim).toList(),
                        tp.getOwnerEmail(), tp.getStatus(), poolMembershipRepo.countByPoolId(tp.getId()), tp.getUpdatedAt()))
                .toList();
        List<EngagementEventDto> engagements = engagementRepo.findByOrganizationIdAndCandidateProfileIdOrderByOccurredAtDesc(org.getId(), p.getId())
                .stream().map(e -> new EngagementEventDto(e.getId(), e.getCandidateProfileId(), e.getChannel(), e.getDirection(),
                        e.getSubject(), e.getMessageExcerpt(), e.getDeliveryStatus(), e.getProviderError(), e.getActorEmail(), e.getOccurredAt()))
                .toList();

        CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), p.getId()).orElse(null);
        CommunicationPrefDto prefDto = pref != null
                ? new CommunicationPrefDto(p.getId(), pref.isEmailOptIn(), pref.isInAppOptIn(), pref.isCampaignOptIn(),
                pref.getPreferredChannel(), pref.isDoNotContact(), pref.getUpdatedByEmail(), pref.getUpdatedAt())
                : new CommunicationPrefDto(p.getId(), true, true, true, "EMAIL", false, p.getCreatedByEmail(), p.getUpdatedAt());

        List<ConsentRecordDto> consents = consentRepo.findByOrganizationIdAndCandidateProfileIdOrderByRecordedAtDesc(org.getId(), p.getId())
                .stream().map(c -> new ConsentRecordDto(c.getId(), c.getCandidateProfileId(), c.getConsentPurpose(),
                        c.isGranted(), c.getConsentSource(), c.getNotes(), c.getRecordedByEmail(), c.getRecordedAt(), c.getWithdrawnAt()))
                .toList();

        List<RecruiterTaskDto> tasks = taskRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .filter(t -> p.getId().equals(t.getCandidateProfileId()))
                .map(t -> new RecruiterTaskDto(t.getId(), t.getOrganizationId(), t.getCandidateProfileId(), p.getFullName(),
                        t.getCampaignId(), t.getTaskKind(), t.getTitle(), t.getDescription(), t.getAssignedToEmail(),
                        t.getPriority(), t.getStatus(), t.getDueAt(), t.isReminderSent(), t.getCompletedAt(), t.getCreatedAt()))
                .toList();

        return new CandidateCrmDetailDto(
                toSummaryDto(p, null), p.getAvatarUrl(), p.getResumeUrl(), p.getPortfolioUrl(),
                p.getLinkedinUrl(), p.getGithubUrl(), p.getCurrentCompany(), p.getCurrentTitle(),
                p.getWorkExperience(), p.getEducation(), notes, acts, rels, sources, pools, engagements,
                prefDto, consents, tasks
        );
    }

    @Transactional
    public List<String> addTag(String actorEmail, Long profileId, Long orgId, String tagName) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), EDIT_ROLES);
        profileRepo.findByIdAndOrganizationId(profileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));
        addTagInternal(org.getId(), profileId, tagName, actorEmail);
        return tagRepo.findByOrganizationIdAndCandidateProfileIdOrderByTagNameAsc(org.getId(), profileId)
                .stream().map(CandidateTag::getTagName).toList();
    }

    @Transactional
    public CandidateNoteDto addNote(String actorEmail, Long profileId, Long orgId, String noteBody, String visibility) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), EDIT_ROLES);

        CandidateCrmProfile p = profileRepo.findByIdAndOrganizationId(profileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));
        if (noteBody == null || noteBody.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Note body is required");
        }
        helper.assertSafeInput("noteBody", noteBody);

        CandidateNote note = new CandidateNote();
        note.setOrganizationId(org.getId());
        note.setCandidateProfileId(p.getId());
        note.setAuthorEmail(actorEmail);
        note.setNoteBody(noteBody.trim());
        note.setVisibility(visibility != null && !visibility.isBlank() ? visibility.trim().toUpperCase(Locale.ROOT) : "TEAM");
        note = noteRepo.save(note);

        logActivityInternal(org.getId(), p.getId(), "NOTE", "Recruiter note added", note.getNoteBody(), "LOGGED", actorEmail);
        return new CandidateNoteDto(note.getId(), note.getAuthorEmail(), note.getNoteBody(), note.getVisibility(), note.getCreatedAt());
    }

    @Transactional
    public CandidateActivityDto addActivity(
            String actorEmail, Long profileId, Long orgId,
            String activityType, String subject, String details, String outcome) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), EDIT_ROLES);

        CandidateCrmProfile p = profileRepo.findByIdAndOrganizationId(profileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));
        if (subject == null || subject.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Activity subject is required");
        }
        helper.assertSafeInput("activity.subject", subject);
        String type = activityType != null && !activityType.isBlank() ? activityType.trim().toUpperCase(Locale.ROOT) : "FOLLOW_UP";

        CandidateActivity act = logActivityInternal(org.getId(), p.getId(), type, subject.trim(), details, outcome, actorEmail);
        p.setLastEngagedAt(Instant.now());
        CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), p.getId()).orElse(null);
        helper.recomputeEngagementIndicator(p, pref);
        return new CandidateActivityDto(act.getId(), act.getActivityType(), act.getSubject(), act.getDetails(),
                act.getOutcome(), act.getActorEmail(), act.getOccurredAt());
    }

    @Transactional
    public CandidateRelationshipDto linkToJob(String actorEmail, Long profileId, Long orgId, Long jobId, String stageNote) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), EDIT_ROLES);

        CandidateCrmProfile p = profileRepo.findByIdAndOrganizationId(profileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));
        JobPosting job = jobRepo.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found"));
        if (!Objects.equals(job.getOrganization().getId(), org.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Cannot link candidate to a job in another organization");
        }

        CandidateRelationship rel = relRepo
                .findByCandidateProfileIdAndRelatedResourceTypeAndRelatedResourceId(p.getId(), "JOB", job.getId())
                .orElseGet(() -> {
                    CandidateRelationship r = new CandidateRelationship();
                    r.setOrganizationId(org.getId());
                    r.setCandidateProfileId(p.getId());
                    r.setRelatedResourceType("JOB");
                    r.setRelatedResourceId(job.getId());
                    r.setRelationshipLabel(job.getTitle());
                    r.setStatus("LINKED");
                    r.setCreatedByEmail(actorEmail);
                    return relRepo.save(r);
                });

        // If the candidate corresponds to a registered user and hasn't applied yet, optionally link in ATS
        if (p.getUserId() != null) {
            Integer exists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM candidate_applications WHERE job_id = ? AND candidate_id = ?",
                    Integer.class, job.getId(), p.getUserId());
            if (exists != null && exists == 0) {
                jdbcTemplate.update(
                        "INSERT INTO candidate_applications (job_id, candidate_id, stage, notes) VALUES (?, ?, 'APPLIED', ?)",
                        job.getId(), p.getUserId(), stageNote != null ? stageNote : "Linked via Talent Acquisition CRM");
            }
        }

        logActivityInternal(org.getId(), p.getId(), "STAGE_LINK", "Linked to job: " + job.getTitle(), stageNote, "LINKED", actorEmail);
        helper.recordAudit(org.getId(), actorEmail, "CRM", "CANDIDATE_LINKED_TO_JOB", "JOB_POSTING",
                String.valueOf(job.getId()), "INFO", "Linked CRM profile #" + p.getId() + " to job #" + job.getId());
        return new CandidateRelationshipDto(rel.getId(), rel.getRelatedResourceType(), rel.getRelatedResourceId(),
                rel.getRelationshipLabel(), rel.getStatus(), rel.getCreatedAt());
    }

    public CandidateActivity logActivityInternal(
            Long orgId, Long profileId, String type, String subject, String details, String outcome, String actorEmail) {
        CandidateActivity act = new CandidateActivity();
        act.setOrganizationId(orgId);
        act.setCandidateProfileId(profileId);
        act.setActivityType(type);
        act.setSubject(subject);
        act.setDetails(details);
        act.setOutcome(outcome);
        act.setActorEmail(actorEmail);
        act.setOccurredAt(Instant.now());
        return activityRepo.save(act);
    }

    private void addTagInternal(Long orgId, Long profileId, String rawTag, String actorEmail) {
        if (rawTag == null || rawTag.isBlank()) return;
        String clean = rawTag.trim();
        helper.assertSafeInput("tag", clean);
        if (tagRepo.findByCandidateProfileIdAndTagNameIgnoreCase(profileId, clean).isEmpty()) {
            CandidateTag t = new CandidateTag();
            t.setOrganizationId(orgId);
            t.setCandidateProfileId(profileId);
            t.setTagName(clean);
            t.setCreatedByEmail(actorEmail);
            tagRepo.save(t);
        }
    }

    public CandidateCrmSummaryDto toSummaryDto(CandidateCrmProfile p, String duplicateWarning) {
        List<String> tags = tagRepo.findByOrganizationIdAndCandidateProfileIdOrderByTagNameAsc(
                p.getOrganizationId(), p.getId()).stream().map(CandidateTag::getTagName).toList();
        return new CandidateCrmSummaryDto(
                p.getId(), p.getOrganizationId(), p.getUserId(), p.getFullName(), p.getEmail(),
                p.getPhone(), p.getLocation(), p.getHeadline(), p.getSkills(), p.getExperienceYears(),
                p.getAvailabilityStatus(), p.getInterestLevel(), p.getPrimarySource(),
                p.getAssignedRecruiterEmail(), p.getEngagementStatus(), p.getEngagementScore(),
                p.getEngagementSummary(), p.getProfileVisibility(), tags, duplicateWarning,
                p.getLastEngagedAt(), p.getArchivedAt(), p.getUpdatedAt()
        );
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
