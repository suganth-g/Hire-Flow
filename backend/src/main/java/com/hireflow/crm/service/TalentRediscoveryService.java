package com.hireflow.crm.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.ai.service.AiOrchestrationService;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.crm.dto.CrmPhase19Dtos.*;
import com.hireflow.crm.entity.CandidateCrmProfile;
import com.hireflow.crm.entity.SavedTalentSearch;
import com.hireflow.crm.entity.TalentPoolMembership;
import com.hireflow.crm.entity.TalentRediscoveryResult;
import com.hireflow.crm.repository.CandidateCrmProfileRepository;
import com.hireflow.crm.repository.SavedTalentSearchRepository;
import com.hireflow.crm.repository.TalentPoolMembershipRepository;
import com.hireflow.crm.repository.TalentPoolRepository;
import com.hireflow.crm.repository.TalentRediscoveryResultRepository;
import com.hireflow.enterprise.entity.JobPosting;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Explainable AI-assisted Talent Rediscovery Engine:
 * - Matches CRM candidate profiles and talent pools against job descriptions, required/preferred skills,
 *   experience, location, and availability using semantic synonym expansion.
 * - Strictly enforces AI safety: blocks protected characteristics, separates missing data from negative evidence,
 *   logs executions in AiOrchestrationService, and supports recruiter override/disregard.
 */
@Service
public class TalentRediscoveryService {

