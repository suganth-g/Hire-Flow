package com.hireflow.ai.service;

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

import java.util.*;
import java.util.regex.Pattern;

@Service
public class JobIntelligenceService {

    private static final Set<String> RECRUITER_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    private static final Map<String, String> BIAS_SUGGESTIONS = Map.ofEntries(
            Map.entry("rockstar", "Replace 'rockstar' with 'high-performing engineer' or measurable technical deliverables."),
            Map.entry("ninja", "Replace 'ninja' with 'specialist' or clear problem-solving expectations."),
            Map.entry("guru", "Replace 'guru' with 'subject-matter expert'."),
            Map.entry("young", "Avoid age-related phrasing ('young'); focus on relevant engineering competencies."),
            Map.entry("energetic", "Avoid 'energetic' which can signal age bias; use 'collaborative' or 'proactive'."),
            Map.entry("digital native", "Remove 'digital native'; specify exact tools and collaboration workflows."),
            Map.entry("manpower", "Replace 'manpower' with 'team capacity' or 'engineering bandwidth'."),
            Map.entry("native english", "Replace 'native English speaker' with 'strong written and verbal business communication skills'."),
            Map.entry("he must", "Use gender-neutral pronouns ('they' or 'the candidate')."),
            Map.entry("she must", "Use gender-neutral pronouns ('they' or 'the candidate').")
    );

    public record BiasFlag(String term, String suggestion) {}

    public record GenerateJdRequest(
            Long organizationId,
            String title,
            String department,
            String location,
            String experienceLevel,
            String requiredSkills,
            String optionalSkills,
            String existingDescription
    ) {}

    public record JdIntelligenceDto(
            Long executionId,
            String title,
            String department,
            String location,
            String suggestedDescription,
            List<String> extractedRequiredSkills,
            List<String> extractedOptionalSkills,
            List<String> responsibilities,
            List<BiasFlag> biasWarnings,
            List<String> ambiguityWarnings,
            String modelUsed,
            boolean fallbackUsed
    ) {}

    public record ApproveJdRequest(
            Long organizationId,
            Long jobId,
            String title,
            String department,
            String location,
            String employmentType,
            String description,
            Integer vacancies
    ) {}

    private final AiOrchestrationService orchestration;
    private final TenantAccessService tenantAccess;
    private final JobPostingRepository jobRepo;

    public JobIntelligenceService(
            AiOrchestrationService orchestration,
            TenantAccessService tenantAccess,
            JobPostingRepository jobRepo) {
        this.orchestration = orchestration;
        this.tenantAccess = tenantAccess;
        this.jobRepo = jobRepo;
    }

    @Transactional
    public JdIntelligenceDto generateAndAnalyze(String actorEmail, GenerateJdRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        if (req.title() == null || req.title().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Job title is required for JD intelligence");
        }

        List<String> required = splitSkills(req.requiredSkills());
        List<String> optional = splitSkills(req.optionalSkills());
        if (required.isEmpty()) {
            required = List.of("Java", "Spring Boot", "PostgreSQL", "System Design");
        }

        String dept = notBlank(req.department(), "Engineering");
        String loc = notBlank(req.location(), "Remote / Hybrid");
        String level = notBlank(req.experienceLevel(), "Mid-Senior");

        String baseDraft = notBlank(req.existingDescription(),
                buildStructuredDraft(req.title(), dept, loc, level, required, optional));

        AiOrchestrationService.OrchestrationResult ai = orchestration.executeTask(
                org.getId(), actor.getId(), actorEmail, "JD_INTELLIGENCE", "JD_INTELLIGENCE",
                "Title: " + req.title() + " | Dept: " + dept + " | Skills: " + String.join(", ", required) + " | Draft: " + baseDraft,
                baseDraft);

        String finalDescription = ai.output();
        List<BiasFlag> biasFlags = detectBias(finalDescription + " " + (req.existingDescription() != null ? req.existingDescription() : ""));
        List<String> ambiguityWarnings = detectAmbiguity(finalDescription, required);

        List<String> responsibilities = List.of(
                "Design, build, and maintain reliable production services for " + dept + ".",
                "Collaborate with cross-functional engineers, product leads, and reviewers on architecture and code quality.",
                "Write automated unit, integration, and security tests prior to release.",
                "Participate in structured technical peer reviews and continuous improvement."
        );

        tenantAccess.recordAudit(org, actorEmail, "AI_JD_ANALYZED", "JOB_DESCRIPTION", req.title());

        return new JdIntelligenceDto(
                ai.executionId(), req.title(), dept, loc, finalDescription,
                required, optional, responsibilities, biasFlags, ambiguityWarnings,
                ai.modelUsed(), ai.fallbackUsed()
        );
    }

