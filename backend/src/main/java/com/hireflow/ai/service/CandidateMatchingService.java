package com.hireflow.ai.service;

import com.hireflow.ai.entity.CandidateJobMatch;
import com.hireflow.ai.entity.MatchEvidence;
import com.hireflow.ai.entity.ResumeExtraction;
import com.hireflow.ai.entity.ResumeParseJob;
import com.hireflow.ai.repository.CandidateJobMatchRepository;
import com.hireflow.ai.repository.MatchEvidenceRepository;
import com.hireflow.ai.repository.ResumeExtractionRepository;
import com.hireflow.ai.repository.ResumeParseJobRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.JobPosting;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class CandidateMatchingService {

    private static final Set<String> RECRUITER_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "TECHNICAL_EVALUATOR", "ADMIN");
    private static final List<String> STANDARD_SKILL_KEYWORDS = List.of(
            "Java", "Spring Boot", "React", "TypeScript", "JavaScript", "PostgreSQL", "Python",
            "Docker", "Kubernetes", "AWS", "Redis", "GraphQL", "Node.js", "Go", "C++", "SQL",
            "Microservices", "REST", "CI/CD", "Linux", "WebRTC", "System Design"
    );

    public record MatchEvidenceDto(String signalType, String signalName, boolean matched, String evidenceText, int weight) {}

    public record MatchDto(
            Long id,
            Long organizationId,
            Long jobId,
            String jobTitle,
            Long candidateUserId,
            Long parseJobId,
            String candidateLabel,
            int matchScore,
            String skillsOverlap,
            String skillsGap,
            String missingInformation,
            String relevantExperienceSummary,
            String explanation,
            boolean mandatoryMet,
            String humanReviewStatus,
            String reviewedByEmail,
            Instant reviewedAt,
            List<MatchEvidenceDto> evidences,
            Instant updatedAt
    ) {}

    public record EvaluateMatchRequest(Long organizationId, Long jobId, Long parseJobId) {}
    public record ReviewMatchRequest(Long organizationId, String decisionStatus, String notes) {}

    private final CandidateJobMatchRepository matchRepo;
    private final MatchEvidenceRepository evidenceRepo;
    private final JobPostingRepository jobRepo;
    private final ResumeParseJobRepository resumeJobRepo;
    private final ResumeExtractionRepository extractionRepo;
    private final TenantAccessService tenantAccess;
    private final AiOrchestrationService orchestration;

    public CandidateMatchingService(
            CandidateJobMatchRepository matchRepo,
            MatchEvidenceRepository evidenceRepo,
            JobPostingRepository jobRepo,
            ResumeParseJobRepository resumeJobRepo,
            ResumeExtractionRepository extractionRepo,
            TenantAccessService tenantAccess,
            AiOrchestrationService orchestration) {
        this.matchRepo = matchRepo;
        this.evidenceRepo = evidenceRepo;
        this.jobRepo = jobRepo;
        this.resumeJobRepo = resumeJobRepo;
        this.extractionRepo = extractionRepo;
        this.tenantAccess = tenantAccess;
        this.orchestration = orchestration;
    }

    @Transactional
    public MatchDto evaluateMatch(String actorEmail, EvaluateMatchRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        JobPosting job = jobRepo.findById(req.jobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found"));
        if (!Objects.equals(job.getOrganization().getId(), org.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Cross-organization job matching is not permitted");
        }

        ResumeParseJob resumeJob = resumeJobRepo.findByIdAndOrganizationId(req.parseJobId(), org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found in this organization"));
        ResumeExtraction ext = extractionRepo.findByParseJobIdAndOrganizationId(resumeJob.getId(), org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume extraction not found"));

        return computeAndPersistMatch(actor, org, job, resumeJob, ext);
    }

    @Transactional
    public List<MatchDto> recalculateJobMatches(String actorEmail, Long orgId, Long jobId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        JobPosting job = jobRepo.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found"));
        if (!Objects.equals(job.getOrganization().getId(), org.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Job does not belong to this organization");
        }

        List<ResumeParseJob> resumes = resumeJobRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        List<MatchDto> results = new ArrayList<>();
        for (ResumeParseJob rj : resumes) {
            if (rj.getDuplicateOfJobId() != null) continue;
            extractionRepo.findByParseJobIdAndOrganizationId(rj.getId(), org.getId())
                    .ifPresent(ext -> results.add(computeAndPersistMatch(actor, org, job, rj, ext)));
        }
        results.sort(Comparator.comparingInt(MatchDto::matchScore).reversed());
        return results;
    }

    @Transactional(readOnly = true)
    public List<MatchDto> listMatches(String actorEmail, Long orgId, Long jobId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        List<CandidateJobMatch> list = jobId != null
                ? matchRepo.findByOrganizationIdAndJobIdOrderByMatchScoreDesc(org.getId(), jobId)
                : matchRepo.findByOrganizationIdOrderByMatchScoreDesc(org.getId());

        Map<Long, String> jobTitles = new HashMap<>();
        return list.stream().map(m -> {
            String title = jobTitles.computeIfAbsent(m.getJobId(),
                    id -> jobRepo.findById(id).map(JobPosting::getTitle).orElse("Job #" + id));
            List<MatchEvidenceDto> evs = evidenceRepo.findByMatchIdOrderByWeightDescIdAsc(m.getId()).stream()
                    .map(e -> new MatchEvidenceDto(e.getSignalType(), e.getSignalName(), e.isMatched(), e.getEvidenceText(), e.getWeight()))
                    .toList();
            return toDto(m, title, evs);
        }).toList();
    }

    @Transactional
    public MatchDto reviewMatch(String actorEmail, Long matchId, ReviewMatchRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        CandidateJobMatch match = matchRepo.findByIdAndOrganizationId(matchId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Match record not found in this organization"));

        String decision = req.decisionStatus() != null && !req.decisionStatus().isBlank()
                ? req.decisionStatus().trim().toUpperCase(Locale.ROOT)
                : "REVIEWED_BY_HUMAN";
        match.setHumanReviewStatus(decision);
        match.setReviewedByEmail(actorEmail);
        match.setReviewedAt(Instant.now());
        match = matchRepo.save(match);

        orchestration.recordApproval(org.getId(), null, "CANDIDATE_MATCH", String.valueOf(matchId),
                true, actorEmail, req.notes());
        tenantAccess.recordAudit(org, actorEmail, "MATCH_HUMAN_REVIEWED", "MATCH", String.valueOf(matchId));

        String title = jobRepo.findById(match.getJobId()).map(JobPosting::getTitle).orElse("Job #" + match.getJobId());
        List<MatchEvidenceDto> evs = evidenceRepo.findByMatchIdOrderByWeightDescIdAsc(match.getId()).stream()
                .map(e -> new MatchEvidenceDto(e.getSignalType(), e.getSignalName(), e.isMatched(), e.getEvidenceText(), e.getWeight()))
                .toList();
        return toDto(match, title, evs);
    }

    private MatchDto computeAndPersistMatch(User actor, Organization org, JobPosting job, ResumeParseJob resumeJob, ResumeExtraction ext) {
        String jdText = (job.getTitle() + " " + job.getDescription()).toLowerCase(Locale.ROOT);
        List<String> jobSkills = STANDARD_SKILL_KEYWORDS.stream()
                .filter(k -> jdText.contains(k.toLowerCase(Locale.ROOT)))
                .toList();
        if (jobSkills.isEmpty()) {
            jobSkills = List.of("Java", "Spring Boot", "PostgreSQL");
        }

        String candCorpus = (notNull(ext.getTechnicalSkills()) + " " + notNull(ext.getSoftSkills()) + " "
                + notNull(ext.getWorkExperience()) + " " + notNull(ext.getRawExtractedText())).toLowerCase(Locale.ROOT);

        List<String> overlap = new ArrayList<>();
        List<String> gaps = new ArrayList<>();
        for (String reqSkill : jobSkills) {
            if (candCorpus.contains(reqSkill.toLowerCase(Locale.ROOT))) {
                overlap.add(reqSkill);
            } else {
                gaps.add(reqSkill);
            }
        }

        int skillScore = (int) Math.round((overlap.size() * 75.0) / Math.max(1, jobSkills.size()));
        int expYears = ext.getExperienceYears() != null ? ext.getExperienceYears() : 0;
        int expScore = Math.min(25, expYears * 5);
        int score = Math.min(100, Math.max(5, skillScore + expScore));
        boolean mandatoryMet = !overlap.isEmpty() && score >= 45;

        String label = ext.getFullName() != null && !ext.getFullName().isBlank()
                ? ext.getFullName() : resumeJob.getFileName();
        String missingInfo = ext.getMissingFields() != null && !ext.getMissingFields().isBlank()
                ? ext.getMissingFields() : "None flagged";

        String deterministicExplanation = String.format(
                "Decision-Support Match %d%% for '%s': Matched %d/%d role skills (%s). Missing/unverified skills: %s. Reported experience: %d yrs. Human review required before advancing.",
                score, job.getTitle(), overlap.size(), jobSkills.size(),
                overlap.isEmpty() ? "None" : String.join(", ", overlap),
                gaps.isEmpty() ? "None" : String.join(", ", gaps),
                expYears
        );

        AiOrchestrationService.OrchestrationResult ai = orchestration.executeTask(
                org.getId(), actor.getId(), actor.getEmail(), "CANDIDATE_MATCH", "MATCH_EXPLAIN",
                "Job: " + job.getTitle() + " skills=" + jobSkills + " | Candidate skills=" + overlap + " gaps=" + gaps,
                deterministicExplanation);

        CandidateJobMatch match = new CandidateJobMatch();
        match.setOrganizationId(org.getId());
        match.setJobId(job.getId());
        match.setCandidateUserId(resumeJob.getCandidateUserId());
        match.setParseJobId(resumeJob.getId());
        match.setCandidateLabel(label);
        match.setMatchScore(score);
        match.setSkillsOverlap(String.join(", ", overlap));
        match.setSkillsGap(String.join(", ", gaps));
        match.setMissingInformation(missingInfo);
        match.setRelevantExperienceSummary(notNull(ext.getWorkExperience()));
        match.setExplanation(ai.output());
        match.setMandatoryMet(mandatoryMet);
        match.setHumanReviewStatus("PENDING_REVIEW");
        match = matchRepo.save(match);

        List<MatchEvidenceDto> evidenceDtos = new ArrayList<>();
        for (String skill : jobSkills) {
            boolean present = overlap.contains(skill);
            MatchEvidence ev = new MatchEvidence();
            ev.setMatchId(match.getId());
            ev.setSignalType("SKILL_REQUIREMENT");
            ev.setSignalName(skill);
            ev.setMatched(present);
            ev.setEvidenceText(present
                    ? "Verified skill mention '" + skill + "' found in parsed resume extraction #" + resumeJob.getId()
                    : "No verified evidence of '" + skill + "' in parsed resume; verify during interview.");
            ev.setWeight(present ? 10 : 5);
            evidenceRepo.save(ev);
            evidenceDtos.add(new MatchEvidenceDto(ev.getSignalType(), ev.getSignalName(), ev.isMatched(), ev.getEvidenceText(), ev.getWeight()));
        }

        tenantAccess.recordAudit(org, actor.getEmail(), "AI_CANDIDATE_MATCHED", "MATCH", String.valueOf(match.getId()));
        return toDto(match, job.getTitle(), evidenceDtos);
    }

    private String notNull(String v) { return v != null ? v : ""; }

    private MatchDto toDto(CandidateJobMatch m, String jobTitle, List<MatchEvidenceDto> evidences) {
        return new MatchDto(
                m.getId(), m.getOrganizationId(), m.getJobId(), jobTitle, m.getCandidateUserId(),
                m.getParseJobId(), m.getCandidateLabel(), m.getMatchScore(), m.getSkillsOverlap(),
                m.getSkillsGap(), m.getMissingInformation(), m.getRelevantExperienceSummary(),
                m.getExplanation(), m.isMandatoryMet(), m.getHumanReviewStatus(),
                m.getReviewedByEmail(), m.getReviewedAt(), evidences, m.getUpdatedAt()
        );
    }
}
