package com.hireflow.crm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.crm.dto.CrmPhase19Dtos.*;
import com.hireflow.crm.entity.*;
import com.hireflow.crm.repository.*;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.platform.service.EmailService;
import com.hireflow.privacy.entity.OrganizationRetentionSetting;
import com.hireflow.privacy.repository.OrganizationRetentionSettingRepository;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.DeliveryDto;
import com.hireflow.workflow.service.CommunicationAutomationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Candidate Engagement Center & Privacy Controls:
 * - Enforces candidate communication opt-in & consent before outbound messages
 * - Reuses Phase 18 CommunicationAutomationService & EmailService honestly
 * - Supports consent withdrawal, data access/export snapshots, and deletion requests with retention hold checks
 */
@Service
public class EngagementAndPrivacyService {

    private static final Set<String> CRM_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "ADMIN");
    private static final Set<String> ADMIN_PRIVACY_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");
    private static final Set<String> CONSENT_PURPOSES = Set.of(
            "RECRUITMENT_COMMUNICATION", "TALENT_POOL_RETENTION", "CAMPAIGN_OUTREACH", "AI_MATCHING_ASSISTANCE"
    );

    private final CandidateCrmProfileRepository profileRepo;
    private final CandidateCommunicationPreferenceRepository prefRepo;
    private final CandidateConsentRecordRepository consentRepo;
    private final CandidatePrivacyRequestRepository privacyRepo;
    private final CandidateEngagementEventRepository engagementRepo;
    private final CandidateTagRepository tagRepo;
    private final CandidateNoteRepository noteRepo;
    private final OrganizationRetentionSettingRepository retentionRepo;
    private final CommunicationAutomationService communicationService;
    private final EmailService emailService;
    private final TenantAccessService tenantAccess;
    private final CrmAuditAndScoringHelper helper;
    private final ObjectMapper objectMapper;

    public EngagementAndPrivacyService(
            CandidateCrmProfileRepository profileRepo,
            CandidateCommunicationPreferenceRepository prefRepo,
            CandidateConsentRecordRepository consentRepo,
            CandidatePrivacyRequestRepository privacyRepo,
            CandidateEngagementEventRepository engagementRepo,
            CandidateTagRepository tagRepo,
            CandidateNoteRepository noteRepo,
            OrganizationRetentionSettingRepository retentionRepo,
            CommunicationAutomationService communicationService,
            EmailService emailService,
            TenantAccessService tenantAccess,
            CrmAuditAndScoringHelper helper,
            ObjectMapper objectMapper) {
        this.profileRepo = profileRepo;
        this.prefRepo = prefRepo;
        this.consentRepo = consentRepo;
        this.privacyRepo = privacyRepo;
        this.engagementRepo = engagementRepo;
        this.tagRepo = tagRepo;
        this.noteRepo = noteRepo;
        this.retentionRepo = retentionRepo;
        this.communicationService = communicationService;
        this.emailService = emailService;
        this.tenantAccess = tenantAccess;
        this.helper = helper;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<EngagementEventDto> listEngagementTimeline(String actorEmail, Long orgId, Long candidateProfileId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        List<CandidateEngagementEvent> events = candidateProfileId != null
                ? engagementRepo.findByOrganizationIdAndCandidateProfileIdOrderByOccurredAtDesc(org.getId(), candidateProfileId)
                : engagementRepo.findByOrganizationIdOrderByOccurredAtDesc(org.getId());

        return events.stream().limit(100).map(this::toEngagementDto).toList();
    }

    /**
     * Evaluates consent and communication opt-in before dispatching recruiter-to-candidate outreach.
     * Never reports unconfigured SMTP email as sent/delivered.
     */
    @Transactional
    public EngagementEventDto sendOutreach(String actorEmail, SendOutreachRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_PRIVACY_ROLES);

        CandidateCrmProfile profile = profileRepo.findByIdAndOrganizationId(req.candidateProfileId(), org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        String channel = req.channel() != null ? req.channel().trim().toUpperCase(Locale.ROOT) : "IN_APP";
        String safeSubject = helper.escapeHtml(req.subject() != null && !req.subject().isBlank() ? req.subject().trim() : "HireFlow Recruitment Update");
        String safeBody = helper.escapeHtml(req.message() != null ? req.message().trim() : "");
        helper.assertSafeInput("subject", req.subject());
        helper.assertSafeInput("message", req.message());

        String suppressionReason = checkSuppressionReason(org.getId(), profile.getId(), channel, Boolean.TRUE.equals(req.campaignMessage()));
        if (suppressionReason != null) {
            CandidateEngagementEvent blocked = new CandidateEngagementEvent();
            blocked.setOrganizationId(org.getId());
            blocked.setCandidateProfileId(profile.getId());
            blocked.setChannel(channel);
            blocked.setDirection("OUTBOUND");
            blocked.setSubject(safeSubject);
            blocked.setMessageExcerpt(safeBody);
            blocked.setDeliveryStatus("SUPPRESSED_BY_CONSENT");
            blocked.setProviderError(suppressionReason);
            blocked.setActorEmail(actorEmail);
            blocked = engagementRepo.save(blocked);

            helper.recordAudit(org.getId(), actorEmail, "PRIVACY", "OUTREACH_SUPPRESSED_CONSENT",
                    "CANDIDATE_CRM_PROFILE", String.valueOf(profile.getId()), "WARN", suppressionReason);
            return toEngagementDto(blocked);
        }

        String status;
        String providerError = null;
        Long deliveryId = null;

        if ("EMAIL".equals(channel) && (req.templateKey() == null || req.templateKey().isBlank())) {
            if (!emailService.isConfigured()) {
                status = "PROVIDER_NOT_CONFIGURED";
                providerError = "External SMTP mail provider is not configured (APP_MAIL_ENABLED=false); email was not sent.";
            } else if (!emailService.probeSmtpConnectivity()) {
                status = "FAILED";
                providerError = "SMTP server unreachable at host " + emailService.getHost();
            } else {
                status = "FAILED";
                providerError = "JavaMailSender MIME transport bean not provisioned for live SMTP dispatch.";
            }
        } else {
            String tplKey = req.templateKey() != null && !req.templateKey().isBlank()
                    ? req.templateKey().trim().toUpperCase(Locale.ROOT)
                    : "CRM_DIRECT_OUTREACH";
            DeliveryDto d = communicationService.sendSystemTemplateOrDirect(
                    org,
                    tplKey,
                    null,
                    profile.getEmail(),
                    safeSubject,
                    safeBody,
                    Map.of(
                            "candidateName", profile.getFullName(),
                            "jobTitle", "Talent Pipeline",
                            "stageName", profile.getEngagementStatus(),
                            "dueDate", Instant.now().toString()
                    )
            );
            status = d.status();
            providerError = d.errorMessage();
            deliveryId = d.id();
        }

        CandidateEngagementEvent ev = new CandidateEngagementEvent();
        ev.setOrganizationId(org.getId());
        ev.setCandidateProfileId(profile.getId());
        ev.setChannel(channel);
        ev.setDirection("OUTBOUND");
        ev.setSubject(safeSubject);
        ev.setMessageExcerpt(safeBody);
        ev.setDeliveryStatus(status);
        ev.setProviderError(providerError);
        ev.setDeliveryId(deliveryId);
        ev.setActorEmail(actorEmail);
        ev.setOccurredAt(Instant.now());
        ev = engagementRepo.save(ev);

        profile.setLastEngagedAt(Instant.now());
        if ("NEW".equals(profile.getEngagementStatus())) {
            profile.setEngagementStatus("CONTACTED");
        }
        CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), profile.getId()).orElse(null);
        helper.recomputeEngagementIndicator(profile, pref);

        helper.recordAudit(org.getId(), actorEmail, "ENGAGEMENT", "OUTREACH_LOGGED",
                "CANDIDATE_ENGAGEMENT_EVENT", String.valueOf(ev.getId()), "INFO",
                "Channel=" + channel + " Status=" + status);
        return toEngagementDto(ev);
    }

    @Transactional
    public EngagementEventDto logManualEngagementOrResponse(
            String actorEmail, Long orgId, Long candidateProfileId,
            String channel, String direction, String subject, String excerpt) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        CandidateCrmProfile profile = profileRepo.findByIdAndOrganizationId(candidateProfileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        CandidateEngagementEvent ev = new CandidateEngagementEvent();
        ev.setOrganizationId(org.getId());
        ev.setCandidateProfileId(profile.getId());
        ev.setChannel(channel != null ? channel.trim().toUpperCase(Locale.ROOT) : "CALL");
        ev.setDirection(direction != null ? direction.trim().toUpperCase(Locale.ROOT) : "INBOUND");
        ev.setSubject(subject != null ? subject.trim() : "Manual Interaction");
        ev.setMessageExcerpt(excerpt);
        ev.setDeliveryStatus("RECORDED_MANUAL");
        ev.setActorEmail(actorEmail);
        ev.setOccurredAt(Instant.now());
        ev = engagementRepo.save(ev);

        profile.setLastEngagedAt(Instant.now());
        if ("INBOUND".equalsIgnoreCase(ev.getDirection())) {
            profile.setEngagementStatus("ENGAGED");
        }
        CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), profile.getId()).orElse(null);
        helper.recomputeEngagementIndicator(profile, pref);
        return toEngagementDto(ev);
    }

    // --- Privacy & Consent Management ---
    @Transactional
    public CommunicationPrefDto updatePreferences(String actorEmail, Long candidateProfileId, UpdateCommunicationPrefRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_PRIVACY_ROLES);

        CandidateCrmProfile profile = profileRepo.findByIdAndOrganizationId(candidateProfileId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), profile.getId())
                .orElseGet(() -> {
                    CandidateCommunicationPreference np = new CandidateCommunicationPreference();
                    np.setOrganizationId(org.getId());
                    np.setCandidateProfileId(profile.getId());
                    return np;
                });

        pref.setEmailOptIn(req.emailOptIn());
        pref.setInAppOptIn(req.inAppOptIn());
        pref.setCampaignOptIn(req.campaignOptIn());
        pref.setPreferredChannel(req.preferredChannel() != null ? req.preferredChannel().trim().toUpperCase(Locale.ROOT) : "EMAIL");
        pref.setDoNotContact(req.doNotContact());
        pref.setUpdatedByEmail(actorEmail);
        pref = prefRepo.save(pref);

        helper.recomputeEngagementIndicator(profile, pref);
        helper.recordAudit(org.getId(), actorEmail, "PRIVACY", "COMM_PREFERENCES_UPDATED",
                "CANDIDATE_CRM_PROFILE", String.valueOf(profile.getId()), "INFO",
                "doNotContact=" + pref.isDoNotContact() + ", campaignOptIn=" + pref.isCampaignOptIn());

        return new CommunicationPrefDto(profile.getId(), pref.isEmailOptIn(), pref.isInAppOptIn(),
                pref.isCampaignOptIn(), pref.getPreferredChannel(), pref.isDoNotContact(),
                pref.getUpdatedByEmail(), pref.getUpdatedAt());
    }

    @Transactional
    public ConsentRecordDto recordConsent(String actorEmail, RecordCandidateConsentRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_PRIVACY_ROLES);

        CandidateCrmProfile profile = profileRepo.findByIdAndOrganizationId(req.candidateProfileId(), org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        String purpose = req.consentPurpose() != null ? req.consentPurpose().trim().toUpperCase(Locale.ROOT) : "";
        if (!CONSENT_PURPOSES.contains(purpose)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported consent purpose: " + purpose);
        }

        CandidateConsentRecord rec = new CandidateConsentRecord();
        rec.setOrganizationId(org.getId());
        rec.setCandidateProfileId(profile.getId());
        rec.setConsentPurpose(purpose);
        rec.setGranted(req.granted());
        rec.setConsentSource(req.consentSource() != null && !req.consentSource().isBlank() ? req.consentSource().trim() : "RECRUITER_LOGGED");
        rec.setNotes(req.notes());
        rec.setRecordedByEmail(actorEmail);
        rec.setRecordedAt(Instant.now());
        if (!req.granted()) {
            rec.setWithdrawnAt(Instant.now());
        }
        rec = consentRepo.save(rec);

        // Automatically synchronize suppression preferences when communication/campaign consent is withdrawn
        if (!req.granted()) {
            CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(org.getId(), profile.getId())
                    .orElseGet(() -> {
                        CandidateCommunicationPreference np = new CandidateCommunicationPreference();
                        np.setOrganizationId(org.getId());
                        np.setCandidateProfileId(profile.getId());
                        return np;
                    });
            if ("CAMPAIGN_OUTREACH".equals(purpose)) pref.setCampaignOptIn(false);
            if ("RECRUITMENT_COMMUNICATION".equals(purpose)) {
                pref.setEmailOptIn(false);
                pref.setInAppOptIn(false);
                pref.setCampaignOptIn(false);
                pref.setDoNotContact(true);
            }
            pref.setUpdatedByEmail(actorEmail);
            prefRepo.save(pref);
            helper.recomputeEngagementIndicator(profile, pref);
        }

        helper.recordAudit(org.getId(), actorEmail, "PRIVACY", req.granted() ? "CONSENT_GRANTED" : "CONSENT_WITHDRAWN",
                "CANDIDATE_CRM_PROFILE", String.valueOf(profile.getId()), req.granted() ? "INFO" : "WARN",
                "Purpose=" + purpose);
        return new ConsentRecordDto(rec.getId(), rec.getCandidateProfileId(), rec.getConsentPurpose(),
                rec.isGranted(), rec.getConsentSource(), rec.getNotes(), rec.getRecordedByEmail(),
                rec.getRecordedAt(), rec.getWithdrawnAt());
    }

    @Transactional(readOnly = true)
    public List<PrivacyRequestDto> listPrivacyRequests(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_PRIVACY_ROLES);

        return privacyRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(r -> toPrivacyDto(r, org.getId()))
                .toList();
    }

    @Transactional
    public PrivacyRequestDto submitPrivacyRequest(String actorEmail, CreateCandidatePrivacyRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_PRIVACY_ROLES);

        CandidateCrmProfile profile = profileRepo.findByIdAndOrganizationId(req.candidateProfileId(), org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        String type = req.requestType() != null ? req.requestType().trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("DATA_ACCESS", "DATA_EXPORT", "DELETION").contains(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "requestType must be DATA_ACCESS, DATA_EXPORT, or DELETION");
        }

        CandidatePrivacyRequest pr = new CandidatePrivacyRequest();
        pr.setOrganizationId(org.getId());
        pr.setCandidateProfileId(profile.getId());
        pr.setRequestType(type);
        pr.setRequestedByEmail(actorEmail);
        pr.setResolutionNotes(req.notes());

        if ("DATA_ACCESS".equals(type) || "DATA_EXPORT".equals(type)) {
            pr.setExportPayloadJson(buildExportSnapshot(org.getId(), profile));
            pr.setStatus("COMPLETED");
            pr.setProcessedByEmail(actorEmail);
            pr.setCompletedAt(Instant.now());
        } else {
            OrganizationRetentionSetting retention = retentionRepo.findByOrganizationId(org.getId()).orElse(null);
            if (retention != null && retention.isLegalHoldEnabled()) {
                pr.setStatus("OPEN");
                pr.setResolutionNotes("Deletion deferred: organization legal hold is active.");
            } else {
                pr.setStatus("COMPLETED");
                pr.setProcessedByEmail(actorEmail);
                pr.setCompletedAt(Instant.now());
                profile.setEngagementStatus("ARCHIVED");
                profile.setArchivedAt(Instant.now());
                profile.setHeadline("REDACTED ON DELETION REQUEST");
                profile.setPhone(null);
                profile.setNormalizedPhone(null);
                profile.setWorkExperience("[REDACTED ON DELETION REQUEST]");
                profile.setEducation("[REDACTED]");
                profileRepo.save(profile);
            }
        }
        pr = privacyRepo.save(pr);

        helper.recordAudit(org.getId(), actorEmail, "PRIVACY", "PRIVACY_REQUEST_" + type,
                "CANDIDATE_PRIVACY_REQUEST", String.valueOf(pr.getId()), "INFO",
                "Processed " + type + " status=" + pr.getStatus());
        return toPrivacyDto(pr, org.getId());
    }

    public String checkSuppressionReason(Long orgId, Long candidateProfileId, String channel, boolean isCampaign) {
        CandidateCommunicationPreference pref = prefRepo.findByOrganizationIdAndCandidateProfileId(orgId, candidateProfileId).orElse(null);
        if (pref != null) {
            if (pref.isDoNotContact()) return "Candidate has Do-Not-Contact enabled.";
            if (isCampaign && !pref.isCampaignOptIn()) return "Candidate has opted out of recruitment campaigns.";
            if ("EMAIL".equalsIgnoreCase(channel) && !pref.isEmailOptIn()) return "Candidate opted out of email outreach.";
            if ("IN_APP".equalsIgnoreCase(channel) && !pref.isInAppOptIn()) return "Candidate opted out of in-app messages.";
        }
        List<CandidateConsentRecord> consents = consentRepo.findByOrganizationIdAndCandidateProfileIdOrderByRecordedAtDesc(orgId, candidateProfileId);
        Optional<CandidateConsentRecord> latestComm = consents.stream()
                .filter(c -> "RECRUITMENT_COMMUNICATION".equals(c.getConsentPurpose()))
                .findFirst();
        if (latestComm.isPresent() && !latestComm.get().isGranted()) {
            return "Candidate withdrew RECRUITMENT_COMMUNICATION consent.";
        }
        if (isCampaign) {
            Optional<CandidateConsentRecord> latestCamp = consents.stream()
                    .filter(c -> "CAMPAIGN_OUTREACH".equals(c.getConsentPurpose()))
                    .findFirst();
            if (latestCamp.isPresent() && !latestCamp.get().isGranted()) {
                return "Candidate withdrew CAMPAIGN_OUTREACH consent.";
            }
        }
        return null;
    }

    private String buildExportSnapshot(Long orgId, CandidateCrmProfile p) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("exportedAt", Instant.now().toString());
            payload.put("organizationId", orgId);
            payload.put("fullName", p.getFullName());
            payload.put("email", p.getEmail());
            payload.put("phone", p.getPhone());
            payload.put("location", p.getLocation());
            payload.put("headline", p.getHeadline());
            payload.put("skills", p.getSkills());
            payload.put("tags", tagRepo.findByOrganizationIdAndCandidateProfileIdOrderByTagNameAsc(orgId, p.getId())
                    .stream().map(CandidateTag::getTagName).toList());
            payload.put("notesCount", noteRepo.findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(orgId, p.getId()).size());
            payload.put("consentsCount", consentRepo.findByOrganizationIdAndCandidateProfileIdOrderByRecordedAtDesc(orgId, p.getId()).size());
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private PrivacyRequestDto toPrivacyDto(CandidatePrivacyRequest r, Long orgId) {
        String email = profileRepo.findByIdAndOrganizationId(r.getCandidateProfileId(), orgId)
                .map(CandidateCrmProfile::getEmail).orElse("unknown");
        return new PrivacyRequestDto(r.getId(), r.getCandidateProfileId(), email, r.getRequestType(),
                r.getStatus(), r.getRequestedByEmail(), r.getExportPayloadJson(),
                r.getResolutionNotes(), r.getProcessedByEmail(), r.getCompletedAt(), r.getCreatedAt());
    }

    private EngagementEventDto toEngagementDto(CandidateEngagementEvent e) {
        return new EngagementEventDto(e.getId(), e.getCandidateProfileId(), e.getChannel(), e.getDirection(),
                e.getSubject(), e.getMessageExcerpt(), e.getDeliveryStatus(), e.getProviderError(),
                e.getActorEmail(), e.getOccurredAt());
    }
}
