package com.hireflow.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.ai.entity.CandidateSkill;
import com.hireflow.ai.entity.ResumeExtraction;
import com.hireflow.ai.entity.ResumeParseJob;
import com.hireflow.ai.repository.CandidateSkillRepository;
import com.hireflow.ai.repository.ResumeExtractionRepository;
import com.hireflow.ai.repository.ResumeParseJobRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ResumeIntelligenceService {

    private static final long MAX_RESUME_BYTES = 5L * 1024 * 1024;
    private static final Set<String> RECRUITER_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER", "TECHNICAL_EVALUATOR", "ADMIN");
    private static final List<String> KNOWN_TECH_SKILLS = List.of(
            "Java", "Spring Boot", "React", "TypeScript", "JavaScript", "PostgreSQL", "Python",
            "Docker", "Kubernetes", "AWS", "Redis", "GraphQL", "Node.js", "Go", "C++", "SQL",
            "Tailwind", "Microservices", "REST", "Git", "CI/CD", "Linux", "WebRTC"
    );
    private static final List<String> KNOWN_SOFT_SKILLS = List.of(
            "Communication", "Leadership", "Problem Solving", "Collaboration", "Mentoring", "Agile", "Ownership"
    );

    public record ResumeParseDto(
            Long jobId,
            Long organizationId,
            Long candidateUserId,
            String fileName,
            long fileSizeBytes,
            int version,
            Long duplicateOfJobId,
            String status,
            String fullName,
            String email,
            String phone,
            String location,
            String summary,
            String technicalSkills,
            String softSkills,
            Integer experienceYears,
            String workExperience,
            String education,
            String certifications,
            String projects,
            String languages,
            String achievements,
            String missingFields,
            double confidenceScore,
            boolean recruiterCorrected,
            String correctedByEmail,
            String modelUsed,
            boolean fallbackUsed,
            Instant createdAt
    ) {}

    public record CorrectionRequest(
            String fullName,
            String email,
            String phone,
            String location,
            String summary,
            String technicalSkills,
            String softSkills,
            Integer experienceYears,
            String workExperience,
            String education,
            String certifications
    ) {}

    private final ResumeParseJobRepository jobRepo;
    private final ResumeExtractionRepository extractionRepo;
    private final CandidateSkillRepository skillRepo;
    private final TenantAccessService tenantAccess;
    private final AiOrchestrationService orchestration;
    private final ObjectMapper objectMapper;
    private final Path resumeStorageRoot;

    public ResumeIntelligenceService(
            ResumeParseJobRepository jobRepo,
            ResumeExtractionRepository extractionRepo,
            CandidateSkillRepository skillRepo,
            TenantAccessService tenantAccess,
            AiOrchestrationService orchestration,
            ObjectMapper objectMapper,
            @Value("${app.storage.resume-dir:uploads/resumes}") String resumeDir) {
        this.jobRepo = jobRepo;
        this.extractionRepo = extractionRepo;
        this.skillRepo = skillRepo;
        this.tenantAccess = tenantAccess;
        this.orchestration = orchestration;
        this.objectMapper = objectMapper;
        this.resumeStorageRoot = Path.of(resumeDir).toAbsolutePath().normalize();
    }

    @Transactional
    public ResumeParseDto uploadAndParse(String actorEmail, Long orgId, Long candidateUserId, MultipartFile file) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        enforceOrgWriteOrSelf(actor, org.getId(), candidateUserId);

        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume file is required");
        }
        if (file.getSize() > MAX_RESUME_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume exceeds maximum allowed size of 5 MB");
        }

        String safeName = sanitizeFilename(file.getOriginalFilename());
        String lower = safeName.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".pdf") && !lower.endsWith(".docx")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PDF and DOCX resume files are supported");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read uploaded resume bytes");
        }

        String extractedText = lower.endsWith(".pdf") ? extractPdfText(bytes) : extractDocxText(bytes);
        if (extractedText.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume contains no extractable readable text");
        }

        String storageName = UUID.randomUUID() + "_" + safeName;
        storePrivateFile(org.getId(), storageName, bytes);

        return persistParsedResume(actor, org, candidateUserId, safeName, storageName, file.getContentType(), bytes, extractedText);
    }

    @Transactional
    public ResumeParseDto parseRawText(String actorEmail, Long orgId, Long candidateUserId, String fileName, String rawText) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        enforceOrgWriteOrSelf(actor, org.getId(), candidateUserId);

        if (rawText == null || rawText.trim().length() < 20) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume text must contain at least 20 characters");
        }
        String safeName = sanitizeFilename(fileName != null && !fileName.isBlank() ? fileName : "candidate-resume.txt");
        byte[] bytes = rawText.getBytes(StandardCharsets.UTF_8);
        String storageName = UUID.randomUUID() + "_" + safeName;
        return persistParsedResume(actor, org, candidateUserId, safeName, storageName, "text/plain", bytes, rawText);
    }

    @Transactional(readOnly = true)
    public List<ResumeParseDto> listResumes(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        boolean privileged = hasOrgPrivilege(actor, org.getId());
        if (!privileged) {
            tenantAccess.requireMember(actor, org.getId());
        } else {
            tenantAccess.requireMemberOrAuditedAdmin(actor, org.getId(), "List organization resumes");
        }

        List<ResumeParseJob> jobs = jobRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        List<ResumeParseDto> out = new ArrayList<>();
        for (ResumeParseJob job : jobs) {
            if (!privileged && !Objects.equals(job.getUploadedBy(), actor.getId()) && !Objects.equals(job.getCandidateUserId(), actor.getId())) {
                continue;
            }
            extractionRepo.findByParseJobId(job.getId()).ifPresent(ext -> out.add(toDto(job, ext, "COMPLETED", false)));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public ResumeParseDto getResume(String actorEmail, Long jobId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMemberOrAuditedAdmin(actor, org.getId(), "Read resume extraction");

        ResumeParseJob job = jobRepo.findByIdAndOrganizationId(jobId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume parse job not found in this organization"));
        ResumeExtraction ext = extractionRepo.findByParseJobIdAndOrganizationId(jobId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume extraction not found"));
        return toDto(job, ext, job.getStatus(), false);
    }

    @Transactional
    public ResumeParseDto correctExtraction(String actorEmail, Long jobId, Long orgId, CorrectionRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), RECRUITER_ROLES);

        ResumeParseJob job = jobRepo.findByIdAndOrganizationId(jobId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume parse job not found in this organization"));
        ResumeExtraction ext = extractionRepo.findByParseJobIdAndOrganizationId(jobId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume extraction not found"));

        if (req.fullName() != null) ext.setFullName(req.fullName().trim());
        if (req.email() != null) ext.setEmail(req.email().trim());
        if (req.phone() != null) ext.setPhone(req.phone().trim());
        if (req.location() != null) ext.setLocation(req.location().trim());
        if (req.summary() != null) ext.setSummary(req.summary().trim());
        if (req.technicalSkills() != null) ext.setTechnicalSkills(req.technicalSkills().trim());
        if (req.softSkills() != null) ext.setSoftSkills(req.softSkills().trim());
        if (req.experienceYears() != null) ext.setExperienceYears(Math.max(0, req.experienceYears()));
        if (req.workExperience() != null) ext.setWorkExperience(req.workExperience().trim());
        if (req.education() != null) ext.setEducation(req.education().trim());
        if (req.certifications() != null) ext.setCertifications(req.certifications().trim());
        ext.setMissingFields(computeMissingFields(ext));
        ext.setRecruiterCorrected(true);
        ext.setCorrectedByEmail(actorEmail);
        ext = extractionRepo.save(ext);

        syncSkills(org.getId(), job.getCandidateUserId(), job.getId(), ext.getTechnicalSkills(), ext.getSoftSkills());
        tenantAccess.recordAudit(org, actorEmail, "RESUME_EXTRACTION_CORRECTED", "RESUME", String.valueOf(jobId));
        orchestration.recordApproval(org.getId(), null, "RESUME_EXTRACTION", String.valueOf(jobId), true, actorEmail, "Manual recruiter verification");

        return toDto(job, ext, "MANUAL_VERIFIED", false);
    }

    private ResumeParseDto persistParsedResume(
            User actor, Organization org, Long candidateUserId, String safeName,
            String storageName, String contentType, byte[] bytes, String extractedText) {

        String sha256 = sha256Hex(bytes);
        Optional<ResumeParseJob> existingSameHash = jobRepo.findFirstByOrganizationIdAndSha256HashOrderByCreatedAtAsc(org.getId(), sha256);
        int nextVersion = jobRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .filter(j -> Objects.equals(j.getFileName(), safeName))
                .mapToInt(ResumeParseJob::getVersion).max().orElse(0) + 1;

        ResumeParseJob job = new ResumeParseJob();
        job.setOrganizationId(org.getId());
        job.setUploadedBy(actor.getId());
        job.setCandidateUserId(candidateUserId);
        job.setFileName(safeName);
        job.setStorageName(storageName);
        job.setContentType(contentType);
        job.setFileSizeBytes(bytes.length);
        job.setSha256Hash(sha256);
        job.setVersion(nextVersion);
        job.setDuplicateOfJobId(existingSameHash.map(ResumeParseJob::getId).orElse(null));
        job.setStatus("COMPLETED");
        job = jobRepo.save(job);

        ResumeExtraction ext = buildDeterministicExtraction(job.getId(), org.getId(), extractedText);
        AiOrchestrationService.OrchestrationResult aiRes = orchestration.executeTask(
                org.getId(), actor.getId(), actor.getEmail(), "RESUME_PARSE", "RESUME_EXTRACT",
                extractedText, ext.getStructuredJson());
        if (!aiRes.fallbackUsed() && aiRes.output() != null && aiRes.output().trim().startsWith("{")) {
            ext.setStructuredJson(aiRes.output());
        }
        ext = extractionRepo.save(ext);

        syncSkills(org.getId(), candidateUserId, job.getId(), ext.getTechnicalSkills(), ext.getSoftSkills());
        tenantAccess.recordAudit(org, actor.getEmail(), "RESUME_PARSED", "RESUME", String.valueOf(job.getId()));
        return toDto(job, ext, aiRes.modelUsed(), aiRes.fallbackUsed());
    }

    private ResumeExtraction buildDeterministicExtraction(Long jobId, Long orgId, String text) {
        String normalized = text.replace("\r\n", "\n").trim();
        String[] lines = normalized.split("\n");
        String guessedName = Arrays.stream(lines).map(String::trim).filter(l -> !l.isEmpty() && l.length() < 60 && !l.contains("@")).findFirst().orElse("");

        String email = extractFirst(Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"), normalized);
        String phone = extractFirst(Pattern.compile("(\\+?\\d{1,3}[\\s-]?)?(\\(\\d{3}\\)|\\d{3})[\\s-]?\\d{3}[\\s-]?\\d{4}"), normalized);
        String location = extractSectionLine(normalized, "(?im)^location\\s*[:\\-]\\s*(.+)$");
        if (location.isBlank()) {
            location = containsAny(normalized, "Remote", "Bangalore", "Bengaluru", "San Francisco", "New York", "London", "Austin");
        }

        List<String> techFound = KNOWN_TECH_SKILLS.stream()
                .filter(s -> Pattern.compile("\\b" + Pattern.quote(s) + "\\b", Pattern.CASE_INSENSITIVE).matcher(normalized).find())
                .toList();
        List<String> softFound = KNOWN_SOFT_SKILLS.stream()
                .filter(s -> Pattern.compile("\\b" + Pattern.quote(s) + "\\b", Pattern.CASE_INSENSITIVE).matcher(normalized).find())
                .toList();

        int years = 0;
        Matcher ym = Pattern.compile("(\\d{1,2})\\+?\\s*(years|yrs)\\s*(of\\s+)?(experience)?", Pattern.CASE_INSENSITIVE).matcher(normalized);
        if (ym.find()) {
            years = Math.min(40, Integer.parseInt(ym.group(1)));
        }

        String education = extractSectionSnippet(normalized, "education", "B.Tech|B.E.|B.S.|M.S.|M.Tech|Bachelor|Master|University|Institute|Computer Science");
        String experience = extractSectionSnippet(normalized, "experience", "Engineer|Developer|Architect|Intern|Lead|Manager|20\\d{2}");
        String projects = extractSectionSnippet(normalized, "projects", "Built|Designed|Implemented|Platform|Application");
        String certs = extractSectionSnippet(normalized, "certifications", "AWS|Google|Azure|Kubernetes|Oracle|Certified");
        String summary = normalized.length() > 360 ? normalized.substring(0, 360) + "..." : normalized;

        ResumeExtraction ext = new ResumeExtraction();
        ext.setParseJobId(jobId);
        ext.setOrganizationId(orgId);
        ext.setFullName(guessedName);
        ext.setEmail(email);
        ext.setPhone(phone);
        ext.setLocation(location);
        ext.setSummary(summary);
        ext.setTechnicalSkills(String.join(", ", techFound));
        ext.setSoftSkills(String.join(", ", softFound));
        ext.setExperienceYears(years);
        ext.setWorkExperience(experience);
        ext.setEducation(education);
        ext.setCertifications(certs);
        ext.setProjects(projects);
        ext.setLanguages("English");
        ext.setAchievements(extractSectionSnippet(normalized, "achievements", "Award|Rank|Winner|Published|Patent"));
        ext.setMissingFields(computeMissingFields(ext));

        int populated = 0;
        if (!guessedName.isBlank()) populated++;
        if (!email.isBlank()) populated++;
        if (!techFound.isEmpty()) populated++;
        if (!experience.isBlank()) populated++;
        if (!education.isBlank()) populated++;
        ext.setConfidenceScore(Math.round((0.35 + (populated * 0.12)) * 100.0) / 100.0);
        ext.setRawExtractedText(normalized.length() > 25000 ? normalized.substring(0, 25000) : normalized);

        try {
            ext.setStructuredJson(objectMapper.writeValueAsString(Map.of(
                    "fullName", ext.getFullName(),
                    "email", ext.getEmail(),
                    "technicalSkills", techFound,
                    "experienceYears", years,
                    "education", ext.getEducation(),
                    "missingFields", ext.getMissingFields()
            )));
        } catch (Exception ex) {
            ext.setStructuredJson("{}");
        }
        return ext;
    }

    private String computeMissingFields(ResumeExtraction ext) {
        List<String> missing = new ArrayList<>();
        if (isBlank(ext.getFullName())) missing.add("fullName");
        if (isBlank(ext.getEmail())) missing.add("email");
        if (isBlank(ext.getPhone())) missing.add("phone");
        if (isBlank(ext.getLocation())) missing.add("location");
        if (isBlank(ext.getTechnicalSkills())) missing.add("technicalSkills");
        if (isBlank(ext.getWorkExperience())) missing.add("workExperience");
        if (isBlank(ext.getEducation())) missing.add("education");
        return String.join(", ", missing);
    }

    private void syncSkills(Long orgId, Long candidateUserId, Long jobId, String techSkills, String softSkills) {
        List<CandidateSkill> existing = skillRepo.findByParseJobId(jobId);
        if (!existing.isEmpty()) {
            skillRepo.deleteAll(existing);
        }
        saveSkillCsv(orgId, candidateUserId, jobId, techSkills, "TECHNICAL", 0.90);
        saveSkillCsv(orgId, candidateUserId, jobId, softSkills, "SOFT", 0.80);
    }

    private void saveSkillCsv(Long orgId, Long candidateUserId, Long jobId, String csv, String category, double confidence) {
        if (csv == null || csv.isBlank()) return;
        for (String raw : csv.split(",")) {
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                CandidateSkill s = new CandidateSkill();
                s.setOrganizationId(orgId);
                s.setCandidateUserId(candidateUserId);
                s.setParseJobId(jobId);
                s.setSkillName(trimmed);
                s.setCategory(category);
                s.setConfidence(confidence);
                s.setSourceType("RESUME");
                skillRepo.save(s);
            }
        }
    }

    private String extractPdfText(byte[] bytes) {
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F') {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid PDF file signature");
        }
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(doc);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Failed to parse PDF document: malformed or encrypted PDF");
        }
    }

    private String extractDocxText(byte[] bytes) {
        if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid DOCX file signature");
        }
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    return extractTextFromWordXml(zis);
                }
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "Malformed DOCX archive: missing word/document.xml");
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Failed to read DOCX document content");
        }
    }

    private String extractTextFromWordXml(InputStream xmlStream) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
        dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        dbf.setExpandEntityReferences(false);
        Document doc = dbf.newDocumentBuilder().parse(xmlStream);
        NodeList nodes = doc.getElementsByTagName("w:t");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < nodes.getLength(); i++) {
            String txt = nodes.item(i).getTextContent();
            if (txt != null && !txt.isBlank()) {
                sb.append(txt).append(" ");
            }
        }
        return sb.toString().trim();
    }

    private void storePrivateFile(Long orgId, String storageName, byte[] bytes) {
        try {
            Path orgDir = resumeStorageRoot.resolve("org-" + orgId).normalize();
            if (!orgDir.startsWith(resumeStorageRoot)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid storage path");
            }
            Files.createDirectories(orgDir);
            Path target = orgDir.resolve(storageName).normalize();
            if (!target.startsWith(orgDir)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Path traversal attempt rejected");
            }
            Files.write(target, bytes);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to persist uploaded resume");
        }
    }

    private String sanitizeFilename(String original) {
        if (original == null || original.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Filename is required");
        }
        if (original.contains("..") || original.contains("/") || original.contains("\\")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid filename: path traversal characters not allowed");
        }
        return original.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private void enforceOrgWriteOrSelf(User actor, Long orgId, Long candidateUserId) {
        if (hasOrgPrivilege(actor, orgId)) {
            tenantAccess.requireOrgRole(actor, orgId, RECRUITER_ROLES);
        } else {
            tenantAccess.requireMember(actor, orgId);
            if (candidateUserId != null && !Objects.equals(candidateUserId, actor.getId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Candidates may only upload their own resume");
            }
        }
    }

    private boolean hasOrgPrivilege(User actor, Long orgId) {
        if (tenantAccess.isPlatformAdmin(actor)) return true;
        return tenantAccess.getActiveMemberships(actor.getId()).stream()
                .anyMatch(m -> Objects.equals(m.getOrganization().getId(), orgId) && RECRUITER_ROLES.contains(m.getRole()));
    }

    private String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception ex) {
            return UUID.randomUUID().toString();
        }
    }

    private String extractFirst(Pattern p, String text) {
        Matcher m = p.matcher(text);
        return m.find() ? m.group().trim() : "";
    }

    private String extractSectionLine(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1).trim() : "";
    }

    private String extractSectionSnippet(String text, String keyword, String fallbackRegex) {
        String[] lines = text.split("\n");
        List<String> matched = new ArrayList<>();
        Pattern fp = Pattern.compile(fallbackRegex, Pattern.CASE_INSENSITIVE);
        for (String line : lines) {
            String t = line.trim();
            if (!t.isEmpty() && (t.toLowerCase(Locale.ROOT).contains(keyword) || fp.matcher(t).find())) {
                matched.add(t);
                if (matched.size() >= 4) break;
            }
        }
        return String.join(" | ", matched);
    }

    private String containsAny(String text, String... candidates) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String c : candidates) {
            if (lower.contains(c.toLowerCase(Locale.ROOT))) return c;
        }
        return "";
    }

    private boolean isBlank(String v) { return v == null || v.isBlank(); }

    private ResumeParseDto toDto(ResumeParseJob job, ResumeExtraction ext, String modelUsed, boolean fallbackUsed) {
        return new ResumeParseDto(
                job.getId(), job.getOrganizationId(), job.getCandidateUserId(), job.getFileName(),
                job.getFileSizeBytes(), job.getVersion(), job.getDuplicateOfJobId(), job.getStatus(),
                ext.getFullName(), ext.getEmail(), ext.getPhone(), ext.getLocation(), ext.getSummary(),
                ext.getTechnicalSkills(), ext.getSoftSkills(), ext.getExperienceYears(), ext.getWorkExperience(),
                ext.getEducation(), ext.getCertifications(), ext.getProjects(), ext.getLanguages(),
                ext.getAchievements(), ext.getMissingFields(), ext.getConfidenceScore(),
                ext.isRecruiterCorrected(), ext.getCorrectedByEmail(), modelUsed, fallbackUsed, job.getCreatedAt()
        );
    }
}