    private static final Set<String> SEARCH_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "ADMIN");
    private static final Map<String, List<String>> SYNONYMS = Map.ofEntries(
            Map.entry("backend", List.of("java", "spring boot", "postgresql", "microservices", "rest")),
            Map.entry("frontend", List.of("react", "typescript", "javascript", "css", "tailwind")),
            Map.entry("fullstack", List.of("java", "spring boot", "react", "typescript")),
            Map.entry("ai", List.of("python", "nlp", "rag", "llm", "machine learning")),
            Map.entry("cloud", List.of("aws", "docker", "kubernetes", "ci/cd"))
    );

    private static final List<String> KNOWN_SKILLS = List.of(
            "Java", "Spring Boot", "React", "TypeScript", "JavaScript", "PostgreSQL",
            "Python", "Docker", "Kubernetes", "AWS", "Redis", "Microservices", "REST", "CI/CD"
    );

    private final CandidateCrmProfileRepository profileRepo;
    private final TalentPoolRepository poolRepo;
    private final TalentPoolMembershipRepository poolMemRepo;
    private final SavedTalentSearchRepository searchRepo;
    private final TalentRediscoveryResultRepository resultRepo;
    private final JobPostingRepository jobRepo;
    private final TalentPoolAndSourcingService poolService;
    private final AiOrchestrationService aiOrchestration;
    private final TenantAccessService tenantAccess;
    private final CrmAuditAndScoringHelper helper;
    private final ObjectMapper objectMapper;

    public TalentRediscoveryService(
            CandidateCrmProfileRepository profileRepo,
            TalentPoolRepository poolRepo,
            TalentPoolMembershipRepository poolMemRepo,
            SavedTalentSearchRepository searchRepo,
            TalentRediscoveryResultRepository resultRepo,
            JobPostingRepository jobRepo,
            TalentPoolAndSourcingService poolService,
            AiOrchestrationService aiOrchestration,
            TenantAccessService tenantAccess,
            CrmAuditAndScoringHelper helper,
            ObjectMapper objectMapper) {
        this.profileRepo = profileRepo;
        this.poolRepo = poolRepo;
        this.poolMemRepo = poolMemRepo;
        this.searchRepo = searchRepo;
        this.resultRepo = resultRepo;
        this.jobRepo = jobRepo;
        this.poolService = poolService;
        this.aiOrchestration = aiOrchestration;
        this.tenantAccess = tenantAccess;
        this.helper = helper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public RediscoveryResponseDto searchAndRediscover(String actorEmail, RediscoverySearchRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), SEARCH_ROLES);

        helper.rejectProtectedAttributes(org.getId(), actorEmail, req.query());
        helper.rejectProtectedAttributes(org.getId(), actorEmail, req.location());

        JobPosting job = null;
        if (req.jobId() != null) {
            job = jobRepo.findById(req.jobId())
                    .orElseThrow(() -> new ResourceNotFoundException("Job posting not found"));
            if (!Objects.equals(job.getOrganization().getId(), org.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Cannot run talent rediscovery for another organization's job");
            }
        }

        Set<String> targetTerms = buildExpandedSearchTerms(req, job);
        Set<Long> poolFilter = null;
        if (req.poolId() != null) {
            poolRepo.findByIdAndOrganizationId(req.poolId(), org.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found in organization"));
            poolFilter = new HashSet<>();
            for (TalentPoolMembership m : poolMemRepo.findByOrganizationIdAndPoolIdOrderByCreatedAtDesc(org.getId(), req.poolId())) {
                poolFilter.add(m.getCandidateProfileId());
            }
        }

        SavedTalentSearch savedSearch = null;
        if (Boolean.TRUE.equals(req.saveSearch())) {
            savedSearch = new SavedTalentSearch();
            savedSearch.setOrganizationId(org.getId());
            savedSearch.setName(req.searchName() != null && !req.searchName().isBlank()
                    ? req.searchName().trim() : "Rediscovery " + Instant.now());
            savedSearch.setQueryText(req.query());
            savedSearch.setSkillsCsv(String.join(",", targetTerms));
            savedSearch.setMinExperienceYears(req.minExperienceYears());
            savedSearch.setLocation(req.location());
            savedSearch.setJobId(job != null ? job.getId() : null);
            savedSearch.setPoolId(req.poolId());
            savedSearch.setCreatedByEmail(actorEmail);
            savedSearch.setLastRunAt(Instant.now());
            savedSearch = searchRepo.save(savedSearch);
        }

        List<CandidateCrmProfile> candidates = profileRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId());
        List<RediscoveryMatchDto> matches = new ArrayList<>();

        for (CandidateCrmProfile cp : candidates) {
            if ("ARCHIVED".equalsIgnoreCase(cp.getEngagementStatus())) continue;
            if (poolFilter != null && !poolFilter.contains(cp.getId())) continue;
            if (req.minExperienceYears() != null && cp.getExperienceYears() < req.minExperienceYears()) continue;
            if (req.location() != null && !req.location().isBlank()) {
                String loc = cp.getLocation() != null ? cp.getLocation().toLowerCase(Locale.ROOT) : "";
                if (!loc.contains(req.location().trim().toLowerCase(Locale.ROOT))) continue;
            }

            String corpus = String.join(" ",
                    safe(cp.getSkills()), safe(cp.getHeadline()), safe(cp.getWorkExperience()),
                    safe(cp.getEducation()), safe(cp.getLocation())).toLowerCase(Locale.ROOT);

            List<String> matched = targetTerms.stream().filter(corpus::contains).sorted().toList();
            List<String> missing = targetTerms.stream().filter(t -> !corpus.contains(t)).sorted().toList();

            int skillPct = targetTerms.isEmpty() ? 65
                    : (int) Math.round((matched.size() * 80.0) / targetTerms.size());
            int expBonus = (req.minExperienceYears() != null && cp.getExperienceYears() >= req.minExperienceYears()) ? 10 : 0;
            int availBonus = ("IMMEDIATE".equalsIgnoreCase(cp.getAvailabilityStatus()) || "TWO_WEEKS".equalsIgnoreCase(cp.getAvailabilityStatus())) ? 10 : 5;
            int score = Math.min(100, skillPct + expBonus + availBonus);

            if (!targetTerms.isEmpty() && matched.isEmpty()) continue;

            String missingNote = cp.getWorkExperience() == null || cp.getWorkExperience().isBlank() || cp.getSkills() == null || cp.getSkills().isBlank()
                    ? "Candidate omitted optional skills/work-history text; missing data is NOT treated as negative suitability."
                    : "Verified against candidate-supplied skills, experience, and location only.";

            String explanation = "Matched " + matched.size() + " of " + Math.max(1, targetTerms.size())
                    + " skill/domain criteria; experience=" + cp.getExperienceYears() + "y; availability=" + cp.getAvailabilityStatus()
                    + ". Human review required prior to any hiring action.";

            TalentRediscoveryResult rec = new TalentRediscoveryResult();
            rec.setOrganizationId(org.getId());
            rec.setJobId(job != null ? job.getId() : null);
            rec.setSavedSearchId(savedSearch != null ? savedSearch.getId() : null);
            rec.setCandidateProfileId(cp.getId());
            rec.setRelevanceScore(score);
            rec.setMatchedSkillsJson(writeList(matched));
            rec.setMissingSkillsJson(writeList(missing));
            rec.setMissingInfoNote(missingNote);
            rec.setEvidenceExplanation(explanation);
            rec.setOverrideStatus("ACTIVE");
            rec = resultRepo.save(rec);

            matches.add(toMatchDto(rec, cp));
        }

        matches.sort(Comparator.comparingInt(RediscoveryMatchDto::relevanceScore).reversed());

        if (savedSearch != null) {
            savedSearch.setLastResultCount(matches.size());
            savedSearch.setLastRunAt(Instant.now());
            searchRepo.save(savedSearch);
        }

        // Log AI recommendation execution cleanly through Phase 12 AiOrchestrationService
        aiOrchestration.executeTask(
                org.getId(), actor.getId(), actorEmail, "TALENT_REDISCOVERY", "MATCH_EXPLAIN",
                "Job=" + (job != null ? job.getTitle() : "Custom") + " Terms=" + targetTerms,
                "Evaluated " + candidates.size() + " CRM profiles -> " + matches.size() + " evidence-backed matches"
        );

        // Recommend relevant talent pools matching search terms
        List<TalentPoolSummaryDto> recommendedPools = poolRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId()).stream()
                .filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus()))
                .filter(p -> targetTerms.isEmpty() || targetTerms.stream().anyMatch(t ->
                        (p.getName() + " " + safe(p.getTags()) + " " + safe(p.getDescription())).toLowerCase(Locale.ROOT).contains(t)))
                .map(poolService::toPoolSummaryDto)
                .toList();

        helper.recordAudit(org.getId(), actorEmail, "REDISCOVERY", "TALENT_REDISCOVERY_RUN", "TALENT_SEARCH",
                savedSearch != null ? String.valueOf(savedSearch.getId()) : null, "INFO",
                "Returned " + matches.size() + " explainable candidate matches across " + recommendedPools.size() + " pool(s)");

        return new RediscoveryResponseDto(savedSearch != null ? savedSearch.getId() : null, matches, recommendedPools);
    }

    @Transactional
    public RediscoveryMatchDto overrideResult(String actorEmail, Long resultId, Long orgId, String overrideStatus, String notes) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), SEARCH_ROLES);

        TalentRediscoveryResult rec = resultRepo.findByIdAndOrganizationId(resultId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Rediscovery result not found in organization"));
        String st = overrideStatus != null ? overrideStatus.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("ACTIVE", "SHORTLISTED_BY_HUMAN", "DISREGARDED_BY_HUMAN").contains(st)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "overrideStatus must be ACTIVE, SHORTLISTED_BY_HUMAN, or DISREGARDED_BY_HUMAN");
        }
        rec.setOverrideStatus(st);
        rec.setOverriddenByEmail(actorEmail);
        rec.setOverrideNotes(notes != null ? notes.trim() : null);
        rec = resultRepo.save(rec);

        aiOrchestration.recordApproval(org.getId(), null, "TALENT_REDISCOVERY_RESULT", String.valueOf(rec.getId()),
                !"DISREGARDED_BY_HUMAN".equals(st), actorEmail, notes != null ? notes : "Recruiter override: " + st);

        CandidateCrmProfile cp = profileRepo.findByIdAndOrganizationId(rec.getCandidateProfileId(), org.getId()).orElseThrow();
        return toMatchDto(rec, cp);
    }

    @Transactional(readOnly = true)
    public List<SavedSearchDto> listSavedSearches(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), SEARCH_ROLES);
        return searchRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId()).stream()
                .map(s -> new SavedSearchDto(s.getId(), s.getName(), s.getQueryText(), s.getSkillsCsv(),
                        s.getMinExperienceYears(), s.getLocation(), s.getJobId(), s.getPoolId(),
                        s.getCreatedByEmail(), s.getLastRunAt(), s.getLastResultCount()))
                .toList();
    }

    @Transactional
    public RediscoveryResponseDto rerunSavedSearch(String actorEmail, Long savedSearchId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), SEARCH_ROLES);

        SavedTalentSearch s = searchRepo.findByIdAndOrganizationId(savedSearchId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found in organization"));
        List<String> skills = s.getSkillsCsv() != null
                ? Arrays.stream(s.getSkillsCsv().split(",")).map(String::trim).filter(x -> !x.isBlank()).toList()
                : List.of();
        return searchAndRediscover(actorEmail, new RediscoverySearchRequest(
                org.getId(), s.getJobId(), s.getPoolId(), s.getQueryText(), skills, List.of(),
                s.getMinExperienceYears(), s.getLocation(), false, s.getName()
        ));
    }

    private Set<String> buildExpandedSearchTerms(RediscoverySearchRequest req, JobPosting job) {
        Set<String> terms = new LinkedHashSet<>();
        if (req.requiredSkills() != null) {
            req.requiredSkills().forEach(s -> addExpanded(terms, s));
        }
        if (req.preferredSkills() != null) {
            req.preferredSkills().forEach(s -> addExpanded(terms, s));
        }
        if (req.query() != null && !req.query().isBlank()) {
            for (String tok : req.query().split("[,\\s]+")) {
                if (tok.trim().length() >= 2) addExpanded(terms, tok);
            }
        }
        if (job != null) {
            String jd = (job.getTitle() + " " + job.getDescription()).toLowerCase(Locale.ROOT);
            for (String sk : KNOWN_SKILLS) {
                if (jd.contains(sk.toLowerCase(Locale.ROOT))) {
                    terms.add(sk.toLowerCase(Locale.ROOT));
                }
            }
        }
        return terms;
    }

    private void addExpanded(Set<String> out, String raw) {
        if (raw == null || raw.isBlank()) return;
        String clean = raw.trim().toLowerCase(Locale.ROOT);
        out.add(clean);
        if (SYNONYMS.containsKey(clean)) {
            out.addAll(SYNONYMS.get(clean));
        }
    }

    private RediscoveryMatchDto toMatchDto(TalentRediscoveryResult r, CandidateCrmProfile cp) {
        return new RediscoveryMatchDto(
                r.getId(), cp.getId(), cp.getFullName(), cp.getHeadline(), cp.getLocation(),
                cp.getExperienceYears(), cp.getAvailabilityStatus(), cp.getInterestLevel(),
                r.getRelevanceScore(), readList(r.getMatchedSkillsJson()), readList(r.getMissingSkillsJson()),
                r.getMissingInfoNote(), r.getEvidenceExplanation(), r.getOverrideStatus(),
                r.getOverriddenByEmail(), r.getOverrideNotes()
        );
    }

    private String writeList(List<String> list) {
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private List<String> readList(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
