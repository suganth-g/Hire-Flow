package com.hireflow.crm.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.crm.dto.CrmPhase19Dtos.*;
import com.hireflow.crm.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/crm")
@Tag(name = "Phase 19 Talent Acquisition CRM", description = "Candidate CRM, Talent Pools, Sourcing, Engagement, Rediscovery, Campaigns, Referrals, Privacy & Analytics")
public class Phase19CrmController {

    private final CandidateCrmService crmService;
    private final TalentPoolAndSourcingService poolSourcingService;
    private final EngagementAndPrivacyService engagementPrivacyService;
    private final TalentRediscoveryService rediscoveryService;
    private final CampaignReferralAnalyticsService campaignAnalyticsService;

    public Phase19CrmController(
            CandidateCrmService crmService,
            TalentPoolAndSourcingService poolSourcingService,
            EngagementAndPrivacyService engagementPrivacyService,
            TalentRediscoveryService rediscoveryService,
            CampaignReferralAnalyticsService campaignAnalyticsService) {
        this.crmService = crmService;
        this.poolSourcingService = poolSourcingService;
        this.engagementPrivacyService = engagementPrivacyService;
        this.rediscoveryService = rediscoveryService;
        this.campaignAnalyticsService = campaignAnalyticsService;
    }

    // --- 1. Candidate CRM ---
    @GetMapping("/candidates")
    @Operation(summary = "List paginated CRM candidate profiles")
    public ResponseEntity<ApiResponse<PagedResult<CandidateCrmSummaryDto>>> listCandidates(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String source,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        return ResponseEntity.ok(ApiResponse.ok("Candidates loaded",
                crmService.listCandidates(auth.getName(), organizationId, search, status, source, page, size, sortDir)));
    }

    @PostMapping("/candidates")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateCrmSummaryDto>> createCandidate(
            Authentication auth, @RequestBody CreateCandidateCrmRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Candidate CRM profile created", crmService.createCandidate(auth.getName(), req)));
    }

