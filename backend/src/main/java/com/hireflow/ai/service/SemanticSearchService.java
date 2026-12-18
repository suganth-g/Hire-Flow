package com.hireflow.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.ai.entity.ResumeExtraction;
import com.hireflow.ai.entity.SemanticSearchHistory;
import com.hireflow.ai.repository.ResumeExtractionRepository;
import com.hireflow.ai.repository.SemanticSearchHistoryRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class SemanticSearchService {

    private static final Set<String> RECRUITER_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "TECHNICAL_EVALUATOR", "ADMIN");

    private static final Map<String, List<String>> SEMANTIC_SYNONYMS = Map.ofEntries(
            Map.entry("backend", List.of("java", "spring boot", "postgresql", "microservices", "rest")),
            Map.entry("frontend", List.of("react", "typescript", "javascript", "tailwind")),
            Map.entry("fullstack", List.of("java", "spring boot", "react", "typescript", "postgresql")),
            Map.entry("devops", List.of("docker", "kubernetes", "aws", "ci/cd", "linux")),
            Map.entry("cloud", List.of("aws", "docker", "kubernetes")),
            Map.entry("k8s", List.of("kubernetes")),
            Map.entry("pg", List.of("postgresql", "sql")),
            Map.entry("db", List.of("postgresql", "sql", "redis"))
    );

    public record SearchRequest(
            Long organizationId,
            String query,
            List<String> skills,
            Integer minExperienceYears,
            String location,
            Long jobId
    ) {}

    public record CandidateSearchHit(
            Long parseJobId,
            Long candidateUserId,
            String candidateName,
            String location,
            Integer experienceYears,
            String technicalSkills,
            int relevanceScore,
            List<String> matchedTerms,
            String explanation
    ) {}

    public record SearchResponse(
            Long historyId,
            Long organizationId,
            String query,
            List<CandidateSearchHit> results,
            int totalHits
    ) {}

    public record SearchHistoryDto(Long id, String queryText, String filtersJson, int resultCount, Instant createdAt) {}

    private final ResumeExtractionRepository extractionRepo;
    private final SemanticSearchHistoryRepository historyRepo;
    private final TenantAccessService tenantAccess;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public SemanticSearchService(
            ResumeExtractionRepository extractionRepo,
            SemanticSearchHistoryRepository historyRepo,
            TenantAccessService tenantAccess,
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper) {
        this.extractionRepo = extractionRepo;
        this.historyRepo = historyRepo;
        this.tenantAccess = tenantAccess;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public SearchResponse searchCandidates(String actorEmail, SearchRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        String query = req.query() != null ? req.query().trim() : "";
        Set<String> expandedTerms = expandTokens(query, req.skills());
        Set<Long> jobCandidateFilter = req.jobId() != null ? loadAppliedCandidatesForOrgJob(org.getId(), req.jobId()) : null;

        List<CandidateSearchHit> hits = new ArrayList<>();

        // 1. Search parsed resumes within this organization
        List<ResumeExtraction> resumes = extractionRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        for (ResumeExtraction ext : resumes) {
            if (req.minExperienceYears() != null && (ext.getExperienceYears() == null || ext.getExperienceYears() < req.minExperienceYears())) {
                continue;
            }
            if (req.location() != null && !req.location().isBlank()) {
                String loc = ext.getLocation() != null ? ext.getLocation().toLowerCase(Locale.ROOT) : "";
                if (!loc.contains(req.location().trim().toLowerCase(Locale.ROOT))) {
                    continue;
                }
            }
            String corpus = String.join(" ",
                    safe(ext.getFullName()), safe(ext.getSummary()), safe(ext.getTechnicalSkills()),
                    safe(ext.getSoftSkills()), safe(ext.getWorkExperience()), safe(ext.getEducation()),
                    safe(ext.getLocation())).toLowerCase(Locale.ROOT);

            List<String> matched = expandedTerms.stream().filter(corpus::contains).toList();
            if (expandedTerms.isEmpty() || !matched.isEmpty()) {
                int rel = expandedTerms.isEmpty() ? 70
                        : (int) Math.min(100, Math.round((matched.size() * 100.0) / Math.max(1, Math.min(5, expandedTerms.size()))));
                hits.add(new CandidateSearchHit(
                        ext.getParseJobId(),
                        null,
                        !safe(ext.getFullName()).isBlank() ? ext.getFullName() : "Parsed Candidate #" + ext.getParseJobId(),
                        safe(ext.getLocation()),
                        ext.getExperienceYears() != null ? ext.getExperienceYears() : 0,
                        safe(ext.getTechnicalSkills()),
                        rel,
                        matched,
                        matched.isEmpty()
                                ? "Matched structured filter criteria within organization #" + org.getId()
                                : "Semantic term overlap on verified profile fields: " + String.join(", ", matched)
                ));
            }
        }

        // 2. Also include organization applicants from user_profiles so existing platform candidates are searchable
        List<Map<String, Object>> orgApplicants = jdbcTemplate.queryForList(
                "SELECT DISTINCT u.id AS user_id, u.full_name, up.location, up.work_experience, up.technical_skills, up.bio " +
                        "FROM candidate_applications ca " +
                        "JOIN job_postings jp ON ca.job_id = jp.id " +
                        "JOIN users u ON ca.candidate_id = u.id " +
                        "LEFT JOIN user_profiles up ON u.id = up.user_id " +
                        "WHERE jp.organization_id = ?",
                org.getId()
        );
        for (Map<String, Object> row : orgApplicants) {
            Long uid = ((Number) row.get("user_id")).longValue();
            if (jobCandidateFilter != null && !jobCandidateFilter.contains(uid)) {
                continue;
            }
            String workExp = row.get("work_experience") != null ? String.valueOf(row.get("work_experience")) : "";
            int exp = parseExperienceYears(workExp);
            String loc = row.get("location") != null ? String.valueOf(row.get("location")) : "";
            String tech = row.get("technical_skills") != null ? String.valueOf(row.get("technical_skills")) : "";
            String bio = row.get("bio") != null ? String.valueOf(row.get("bio")) : "";
            String name = String.valueOf(row.get("full_name"));

            if (req.minExperienceYears() != null && exp < req.minExperienceYears()) continue;
            if (req.location() != null && !req.location().isBlank() && !loc.toLowerCase(Locale.ROOT).contains(req.location().trim().toLowerCase(Locale.ROOT))) {
                continue;
            }

            String corpus = (name + " " + loc + " " + tech + " " + bio + " " + workExp).toLowerCase(Locale.ROOT);
            List<String> matched = expandedTerms.stream().filter(corpus::contains).toList();
            if (expandedTerms.isEmpty() || !matched.isEmpty()) {
                int rel = expandedTerms.isEmpty() ? 65
                        : (int) Math.min(100, Math.round((matched.size() * 100.0) / Math.max(1, Math.min(5, expandedTerms.size()))));
                hits.add(new CandidateSearchHit(
                        null, uid, name, loc, exp, tech, rel, matched,
                        matched.isEmpty()
                                ? "Matched applicant profile filters within organization #" + org.getId()
                                : "Matched applicant skills/experience terms: " + String.join(", ", matched)
                ));
            }
        }

        hits.sort(Comparator.comparingInt(CandidateSearchHit::relevanceScore).reversed());

        SemanticSearchHistory hist = new SemanticSearchHistory();
        hist.setOrganizationId(org.getId());
        hist.setUserId(actor.getId());
        hist.setQueryText(query.isBlank() ? "[Filter Search]" : query);
        hist.setResultCount(hits.size());
        try {
            hist.setFiltersJson(objectMapper.writeValueAsString(Map.of(
                    "skills", req.skills() != null ? req.skills() : List.of(),
                    "minExperienceYears", req.minExperienceYears() != null ? req.minExperienceYears() : 0,
                    "location", req.location() != null ? req.location() : ""
            )));
        } catch (Exception ex) {
            hist.setFiltersJson("{}");
        }
        hist = historyRepo.save(hist);

        return new SearchResponse(hist.getId(), org.getId(), query, hits, hits.size());
    }

    @Transactional(readOnly = true)
    public List<SearchHistoryDto> getHistory(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);
        return historyRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .limit(25)
                .map(h -> new SearchHistoryDto(h.getId(), h.getQueryText(), h.getFiltersJson(), h.getResultCount(), h.getCreatedAt()))
                .toList();
    }

    private Set<String> expandTokens(String query, List<String> skills) {
        Set<String> tokens = new LinkedHashSet<>();
        if (skills != null) {
            skills.stream().filter(Objects::nonNull).map(s -> s.trim().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty()).forEach(tokens::add);
        }
        if (query != null && !query.isBlank()) {
            for (String token : query.toLowerCase(Locale.ROOT).split("[\\s,;]+")) {
                String clean = token.trim();
                if (clean.length() >= 2 && !Set.of("with", "and", "the", "for", "who", "has", "years", "experience").contains(clean)) {
                    tokens.add(clean);
                    List<String> syns = SEMANTIC_SYNONYMS.get(clean);
                    if (syns != null) tokens.addAll(syns);
                }
            }
        }
        return tokens;
    }

    private Set<Long> loadAppliedCandidatesForOrgJob(Long orgId, Long jobId) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT ca.candidate_id FROM candidate_applications ca JOIN job_postings jp ON ca.job_id = jp.id WHERE jp.organization_id = ? AND jp.id = ?",
                Long.class, orgId, jobId);
        return new HashSet<>(ids);
    }

    private int parseExperienceYears(String workExp) {
        if (workExp == null || workExp.isBlank()) return 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})\\s*(?:years|yrs)").matcher(workExp.toLowerCase(Locale.ROOT));
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private String safe(String v) { return v != null ? v : ""; }
}
