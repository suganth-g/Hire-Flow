package com.hireflow.privacy.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.RefreshTokenRepository;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.coding.repository.CodeSubmissionRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.AuditLog;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.AuditLogRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.privacy.entity.*;
import com.hireflow.privacy.repository.*;
import com.hireflow.user.entity.UserProfile;
import com.hireflow.user.repository.UserProfileRepository;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class PrivacyGovernanceService {

    private static final Set<String> VALID_CONSENT_TYPES = Set.of(
            "TERMS", "PRIVACY_POLICY", "DATA_PROCESSING", "INTERVIEW_RECORDING", "AI_ASSISTANCE"
    );

    public record RecordConsentRequest(
            @NotBlank String consentType,
            String policyVersion,
            boolean accepted,
            Long organizationId
    ) {}

    public record ConsentDto(
            Long id, String consentType, String policyVersion, boolean accepted,
            Long organizationId, Instant createdAt
    ) {}

    public record CreateExportRequest(String exportFormat, Long organizationId) {}

    public record DataExportDto(
            Long id, String status, String exportFormat, String requestedByEmail,
            Long organizationId, Instant completedAt, Instant createdAt
    ) {}

    public record CreateDeletionRequest(
            @NotBlank String confirmationPhrase,
            @NotBlank String currentPassword,
            String reason,
            Long organizationId
    ) {}

    public record ConfirmDeletionRequest(
            @NotBlank String confirmationPhrase,
            @NotBlank String currentPassword
    ) {}

    public record DataDeletionDto(
            Long id, Long userId, String userEmail, String status, String reason,
            String legalRetentionNote, String approvedByEmail, Instant executedAt, Instant createdAt
    ) {}

    public record RetentionSettingsDto(
            Long organizationId, int candidateRetentionDays, int recordingRetentionDays,
            int auditLogRetentionDays, boolean legalHoldEnabled, Instant updatedAt
    ) {}

    public record UpdateRetentionRequest(
            Long organizationId,
            int candidateRetentionDays,
            int recordingRetentionDays,
            int auditLogRetentionDays,
            boolean legalHoldEnabled
    ) {}

    private final ConsentRecordRepository consentRepository;
    private final DataExportRequestRepository exportRepository;
    private final DataDeletionRequestRepository deletionRepository;
    private final OrganizationRetentionSettingRepository retentionRepository;
    private final UserProfileRepository profileRepository;
    private final CodeSubmissionRepository submissionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final TenantAccessService tenantAccess;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public PrivacyGovernanceService(
            ConsentRecordRepository consentRepository,
            DataExportRequestRepository exportRepository,
            DataDeletionRequestRepository deletionRepository,
            OrganizationRetentionSettingRepository retentionRepository,
            UserProfileRepository profileRepository,
            CodeSubmissionRepository submissionRepository,
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            TenantAccessService tenantAccess,
            PasswordEncoder passwordEncoder,
            ObjectMapper objectMapper) {
        this.consentRepository = consentRepository;
        this.exportRepository = exportRepository;
        this.deletionRepository = deletionRepository;
        this.retentionRepository = retentionRepository;
        this.profileRepository = profileRepository;
        this.submissionRepository = submissionRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.tenantAccess = tenantAccess;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ConsentDto> listConsents(String email) {
        User user = tenantAccess.getUser(email);
        return consentRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(c -> new ConsentDto(
                        c.getId(), c.getConsentType(), c.getPolicyVersion(), c.isAccepted(),
                        c.getOrganization() != null ? c.getOrganization().getId() : null,
                        c.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public ConsentDto recordConsent(String email, RecordConsentRequest req, String ipAddress, String userAgent) {
        User user = tenantAccess.getUser(email);
        String type = req.consentType().trim().toUpperCase();
        if (!VALID_CONSENT_TYPES.contains(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported consent type: " + type);
        }

        Organization org = req.organizationId() != null ? tenantAccess.requireMember(user, req.organizationId()) : null;

        ConsentRecord rec = new ConsentRecord();
        rec.setUser(user);
        rec.setOrganization(org);
        rec.setConsentType(type);
        rec.setPolicyVersion(req.policyVersion() != null && !req.policyVersion().isBlank() ? req.policyVersion() : "2026.1");
        rec.setAccepted(req.accepted());
        rec.setIpAddress(ipAddress);
        rec.setUserAgent(userAgent != null && userAgent.length() > 250 ? userAgent.substring(0, 250) : userAgent);
        rec = consentRepository.save(rec);

        tenantAccess.recordAudit(org, user.getEmail(), "RECORD_CONSENT:" + type + "=" + req.accepted(), "CONSENT_RECORD", String.valueOf(rec.getId()));
        return new ConsentDto(rec.getId(), rec.getConsentType(), rec.getPolicyVersion(), rec.isAccepted(),
                org != null ? org.getId() : null, rec.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<DataExportDto> listExportRequests(String email) {
        User user = tenantAccess.getUser(email);
        return exportRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toExportDto)
                .toList();
    }

    @Transactional
    public DataExportDto createExportRequest(String email, CreateExportRequest req) {
        User user = tenantAccess.getUser(email);
        Organization org = req != null && req.organizationId() != null
                ? tenantAccess.requireMember(user, req.organizationId())
                : null;

        String format = req != null && "CSV".equalsIgnoreCase(req.exportFormat()) ? "CSV" : "JSON";
        String snapshot = buildExportPayload(user, format);

        DataExportRequest export = new DataExportRequest();
        export.setUser(user);
        export.setOrganization(org);
        export.setExportFormat(format);
        export.setStatus("COMPLETED");
        export.setPayloadSnapshot(snapshot);
        export.setRequestedByEmail(user.getEmail());
        export.setCompletedAt(Instant.now());
        export = exportRepository.save(export);

        tenantAccess.recordAudit(org, user.getEmail(), "REQUEST_DATA_EXPORT", "DATA_EXPORT", String.valueOf(export.getId()));
        return toExportDto(export);
    }

    @Transactional
    public String downloadExport(String email, Long exportId, String adminReason) {
        User caller = tenantAccess.getUser(email);
        DataExportRequest export = exportRepository.findById(exportId)
                .orElseThrow(() -> new ResourceNotFoundException("Data export request not found"));

        boolean isOwner = export.getUser().getId().equals(caller.getId());
        if (!isOwner) {
            if (tenantAccess.isPlatformAdmin(caller) && adminReason != null && !adminReason.isBlank()) {
                tenantAccess.recordAudit(export.getOrganization(), caller.getEmail(),
                        "ADMIN_DOWNLOAD_EXPORT:" + adminReason.trim(), "DATA_EXPORT", String.valueOf(exportId));
            } else {
                throw new ApiException(HttpStatus.FORBIDDEN, "You do not have permission to download this data export");
            }
        } else {
            tenantAccess.recordAudit(export.getOrganization(), caller.getEmail(), "DOWNLOAD_DATA_EXPORT", "DATA_EXPORT", String.valueOf(exportId));
        }

        return export.getPayloadSnapshot() != null ? export.getPayloadSnapshot() : "{}";
    }

    @Transactional(readOnly = true)
    public List<DataDeletionDto> listDeletionRequests(String email) {
        User user = tenantAccess.getUser(email);
        List<DataDeletionRequest> source = tenantAccess.isPlatformAdmin(user)
                ? deletionRepository.findAllByOrderByCreatedAtDesc()
                : deletionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        return source.stream().map(this::toDeletionDto).toList();
    }

    @Transactional
    public DataDeletionDto createDeletionRequest(String email, CreateDeletionRequest req) {
        User user = tenantAccess.getUser(email);
        validateDeletionConfirmation(user, req.confirmationPhrase(), req.currentPassword());

        Organization org = req.organizationId() != null
                ? tenantAccess.requireMember(user, req.organizationId())
                : null;

        boolean legalHold = hasActiveLegalHold(user);
        String retentionNote = legalHold
                ? "Legal hold active: personal profile identifiers will be anonymized while legally required invoices and audit logs are retained."
                : "Personal identifiers eligible for anonymization; financial invoices and compliance audit trail entries are preserved per statutory retention policy.";

        DataDeletionRequest dr = new DataDeletionRequest();
        dr.setUser(user);
        dr.setOrganization(org);
        dr.setConfirmationPhrase(req.confirmationPhrase().trim());
        dr.setReason(req.reason());
        dr.setStatus("CONFIRMED");
        dr.setLegalRetentionNote(retentionNote);
        dr = deletionRepository.save(dr);

        tenantAccess.recordAudit(org, user.getEmail(), "REQUEST_ACCOUNT_DELETION", "DATA_DELETION", String.valueOf(dr.getId()));
        return toDeletionDto(dr);
    }

    @Transactional
    public DataDeletionDto executeDeletion(String actorEmail, Long deletionId) {
        User actor = tenantAccess.getUser(actorEmail);
        DataDeletionRequest dr = deletionRepository.findById(deletionId)
                .orElseThrow(() -> new ResourceNotFoundException("Deletion request not found"));

        boolean isOwner = dr.getUser().getId().equals(actor.getId());
        if (!isOwner && !tenantAccess.isPlatformAdmin(actor)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not authorized to execute this deletion request");
        }
        if ("EXECUTED".equalsIgnoreCase(dr.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Deletion request already executed");
        }

        if (hasActiveLegalHold(dr.getUser())) {
            dr.setLegalRetentionNote("Executed under legal hold: user status disabled and profile scrubbed; invoices and audit logs preserved.");
        }

        User target = dr.getUser();
        target.setStatus("DISABLED");
        target.setFullName("Anonymized User #" + target.getId());
        userRepository.save(target);

        profileRepository.findByUserId(target.getId()).ifPresent(profile -> {
            profile.setHeadline(null);
            profile.setBio(null);
            profile.setPhone(null);
            profile.setLocation(null);
            profile.setGithubUrl(null);
            profile.setLinkedinUrl(null);
            profileRepository.save(profile);
        });

        refreshTokenRepository.deleteByUser(target);

        dr.setStatus("EXECUTED");
        dr.setApprovedByEmail(actor.getEmail());
        dr.setExecutedAt(Instant.now());
        dr = deletionRepository.save(dr);

        tenantAccess.recordAudit(dr.getOrganization(), actor.getEmail(), "EXECUTE_ACCOUNT_DELETION", "DATA_DELETION", String.valueOf(dr.getId()));
        return toDeletionDto(dr);
    }

    @Transactional(readOnly = true)
    public RetentionSettingsDto getRetentionSettings(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireMemberOrAuditedAdmin(user, org.getId(), "Inspect organization data retention policy");
        OrganizationRetentionSetting setting = retentionRepository.findByOrganizationId(org.getId())
                .orElseGet(() -> {
                    OrganizationRetentionSetting def = new OrganizationRetentionSetting();
                    def.setOrganization(org);
                    return def;
                });
        return new RetentionSettingsDto(
                org.getId(), setting.getCandidateRetentionDays(), setting.getRecordingRetentionDays(),
                setting.getAuditLogRetentionDays(), setting.isLegalHoldEnabled(), setting.getUpdatedAt()
        );
    }

    @Transactional
    public RetentionSettingsDto updateRetentionSettings(String email, UpdateRetentionRequest req) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, req.organizationId());
        tenantAccess.requireOrgRole(user, org.getId(), Set.of("ORG_ADMIN", "ADMIN"));

        if (req.candidateRetentionDays() < 30 || req.recordingRetentionDays() < 7 || req.auditLogRetentionDays() < 365) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Retention limits below statutory minimum (candidate>=30d, recording>=7d, auditLog>=365d)");
        }

        OrganizationRetentionSetting setting = retentionRepository.findByOrganizationId(org.getId())
                .orElseGet(() -> {
                    OrganizationRetentionSetting created = new OrganizationRetentionSetting();
                    created.setOrganization(org);
                    return created;
                });
        setting.setCandidateRetentionDays(req.candidateRetentionDays());
        setting.setRecordingRetentionDays(req.recordingRetentionDays());
        setting.setAuditLogRetentionDays(req.auditLogRetentionDays());
        setting.setLegalHoldEnabled(req.legalHoldEnabled());
        setting.setUpdatedAt(Instant.now());
        setting = retentionRepository.save(setting);

        tenantAccess.recordAudit(org, user.getEmail(), "UPDATE_RETENTION_POLICY", "RETENTION_POLICY", String.valueOf(org.getId()));
        return new RetentionSettingsDto(
                org.getId(), setting.getCandidateRetentionDays(), setting.getRecordingRetentionDays(),
                setting.getAuditLogRetentionDays(), setting.isLegalHoldEnabled(), setting.getUpdatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAccessHistory(String email) {
        User user = tenantAccess.getUser(email);
        List<AuditLog> logs = tenantAccess.isPlatformAdmin(user)
                ? auditLogRepository.findTop50ByOrderByCreatedAtDesc()
                : auditLogRepository.findTop50ByActorEmailOrderByCreatedAtDesc(user.getEmail());

        return logs.stream()
                .map(l -> Map.<String, Object>of(
                        "id", l.getId(),
                        "actorEmail", l.getActorEmail(),
                        "action", l.getAction(),
                        "resourceType", l.getResourceType(),
                        "resourceId", l.getResourceId() != null ? l.getResourceId() : "",
                        "createdAt", l.getCreatedAt()
                ))
                .toList();
    }

    private void validateDeletionConfirmation(User user, String phrase, String password) {
        if (!"DELETE MY ACCOUNT".equalsIgnoreCase(phrase.trim())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Confirmation phrase must exactly match 'DELETE MY ACCOUNT'");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Password verification failed for deletion request");
        }
    }

    private boolean hasActiveLegalHold(User user) {
        List<OrganizationMembership> memberships = tenantAccess.getActiveMemberships(user.getId());
        for (OrganizationMembership m : memberships) {
            var setting = retentionRepository.findByOrganizationId(m.getOrganization().getId()).orElse(null);
            if (setting != null && setting.isLegalHoldEnabled()) {
                return true;
            }
        }
        return false;
    }

    private String buildExportPayload(User user, String format) {
        UserProfile profile = profileRepository.findByUserId(user.getId()).orElse(null);
        List<ConsentDto> consents = consentRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(c -> new ConsentDto(c.getId(), c.getConsentType(), c.getPolicyVersion(), c.isAccepted(),
                        c.getOrganization() != null ? c.getOrganization().getId() : null, c.getCreatedAt()))
                .toList();
        int codingSubmissionsCount = submissionRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size();

        if ("CSV".equalsIgnoreCase(format)) {
            return "field,value\n"
                    + "userId," + user.getId() + "\n"
                    + "email," + user.getEmail() + "\n"
                    + "fullName," + user.getFullName().replace(",", " ") + "\n"
                    + "status," + user.getStatus() + "\n"
                    + "codingSubmissionsCount," + codingSubmissionsCount + "\n"
                    + "consentRecordsCount," + consents.size() + "\n";
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("exportedAt", Instant.now().toString());
        root.put("user", Map.of(
                "id", user.getId(),
                "email", user.getEmail(),
                "fullName", user.getFullName(),
                "status", user.getStatus(),
                "emailVerified", user.isEmailVerified()
        ));
        root.put("profile", profile != null ? Map.of(
                "headline", String.valueOf(profile.getHeadline()),
                "location", String.valueOf(profile.getLocation()),
                "technicalSkills", String.valueOf(profile.getTechnicalSkills())
        ) : Map.of());
        root.put("codingSubmissionsCount", codingSubmissionsCount);
        root.put("consents", consents);

        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (Exception e) {
            return "{}";
        }
    }

    private DataExportDto toExportDto(DataExportRequest e) {
        return new DataExportDto(
                e.getId(), e.getStatus(), e.getExportFormat(), e.getRequestedByEmail(),
                e.getOrganization() != null ? e.getOrganization().getId() : null,
                e.getCompletedAt(), e.getCreatedAt()
        );
    }

    private DataDeletionDto toDeletionDto(DataDeletionRequest d) {
        return new DataDeletionDto(
                d.getId(), d.getUser().getId(), d.getUser().getEmail(), d.getStatus(),
                d.getReason(), d.getLegalRetentionNote(), d.getApprovedByEmail(),
                d.getExecutedAt(), d.getCreatedAt()
        );
    }
}