    @GetMapping("/candidates/{id}")
    public ResponseEntity<ApiResponse<CandidateCrmDetailDto>> getCandidateDetail(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Candidate CRM profile loaded",
                crmService.getCandidateDetail(auth.getName(), id, organizationId)));
    }

    @PutMapping("/candidates/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateCrmSummaryDto>> updateCandidate(
            Authentication auth, @PathVariable Long id, @RequestBody UpdateCandidateCrmRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Candidate profile updated",
                crmService.updateCandidate(auth.getName(), id, req)));
    }

    @PostMapping("/candidates/{id}/archive")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateCrmSummaryDto>> archiveCandidate(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Candidate archived",
                crmService.archiveOrRestore(auth.getName(), id, organizationId, true)));
    }

    @PostMapping("/candidates/{id}/restore")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateCrmSummaryDto>> restoreCandidate(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Candidate restored",
                crmService.archiveOrRestore(auth.getName(), id, organizationId, false)));
    }

    @PostMapping("/candidates/{id}/tags")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<List<String>>> addTag(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String tagName = body.get("tagName") != null ? body.get("tagName").toString() : "";
        return ResponseEntity.ok(ApiResponse.ok("Tag added", crmService.addTag(auth.getName(), id, orgId, tagName)));
    }

    @PostMapping("/candidates/{id}/notes")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateNoteDto>> addNote(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String noteBody = body.get("noteBody") != null ? body.get("noteBody").toString() : "";
        String vis = body.get("visibility") != null ? body.get("visibility").toString() : "TEAM";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Note saved", crmService.addNote(auth.getName(), id, orgId, noteBody, vis)));
    }

    @PostMapping("/candidates/{id}/activities")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateActivityDto>> addActivity(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Activity logged", crmService.addActivity(
                        auth.getName(), id, orgId,
                        body.get("activityType") != null ? body.get("activityType").toString() : "FOLLOW_UP",
                        body.get("subject") != null ? body.get("subject").toString() : "",
                        body.get("details") != null ? body.get("details").toString() : null,
                        body.get("outcome") != null ? body.get("outcome").toString() : null)));
    }

    @PostMapping("/candidates/{id}/link-job")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateRelationshipDto>> linkJob(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        Long jobId = body.get("jobId") instanceof Number n ? n.longValue() : null;
        String note = body.get("notes") != null ? body.get("notes").toString() : null;
        return ResponseEntity.ok(ApiResponse.ok("Linked to job", crmService.linkToJob(auth.getName(), id, orgId, jobId, note)));
    }

    // --- 2. Talent Pools & Sourcing ---
    @GetMapping("/pools")
    public ResponseEntity<ApiResponse<List<TalentPoolSummaryDto>>> listPools(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category) {
        return ResponseEntity.ok(ApiResponse.ok("Talent pools loaded",
                poolSourcingService.listPools(auth.getName(), organizationId, search, category)));
    }

    @PostMapping("/pools")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TalentPoolSummaryDto>> createPool(
            Authentication auth, @RequestBody SaveTalentPoolRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Talent pool created", poolSourcingService.savePool(auth.getName(), null, req)));
    }

    @PutMapping("/pools/{poolId}")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TalentPoolSummaryDto>> updatePool(
            Authentication auth, @PathVariable Long poolId, @RequestBody SaveTalentPoolRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Talent pool updated", poolSourcingService.savePool(auth.getName(), poolId, req)));
    }

    @PostMapping("/pools/{poolId}/archive")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TalentPoolSummaryDto>> archivePool(
            Authentication auth, @PathVariable Long poolId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Talent pool archived", poolSourcingService.archivePool(auth.getName(), poolId, organizationId)));
    }

    @GetMapping("/pools/{poolId}")
    public ResponseEntity<ApiResponse<TalentPoolDetailDto>> getPoolDetail(
            Authentication auth, @PathVariable Long poolId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Talent pool detail loaded",
                poolSourcingService.getPoolDetail(auth.getName(), poolId, organizationId)));
    }

    @PostMapping("/pools/{poolId}/members")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TalentPoolDetailDto>> assignPoolMembers(
            Authentication auth, @PathVariable Long poolId, @RequestBody AssignPoolMembersRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Candidates added to talent pool",
                poolSourcingService.assignMembers(auth.getName(), poolId, req)));
    }

    @DeleteMapping("/pools/{poolId}/members/{candidateProfileId}")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> removePoolMember(
            Authentication auth, @PathVariable Long poolId, @PathVariable Long candidateProfileId,
            @RequestParam(required = false) Long organizationId) {
        poolSourcingService.removeMember(auth.getName(), poolId, candidateProfileId, organizationId);
        return ResponseEntity.ok(ApiResponse.ok("Removed from pool", Map.of("removed", true)));
    }

    @GetMapping("/sources")
    public ResponseEntity<ApiResponse<List<CandidateSourceDto>>> listSources(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Sources loaded", poolSourcingService.listSources(auth.getName(), organizationId)));
    }

    @PostMapping("/sources")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CandidateSourceDto>> recordSource(
            Authentication auth, @RequestBody RecordSourceRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Source attributed", poolSourcingService.recordSource(auth.getName(), req)));
    }

    @GetMapping("/sources/performance")
    public ResponseEntity<ApiResponse<List<SourcePerformanceDto>>> sourcePerformance(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Source conversion metrics loaded",
                poolSourcingService.getSourcePerformance(auth.getName(), organizationId)));
    }

    // --- 3. Engagement, Consent & Privacy ---
    @GetMapping("/engagement/timeline")
    public ResponseEntity<ApiResponse<List<EngagementEventDto>>> listEngagement(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Long candidateProfileId) {
        return ResponseEntity.ok(ApiResponse.ok("Engagement timeline loaded",
                engagementPrivacyService.listEngagementTimeline(auth.getName(), organizationId, candidateProfileId)));
    }

    @PostMapping("/engagement/send")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<EngagementEventDto>> sendOutreach(
            Authentication auth, @RequestBody SendOutreachRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Outreach processed", engagementPrivacyService.sendOutreach(auth.getName(), req)));
    }

    @PostMapping("/engagement/manual")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER','INTERVIEWER')")
    public ResponseEntity<ApiResponse<EngagementEventDto>> logManualInteraction(
            Authentication auth, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        Long candId = body.get("candidateProfileId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Interaction recorded",
                engagementPrivacyService.logManualEngagementOrResponse(
                        auth.getName(), orgId, candId,
                        body.get("channel") != null ? body.get("channel").toString() : "CALL",
                        body.get("direction") != null ? body.get("direction").toString() : "INBOUND",
                        body.get("subject") != null ? body.get("subject").toString() : "Candidate Interaction",
                        body.get("messageExcerpt") != null ? body.get("messageExcerpt").toString() : "")));
    }

    @PutMapping("/privacy/candidates/{candidateProfileId}/preferences")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CommunicationPrefDto>> updatePreferences(
            Authentication auth, @PathVariable Long candidateProfileId, @RequestBody UpdateCommunicationPrefRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Communication preferences updated",
                engagementPrivacyService.updatePreferences(auth.getName(), candidateProfileId, req)));
    }

    @PostMapping("/privacy/consents")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ConsentRecordDto>> recordConsent(
            Authentication auth, @RequestBody RecordCandidateConsentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Consent recorded", engagementPrivacyService.recordConsent(auth.getName(), req)));
    }

    @GetMapping("/privacy/requests")
    public ResponseEntity<ApiResponse<List<PrivacyRequestDto>>> listPrivacyRequests(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Privacy requests loaded",
                engagementPrivacyService.listPrivacyRequests(auth.getName(), organizationId)));
    }

    @PostMapping("/privacy/requests")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<PrivacyRequestDto>> submitPrivacyRequest(
            Authentication auth, @RequestBody CreateCandidatePrivacyRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Privacy request processed", engagementPrivacyService.submitPrivacyRequest(auth.getName(), req)));
    }

    // --- 4. Talent Rediscovery & Saved Searches ---
    @PostMapping("/rediscovery/search")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER','INTERVIEWER')")
    public ResponseEntity<ApiResponse<RediscoveryResponseDto>> searchRediscovery(
            Authentication auth, @RequestBody RediscoverySearchRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Talent rediscovery completed",
                rediscoveryService.searchAndRediscover(auth.getName(), req)));
    }

    @PostMapping("/rediscovery/results/{resultId}/override")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<RediscoveryMatchDto>> overrideRediscovery(
            Authentication auth, @PathVariable Long resultId, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String status = body.get("overrideStatus") != null ? body.get("overrideStatus").toString() : "ACTIVE";
        String notes = body.get("notes") != null ? body.get("notes").toString() : "";
        return ResponseEntity.ok(ApiResponse.ok("Rediscovery override saved",
                rediscoveryService.overrideResult(auth.getName(), resultId, orgId, status, notes)));
    }

    @GetMapping("/rediscovery/saved-searches")
    public ResponseEntity<ApiResponse<List<SavedSearchDto>>> listSavedSearches(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Saved searches loaded",
                rediscoveryService.listSavedSearches(auth.getName(), organizationId)));
    }

    @PostMapping("/rediscovery/saved-searches/{id}/rerun")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER','INTERVIEWER')")
    public ResponseEntity<ApiResponse<RediscoveryResponseDto>> rerunSavedSearch(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Saved search executed",
                rediscoveryService.rerunSavedSearch(auth.getName(), id, organizationId)));
    }

    // --- 5. Campaigns, Referrals, Tasks & Analytics ---
    @GetMapping("/campaigns")
    public ResponseEntity<ApiResponse<List<CampaignDto>>> listCampaigns(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Campaigns loaded",
                campaignAnalyticsService.listCampaigns(auth.getName(), organizationId)));
    }

    @PostMapping("/campaigns")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CampaignDto>> createCampaign(
            Authentication auth, @RequestBody SaveCampaignRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Campaign created", campaignAnalyticsService.saveCampaign(auth.getName(), null, req)));
    }

    @PutMapping("/campaigns/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CampaignDto>> updateCampaignStatus(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String status = body.get("status") != null ? body.get("status").toString() : "";
        return ResponseEntity.ok(ApiResponse.ok("Campaign status updated",
                campaignAnalyticsService.updateCampaignStatus(auth.getName(), id, orgId, status)));
    }

    @PostMapping("/campaigns/{id}/outreach")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> dispatchCampaignOutreach(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        List<Long> ids = body.get("candidateProfileIds") instanceof List<?> raw
                ? raw.stream().filter(x -> x instanceof Number).map(x -> ((Number) x).longValue()).toList()
                : List.of();
        return ResponseEntity.ok(ApiResponse.ok("Campaign outreach processed",
                campaignAnalyticsService.addCandidatesAndDispatchCampaign(
                        auth.getName(), id, orgId, ids,
                        body.get("channel") != null ? body.get("channel").toString() : "IN_APP",
                        body.get("subject") != null ? body.get("subject").toString() : "Campaign Opportunity",
                        body.get("message") != null ? body.get("message").toString() : "Check out our open roles.")));
    }

    @GetMapping("/referrals")
    public ResponseEntity<ApiResponse<ReferralDashboardDto>> referralDashboard(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Referrals loaded",
                campaignAnalyticsService.getReferralDashboard(auth.getName(), organizationId)));
    }

    @PostMapping("/referrals")
    public ResponseEntity<ApiResponse<ReferralDto>> submitReferral(
            Authentication auth, @RequestBody SubmitReferralRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Referral submitted", campaignAnalyticsService.submitReferral(auth.getName(), req)));
    }

    @PutMapping("/referrals/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ReferralDto>> updateReferralStatus(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String status = body.get("referralStatus") != null ? body.get("referralStatus").toString() : "";
        String recruiter = body.get("assignedRecruiterEmail") != null ? body.get("assignedRecruiterEmail").toString() : null;
        return ResponseEntity.ok(ApiResponse.ok("Referral updated",
                campaignAnalyticsService.updateReferralStatus(auth.getName(), id, orgId, status, recruiter)));
    }

    @GetMapping("/tasks")
    public ResponseEntity<ApiResponse<List<RecruiterTaskDto>>> listTasks(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String assigneeEmail) {
        return ResponseEntity.ok(ApiResponse.ok("Recruiter tasks loaded",
                campaignAnalyticsService.listTasks(auth.getName(), organizationId, status, assigneeEmail)));
    }

    @PostMapping("/tasks")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<RecruiterTaskDto>> createTask(
            Authentication auth, @RequestBody CreateRecruiterTaskRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Recruiter task created", campaignAnalyticsService.createTask(auth.getName(), req)));
    }

    @PostMapping("/tasks/{id}/complete")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER','INTERVIEWER')")
    public ResponseEntity<ApiResponse<RecruiterTaskDto>> completeTask(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Task completed",
                campaignAnalyticsService.completeTask(auth.getName(), id, organizationId)));
    }

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<CrmAnalyticsDto>> analytics(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("CRM analytics loaded",
                campaignAnalyticsService.getAnalytics(auth.getName(), organizationId)));
    }

    @GetMapping("/audit-events")
    public ResponseEntity<ApiResponse<List<?>>> auditEvents(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("CRM audit events loaded",
                campaignAnalyticsService.listAuditEvents(auth.getName(), organizationId)));
    }
}