    @Transactional
    public JobPosting approveAndSaveJob(String actorEmail, ApproveJdRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        if (req.title() == null || req.title().isBlank() || req.description() == null || req.description().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Title and reviewed description are required");
        }

        JobPosting job;
        if (req.jobId() != null) {
            job = jobRepo.findById(req.jobId()).orElseThrow(() -> new ResourceNotFoundException("Job posting not found"));
            if (!Objects.equals(job.getOrganization().getId(), org.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Job does not belong to your organization");
            }
        } else {
            job = new JobPosting();
            job.setOrganization(org);
            job.setCreatedBy(actor);
        }
        job.setTitle(req.title().trim());
        job.setDepartment(notBlank(req.department(), "Engineering"));
        job.setLocation(notBlank(req.location(), "Remote"));
        job.setEmploymentType(notBlank(req.employmentType(), "FULL_TIME"));
        job.setDescription(req.description().trim());
        job.setStatus("PUBLISHED");
        job.setVacancies(req.vacancies() != null ? Math.max(1, req.vacancies()) : 1);
        job = jobRepo.save(job);

        orchestration.recordApproval(org.getId(), null, "JOB_POSTING", String.valueOf(job.getId()), true, actorEmail, "Human recruiter approved JD");
        tenantAccess.recordAudit(org, actorEmail, "AI_JD_APPROVED_PUBLISHED", "JOB", String.valueOf(job.getId()));
        return job;
    }

    private List<BiasFlag> detectBias(String text) {
        List<BiasFlag> flags = new ArrayList<>();
        for (Map.Entry<String, String> entry : BIAS_SUGGESTIONS.entrySet()) {
            Pattern p = Pattern.compile("\\b" + Pattern.quote(entry.getKey()) + "\\b", Pattern.CASE_INSENSITIVE);
            if (p.matcher(text).find()) {
                flags.add(new BiasFlag(entry.getKey(), entry.getValue()));
            }
        }
        return flags;
    }

    private List<String> detectAmbiguity(String text, List<String> required) {
        List<String> warnings = new ArrayList<>();
        if (required.size() > 10) {
            warnings.add("Overloaded skill list (" + required.size() + " required skills) may discourage qualified candidates; split into Core vs. Nice-to-Have.");
        }
        if (text.length() < 120) {
            warnings.add("Description is very brief (<120 chars); clarify measurable responsibilities and evaluation criteria.");
        }
        if (text.toLowerCase(Locale.ROOT).contains("fast-paced") && !text.toLowerCase(Locale.ROOT).contains("team")) {
            warnings.add("'Fast-paced' is vague without describing team cadence or sprint structure.");
        }
        return warnings;
    }

    private String buildStructuredDraft(String title, String dept, String loc, String level, List<String> required, List<String> optional) {
        return "Role Summary:\n" +
                "We are seeking a " + level + " " + title + " to join our " + dept + " team (" + loc + ").\n\n" +
                "Core Responsibilities:\n" +
                "- Architect and deliver maintainable software services with clear reliability and security standards.\n" +
                "- Collaborate through documented design discussions, code reviews, and automated verification.\n\n" +
                "Required Qualifications:\n" +
                "- Demonstrated hands-on proficiency in: " + String.join(", ", required) + ".\n" +
                (optional.isEmpty() ? "" : "\nPreferred Qualifications:\n- Experience with: " + String.join(", ", optional) + ".\n") +
                "\nEqual Opportunity Statement:\n" +
                "Hiring decisions are based strictly on role-relevant skills, problem-solving, and demonstrated experience.";
    }

    private List<String> splitSkills(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private String notBlank(String v, String fallback) {
        return v != null && !v.isBlank() ? v.trim() : fallback;
    }
}
