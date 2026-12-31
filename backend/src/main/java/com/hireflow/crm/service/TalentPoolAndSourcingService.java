package com.hireflow.crm.service;

import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.crm.dto.CrmPhase19Dtos.*;
import com.hireflow.crm.entity.CandidateCrmProfile;
import com.hireflow.crm.entity.CandidateSource;
import com.hireflow.crm.entity.TalentPool;
import com.hireflow.crm.entity.TalentPoolMembership;
import com.hireflow.crm.repository.CandidateCrmProfileRepository;
import com.hireflow.crm.repository.CandidateSourceRepository;
import com.hireflow.crm.repository.TalentPoolMembershipRepository;
import com.hireflow.crm.repository.TalentPoolRepository;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.OrganizationMembershipRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class TalentPoolAndSourcingService {

    private static final Set<String> CRM_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "ADMIN");
    private static final Set<String> ADMIN_EDIT_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");
    private static final Set<String> VALID_SOURCE_TYPES = Set.of(
            "CAREER_WEBSITE", "EMPLOYEE_REFERRAL", "RECRUITMENT_CAMPAIGN", "RECRUITMENT_AGENCY",
            "JOB_BOARD", "UNIVERSITY_PLACEMENT", "PROFESSIONAL_NETWORKING", "DIRECT_APPLICATION",
            "INTERNAL_TALENT_POOL", "OTHER"
    );

    private final TalentPoolRepository poolRepo;
    private final TalentPoolMembershipRepository membershipRepo;
    private final CandidateCrmProfileRepository profileRepo;
    private final CandidateSourceRepository sourceRepo;
    private final OrganizationMembershipRepository orgMembershipRepo;
    private final TenantAccessService tenantAccess;
    private final CandidateCrmService crmService;
    private final CrmAuditAndScoringHelper helper;

    public TalentPoolAndSourcingService(
            TalentPoolRepository poolRepo,
            TalentPoolMembershipRepository membershipRepo,
            CandidateCrmProfileRepository profileRepo,
            CandidateSourceRepository sourceRepo,
            OrganizationMembershipRepository orgMembershipRepo,
            TenantAccessService tenantAccess,
            CandidateCrmService crmService,
            CrmAuditAndScoringHelper helper) {
        this.poolRepo = poolRepo;
        this.membershipRepo = membershipRepo;
        this.profileRepo = profileRepo;
        this.sourceRepo = sourceRepo;
        this.orgMembershipRepo = orgMembershipRepo;
        this.tenantAccess = tenantAccess;
        this.crmService = crmService;
        this.helper = helper;
    }

    @Transactional(readOnly = true)
    public List<TalentPoolSummaryDto> listPools(String actorEmail, Long orgId, String search, String category) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        String cat = category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)
                ? category.trim().toUpperCase(Locale.ROOT) : null;

        return poolRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId()).stream()
                .filter(p -> canAccessPool(actor, org.getId(), p))
                .filter(p -> cat == null || cat.equalsIgnoreCase(p.getCategory()))
                .filter(p -> q.isBlank() || (p.getName() + " " + (p.getDescription() != null ? p.getDescription() : "")
                        + " " + (p.getTags() != null ? p.getTags() : "")).toLowerCase(Locale.ROOT).contains(q))
                .map(this::toPoolSummaryDto)
                .toList();
    }

    @Transactional
    public TalentPoolSummaryDto savePool(String actorEmail, Long poolId, SaveTalentPoolRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        if (req.name() == null || req.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Talent pool name is required");
        }
        helper.assertSafeInput("pool.name", req.name());

        TalentPool pool = poolId != null
                ? poolRepo.findByIdAndOrganizationId(poolId, org.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found in organization"))
                : new TalentPool();

        pool.setOrganizationId(org.getId());
        pool.setName(req.name().trim());
        pool.setCategory(req.category() != null && !req.category().isBlank()
                ? req.category().trim().toUpperCase(Locale.ROOT).replace(' ', '_') : "GENERAL_TALENT");
        pool.setCustomCategory(Boolean.TRUE.equals(req.customCategory()));
        pool.setDescription(req.description() != null ? req.description().trim() : "");
        pool.setTags(req.tags() != null ? req.tags().trim() : "");
        pool.setVisibility(req.visibility() != null && Set.of("PRIVATE", "TEAM", "ORG_WIDE").contains(req.visibility().toUpperCase(Locale.ROOT))
                ? req.visibility().toUpperCase(Locale.ROOT) : "TEAM");
        pool.setAllowedRoles(req.allowedRoles() != null && !req.allowedRoles().isEmpty()
                ? String.join(",", req.allowedRoles())
                : "ORG_ADMIN,RECRUITER,HIRING_MANAGER");
        pool.setOwnerEmail(req.ownerEmail() != null && !req.ownerEmail().isBlank()
                ? req.ownerEmail().trim().toLowerCase(Locale.ROOT) : actorEmail);
        if (pool.getId() == null) pool.setStatus("ACTIVE");
        pool = poolRepo.save(pool);

        helper.recordAudit(org.getId(), actorEmail, "POOL", poolId == null ? "POOL_CREATED" : "POOL_UPDATED",
                "TALENT_POOL", String.valueOf(pool.getId()), "INFO", "Saved talent pool '" + pool.getName() + "'");
        return toPoolSummaryDto(pool);
    }

    @Transactional
    public TalentPoolSummaryDto archivePool(String actorEmail, Long poolId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        TalentPool pool = poolRepo.findByIdAndOrganizationId(poolId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found in organization"));
        pool.setStatus("ARCHIVED");
        pool = poolRepo.save(pool);
        helper.recordAudit(org.getId(), actorEmail, "POOL", "POOL_ARCHIVED", "TALENT_POOL",
                String.valueOf(pool.getId()), "WARN", "Archived pool '" + pool.getName() + "'");
        return toPoolSummaryDto(pool);
    }

    @Transactional(readOnly = true)
    public TalentPoolDetailDto getPoolDetail(String actorEmail, Long poolId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);

        TalentPool pool = poolRepo.findByIdAndOrganizationId(poolId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found in organization"));
        if (!canAccessPool(actor, org.getId(), pool)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You do not have visibility permissions for this talent pool");
        }

        List<TalentPoolMemberDto> members = membershipRepo.findByOrganizationIdAndPoolIdOrderByCreatedAtDesc(org.getId(), pool.getId())
                .stream()
                .map(m -> {
                    CandidateCrmProfile cp = profileRepo.findByIdAndOrganizationId(m.getCandidateProfileId(), org.getId()).orElse(null);
                    if (cp == null) return null;
                    return new TalentPoolMemberDto(
                            m.getId(), cp.getId(), cp.getFullName(), cp.getEmail(), cp.getHeadline(),
                            cp.getSkills(), m.getAvailabilityNote(), m.getInterestStatus(), m.getLastEngagedAt()
                    );
                })
                .filter(Objects::nonNull)
                .toList();
        return new TalentPoolDetailDto(toPoolSummaryDto(pool), members);
    }

    @Transactional
    public TalentPoolDetailDto assignMembers(String actorEmail, Long poolId, AssignPoolMembersRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        TalentPool pool = poolRepo.findByIdAndOrganizationId(poolId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found in organization"));
        if ("ARCHIVED".equals(pool.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot add candidates to an archived talent pool");
        }

        if (req.candidateProfileIds() == null || req.candidateProfileIds().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "At least one candidateProfileId is required");
        }

        for (Long cid : req.candidateProfileIds()) {
            CandidateCrmProfile cp = profileRepo.findByIdAndOrganizationId(cid, org.getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN,
                            "Candidate profile #" + cid + " not found in organization"));

            TalentPoolMembership mem = membershipRepo.findByPoolIdAndCandidateProfileId(pool.getId(), cp.getId())
                    .orElseGet(() -> {
                        TalentPoolMembership m = new TalentPoolMembership();
                        m.setOrganizationId(org.getId());
                        m.setPoolId(pool.getId());
                        m.setCandidateProfileId(cp.getId());
                        m.setAddedByEmail(actorEmail);
                        return m;
                    });
            if (req.availabilityNote() != null) mem.setAvailabilityNote(req.availabilityNote().trim());
            if (req.interestStatus() != null && !req.interestStatus().isBlank()) {
                mem.setInterestStatus(req.interestStatus().trim().toUpperCase(Locale.ROOT));
            }
            mem.setLastEngagedAt(Instant.now());
            membershipRepo.save(mem);

            crmService.logActivityInternal(org.getId(), cp.getId(), "POOL_ADDED",
                    "Added to talent pool: " + pool.getName(), mem.getAvailabilityNote(), "MEMBER", actorEmail);
        }

        helper.recordAudit(org.getId(), actorEmail, "POOL", "POOL_MEMBERS_ASSIGNED", "TALENT_POOL",
                String.valueOf(pool.getId()), "INFO", "Assigned " + req.candidateProfileIds().size() + " candidate(s)");
        return getPoolDetail(actorEmail, pool.getId(), org.getId());
    }

    @Transactional
    public void removeMember(String actorEmail, Long poolId, Long candidateProfileId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);
        poolRepo.findByIdAndOrganizationId(poolId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found in organization"));

        membershipRepo.deleteByPoolIdAndCandidateProfileIdAndOrganizationId(poolId, candidateProfileId, org.getId());
        helper.recordAudit(org.getId(), actorEmail, "POOL", "POOL_MEMBER_REMOVED", "TALENT_POOL",
                String.valueOf(poolId), "INFO", "Removed candidate #" + candidateProfileId + " from pool #" + poolId);
    }

    // --- Candidate Sourcing & Conversion ---
    @Transactional(readOnly = true)
    public List<CandidateSourceDto> listSources(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);
        return sourceRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(s -> new CandidateSourceDto(s.getId(), s.getCandidateProfileId(), s.getSourceType(), s.getSourceName(),
                        s.getCampaignName(), s.getReferrerEmail(), s.getConversionStage(), s.getNotes(), s.getCreatedAt()))
                .toList();
    }

    @Transactional
    public CandidateSourceDto recordSource(String actorEmail, RecordSourceRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_EDIT_ROLES);

        CandidateCrmProfile cp = profileRepo.findByIdAndOrganizationId(req.candidateProfileId(), org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found in organization"));

        String st = req.sourceType() != null ? req.sourceType().trim().toUpperCase(Locale.ROOT) : "OTHER";
        if (!VALID_SOURCE_TYPES.contains(st)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid sourceType: " + st);
        }

        CandidateSource src = new CandidateSource();
        src.setOrganizationId(org.getId());
        src.setCandidateProfileId(cp.getId());
        src.setSourceType(st);
        src.setSourceName(req.sourceName() != null && !req.sourceName().isBlank() ? req.sourceName().trim() : st);
        src.setCampaignName(req.campaignName() != null ? req.campaignName().trim() : null);
        src.setReferrerEmail(req.referrerEmail() != null ? req.referrerEmail().trim() : null);
        src.setConversionStage(req.conversionStage() != null && !req.conversionStage().isBlank()
                ? req.conversionStage().trim().toUpperCase(Locale.ROOT) : "SOURCED");
        src.setNotes(req.notes());
        src = sourceRepo.save(src);

        helper.recordAudit(org.getId(), actorEmail, "SOURCE", "SOURCE_ATTRIBUTED", "CANDIDATE_SOURCE",
                String.valueOf(src.getId()), "INFO", "Attributed " + st + " to candidate #" + cp.getId());
        return new CandidateSourceDto(src.getId(), src.getCandidateProfileId(), src.getSourceType(), src.getSourceName(),
                src.getCampaignName(), src.getReferrerEmail(), src.getConversionStage(), src.getNotes(), src.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<SourcePerformanceDto> getSourcePerformance(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), CRM_ROLES);
        return computeSourceFunnel(org.getId());
    }

    public List<SourcePerformanceDto> computeSourceFunnel(Long orgId) {
        Map<String, List<CandidateSource>> byType = new LinkedHashMap<>();
        for (CandidateSource s : sourceRepo.findByOrganizationIdOrderByCreatedAtDesc(orgId)) {
            byType.computeIfAbsent(s.getSourceType(), k -> new ArrayList<>()).add(s);
        }
        List<SourcePerformanceDto> result = new ArrayList<>();
        for (Map.Entry<String, List<CandidateSource>> entry : byType.entrySet()) {
            long total = entry.getValue().size();
            long applied = entry.getValue().stream().filter(x -> Set.of("APPLIED", "INTERVIEWED", "HIRED").contains(x.getConversionStage())).count();
            long interviewed = entry.getValue().stream().filter(x -> Set.of("INTERVIEWED", "HIRED").contains(x.getConversionStage())).count();
            long hired = entry.getValue().stream().filter(x -> "HIRED".equals(x.getConversionStage())).count();

            result.add(new SourcePerformanceDto(
                    entry.getKey(),
                    total,
                    applied,
                    interviewed,
                    hired,
                    pct(applied, total),
                    pct(interviewed, total),
                    pct(hired, total)
            ));
        }
        return result;
    }

    private double pct(long num, long denom) {
        return denom == 0 ? 0.0 : Math.round((num * 10000.0) / denom) / 100.0;
    }

    private boolean canAccessPool(User actor, Long orgId, TalentPool pool) {
        if (tenantAccess.isPlatformAdmin(actor)) return true;
        if ("PRIVATE".equalsIgnoreCase(pool.getVisibility())) {
            return actor.getEmail().equalsIgnoreCase(pool.getOwnerEmail());
        }
        Optional<OrganizationMembership> m = orgMembershipRepo.findByOrganizationIdAndUserId(orgId, actor.getId());
        String orgRole = m.map(OrganizationMembership::getRole).orElse("").toUpperCase(Locale.ROOT);
        if ("ORG_ADMIN".equals(orgRole)) return true;
        List<String> allowed = Arrays.stream(pool.getAllowedRoles().split(",")).map(String::trim).toList();
        return allowed.contains(orgRole) || actor.getRoles().stream().map(Role::getName).anyMatch(allowed::contains);
    }

    public TalentPoolSummaryDto toPoolSummaryDto(TalentPool p) {
        return new TalentPoolSummaryDto(
                p.getId(), p.getOrganizationId(), p.getName(), p.getCategory(), p.isCustomCategory(),
                p.getDescription(), p.getTags(), p.getVisibility(),
                Arrays.stream(p.getAllowedRoles().split(",")).map(String::trim).filter(s -> !s.isBlank()).toList(),
                p.getOwnerEmail(), p.getStatus(), membershipRepo.countByPoolId(p.getId()), p.getUpdatedAt()
        );
    }
}
