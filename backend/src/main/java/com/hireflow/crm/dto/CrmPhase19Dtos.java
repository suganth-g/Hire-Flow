package com.hireflow.crm.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class CrmPhase19Dtos {

    private CrmPhase19Dtos() {}

    public record PagedResult<T>(
            List<T> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    // --- Candidate CRM ---
    public record CreateCandidateCrmRequest(
            Long organizationId,
            String fullName,
            String email,
            String phone,
            String location,
            String headline,
            String avatarUrl,
            String resumeUrl,
            String portfolioUrl,
            String linkedinUrl,
            String githubUrl,
            String currentCompany,
            String currentTitle,
            String skills,
            String workExperience,
            String education,
            Integer experienceYears,
            String availabilityStatus,
            String interestLevel,
            String primarySource,
            String sourceName,
            String campaignName,
            String assignedRecruiterEmail,
            String profileVisibility,
            List<String> tags
    ) {}

    public record UpdateCandidateCrmRequest(
            Long organizationId,
            String fullName,
            String phone,
            String location,
            String headline,
            String avatarUrl,
            String resumeUrl,
            String portfolioUrl,
            String linkedinUrl,
            String githubUrl,
            String currentCompany,
            String currentTitle,
            String skills,
            String workExperience,
            String education,
            Integer experienceYears,
            String availabilityStatus,
            String interestLevel,
            String assignedRecruiterEmail,
            String engagementStatus,
            String profileVisibility
    ) {}

    public record CandidateCrmSummaryDto(
            Long id,
            Long organizationId,
            Long userId,
            String fullName,
            String email,
            String phone,
            String location,
            String headline,
            String skills,
            int experienceYears,
            String availabilityStatus,
            String interestLevel,
            String primarySource,
            String assignedRecruiterEmail,
            String engagementStatus,
            int engagementScore,
            String engagementSummary,
            String profileVisibility,
            List<String> tags,
            String duplicateWarning,
            Instant lastEngagedAt,
            Instant archivedAt,
            Instant updatedAt
    ) {}

    public record CandidateNoteDto(Long id, String authorEmail, String noteBody, String visibility, Instant createdAt) {}
    public record CandidateActivityDto(Long id, String activityType, String subject, String details, String outcome, String actorEmail, Instant occurredAt) {}
    public record CandidateRelationshipDto(Long id, String relatedResourceType, Long relatedResourceId, String relationshipLabel, String status, Instant createdAt) {}
    public record CandidateSourceDto(Long id, Long candidateProfileId, String sourceType, String sourceName, String campaignName, String referrerEmail, String conversionStage, String notes, Instant createdAt) {}

    public record CandidateCrmDetailDto(
            CandidateCrmSummaryDto profile,
            String avatarUrl,
            String resumeUrl,
            String portfolioUrl,
            String linkedinUrl,
            String githubUrl,
            String currentCompany,
            String currentTitle,
            String workExperience,
            String education,
            List<CandidateNoteDto> notes,
            List<CandidateActivityDto> activities,
            List<CandidateRelationshipDto> relationships,
            List<CandidateSourceDto> sources,
            List<TalentPoolSummaryDto> talentPools,
            List<EngagementEventDto> engagements,
            CommunicationPrefDto communicationPreferences,
            List<ConsentRecordDto> consents,
            List<RecruiterTaskDto> tasks
    ) {}

    // --- Talent Pools ---
    public record SaveTalentPoolRequest(
            Long organizationId,
            String name,
            String category,
            Boolean customCategory,
            String description,
            String tags,
            String visibility,
            List<String> allowedRoles,
            String ownerEmail
    ) {}

    public record AssignPoolMembersRequest(
            Long organizationId,
            List<Long> candidateProfileIds,
            String availabilityNote,
            String interestStatus
    ) {}

    public record TalentPoolSummaryDto(
            Long id,
            Long organizationId,
            String name,
            String category,
            boolean customCategory,
            String description,
            String tags,
            String visibility,
            List<String> allowedRoles,
            String ownerEmail,
            String status,
            long memberCount,
            Instant updatedAt
    ) {}

    public record TalentPoolMemberDto(
            Long membershipId,
            Long candidateProfileId,
            String fullName,
            String email,
            String headline,
            String skills,
            String availabilityNote,
            String interestStatus,
            Instant lastEngagedAt
    ) {}

    public record TalentPoolDetailDto(
            TalentPoolSummaryDto pool,
            List<TalentPoolMemberDto> members
    ) {}

    // --- Sources & Conversion Analytics ---
    public record RecordSourceRequest(
            Long organizationId,
            Long candidateProfileId,
            String sourceType,
            String sourceName,
            String campaignName,
            String referrerEmail,
            String conversionStage,
            String notes
    ) {}

    public record SourcePerformanceDto(
            String sourceType,
            long sourcedCount,
            long appliedCount,
            long interviewedCount,
            long hiredCount,
            double applicationConversionPercent,
            double interviewConversionPercent,
            double hireConversionPercent
    ) {}

    // --- Engagement, Consent & Privacy ---
    public record EngagementEventDto(
            Long id,
            Long candidateProfileId,
            String channel,
            String direction,
            String subject,
            String messageExcerpt,
            String deliveryStatus,
            String providerError,
            String actorEmail,
            Instant occurredAt
    ) {}

    public record SendOutreachRequest(
            Long organizationId,
            Long candidateProfileId,
            String channel,
            String templateKey,
            String subject,
            String message,
            Boolean campaignMessage
    ) {}

    public record CommunicationPrefDto(
            Long candidateProfileId,
            boolean emailOptIn,
            boolean inAppOptIn,
            boolean campaignOptIn,
            String preferredChannel,
            boolean doNotContact,
            String updatedByEmail,
            Instant updatedAt
    ) {}

    public record UpdateCommunicationPrefRequest(
            Long organizationId,
            boolean emailOptIn,
            boolean inAppOptIn,
            boolean campaignOptIn,
            String preferredChannel,
            boolean doNotContact
    ) {}

    public record RecordCandidateConsentRequest(
            Long organizationId,
            Long candidateProfileId,
            String consentPurpose,
            boolean granted,
            String consentSource,
            String notes
    ) {}

    public record ConsentRecordDto(
            Long id,
            Long candidateProfileId,
            String consentPurpose,
            boolean granted,
            String consentSource,
            String notes,
            String recordedByEmail,
            Instant recordedAt,
            Instant withdrawnAt
    ) {}

    public record CreateCandidatePrivacyRequest(
            Long organizationId,
            Long candidateProfileId,
            String requestType,
            String notes
    ) {}

    public record PrivacyRequestDto(
            Long id,
            Long candidateProfileId,
            String candidateEmail,
            String requestType,
            String status,
            String requestedByEmail,
            String exportPayloadJson,
            String resolutionNotes,
            String processedByEmail,
            Instant completedAt,
            Instant createdAt
    ) {}

    // --- Rediscovery Engine ---
    public record RediscoverySearchRequest(
            Long organizationId,
            Long jobId,
            Long poolId,
            String query,
            List<String> requiredSkills,
            List<String> preferredSkills,
            Integer minExperienceYears,
            String location,
            Boolean saveSearch,
            String searchName
    ) {}

    public record RediscoveryMatchDto(
            Long resultId,
            Long candidateProfileId,
            String candidateName,
            String headline,
            String location,
            int experienceYears,
            String availabilityStatus,
            String interestLevel,
            int relevanceScore,
            List<String> matchedSkills,
            List<String> missingSkills,
            String missingInfoNote,
            String evidenceExplanation,
            String overrideStatus,
            String overriddenByEmail,
            String overrideNotes
    ) {}

    public record SavedSearchDto(
            Long id,
            String name,
            String queryText,
            String skillsCsv,
            Integer minExperienceYears,
            String location,
            Long jobId,
            Long poolId,
            String createdByEmail,
            Instant lastRunAt,
            int lastResultCount
    ) {}

    public record RediscoveryResponseDto(
            Long savedSearchId,
            List<RediscoveryMatchDto> matches,
            List<TalentPoolSummaryDto> recommendedPools
    ) {}

    // --- Campaigns & Referrals ---
    public record SaveCampaignRequest(
            Long organizationId,
            String name,
            String campaignType,
            String objective,
            List<Long> targetPoolIds,
            List<Long> associatedJobIds,
            List<String> assignedRecruiters
    ) {}

    public record CampaignDto(
            Long id,
            Long organizationId,
            String name,
            String campaignType,
            String objective,
            String status,
            List<Long> targetPoolIds,
            List<Long> associatedJobIds,
            List<String> assignedRecruiters,
            long memberCount,
            int applicationsGenerated,
            int interviewConversions,
            String createdByEmail,
            Instant updatedAt
    ) {}

    public record SubmitReferralRequest(
            Long organizationId,
            String candidateName,
            String candidateEmail,
            String phone,
            String skills,
            Long jobId,
            String comments
    ) {}

    public record ReferralDto(
            Long id,
            Long organizationId,
            Long candidateProfileId,
            String candidateName,
            String candidateEmail,
            Long jobId,
            String jobTitle,
            String referrerEmail,
            String assignedRecruiterEmail,
            String referralStatus,
            String comments,
            boolean confidentialFieldsRedacted,
            Instant createdAt
    ) {}

    public record ReferralDashboardDto(
            long totalReferrals,
            long pendingReferrals,
            long underReviewReferrals,
            long interviewStageReferrals,
            long completedReferrals,
            List<ReferralDto> referrals
    ) {}

    // --- Recruiter Tasks & Analytics ---
    public record CreateRecruiterTaskRequest(
            Long organizationId,
            Long candidateProfileId,
            Long campaignId,
            String taskKind,
            String title,
            String description,
            String assignedToEmail,
            String priority,
            Instant dueAt
    ) {}

    public record RecruiterTaskDto(
            Long id,
            Long organizationId,
            Long candidateProfileId,
            String candidateName,
            Long campaignId,
            String taskKind,
            String title,
            String description,
            String assignedToEmail,
            String priority,
            String status,
            Instant dueAt,
            boolean reminderSent,
            Instant completedAt,
            Instant createdAt
    ) {}

    public record CrmAnalyticsDto(
            long totalCandidateProfiles,
            long activeCandidates,
            long archivedCandidates,
            long newCandidatesLast30Days,
            long totalTalentPools,
            long activeCampaigns,
            long totalReferrals,
            long openTasksCount,
            long completedTasksCount,
            long consentWithdrawnCount,
            Map<String, Long> candidatesBySource,
            Map<String, Long> candidatesByPool,
            Map<String, Long> topSkillsCount,
            Map<String, Long> deliveryStatusCounts,
            Map<String, Long> referralStatusCounts,
            List<SourcePerformanceDto> sourceConversionFunnel,
            List<Map<String, Object>> recruiterWorkload,
            Instant generatedAt
    ) {}
}
