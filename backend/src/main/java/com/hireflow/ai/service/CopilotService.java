package com.hireflow.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.ai.entity.CopilotConversation;
import com.hireflow.ai.repository.CopilotConversationRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class CopilotService {

    private static final Set<String> KNOWLEDGE_ADMIN_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    public record AddKnowledgeRequest(Long organizationId, String title, String category, String content, boolean approved) {}
    public record KnowledgeDocDto(Long id, Long organizationId, String title, String category, String content, boolean approved, Instant createdAt) {}

    public record AskCopilotRequest(Long organizationId, String message) {}
    public record CitationDto(String sourceType, String sourceId, String title, String excerpt) {}

    public record CopilotReplyDto(
            Long conversationId,
            Long organizationId,
            String userMessage,
            String assistantReply,
            List<CitationDto> citations,
            boolean promptInjectionBlocked,
            boolean requiresConfirmation,
            boolean confirmed,
            Instant createdAt
    ) {}

    private final CopilotConversationRepository convRepo;
    private final TenantAccessService tenantAccess;
    private final AiOrchestrationService orchestration;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public CopilotService(
            CopilotConversationRepository convRepo,
            TenantAccessService tenantAccess,
            AiOrchestrationService orchestration,
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper) {
        this.convRepo = convRepo;
        this.tenantAccess = tenantAccess;
        this.orchestration = orchestration;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public KnowledgeDocDto addKnowledgeDoc(String actorEmail, AddKnowledgeRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), KNOWLEDGE_ADMIN_ROLES);

        if (req.title() == null || req.title().isBlank() || req.content() == null || req.content().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Knowledge document title and content are required");
        }

        jdbcTemplate.update(
                "INSERT INTO ai_knowledge_documents (organization_id, title, category, content, approved, uploaded_by) VALUES (?, ?, ?, ?, ?, ?)",
                org.getId(), req.title().trim(),
                req.category() != null && !req.category().isBlank() ? req.category().trim() : "RECRUITMENT_POLICY",
                req.content().trim(), req.approved(), actor.getId());

        Map<String, Object> created = jdbcTemplate.queryForMap(
                "SELECT id, organization_id, title, category, content, approved, created_at FROM ai_knowledge_documents WHERE organization_id = ? ORDER BY id DESC LIMIT 1",
                org.getId());
        tenantAccess.recordAudit(org, actorEmail, "KNOWLEDGE_DOC_ADDED", "KNOWLEDGE_DOC", String.valueOf(created.get("id")));
        return toDocDto(created);
    }

    @Transactional(readOnly = true)
    public List<KnowledgeDocDto> listKnowledgeDocs(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMemberOrAuditedAdmin(actor, org.getId(), "List organization knowledge base");

        return jdbcTemplate.queryForList(
                "SELECT id, organization_id, title, category, content, approved, created_at FROM ai_knowledge_documents WHERE organization_id = ? ORDER BY id DESC",
                org.getId()).stream().map(this::toDocDto).toList();
    }

    @Transactional
    public CopilotReplyDto ask(String actorEmail, AskCopilotRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireMemberOrAuditedAdmin(actor, org.getId(), "Query recruitment AI copilot");

        if (req.message() == null || req.message().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Copilot message is required");
        }
        String msg = req.message().trim();

        if (orchestration.containsPromptInjection(msg)) {
            orchestration.logGovernance(org.getId(), actorEmail, "PROMPT_INJECTION_BLOCKED", "HIGH",
                    "Blocked Copilot prompt injection in organization #" + org.getId());
            CopilotConversation blocked = new CopilotConversation();
            blocked.setOrganizationId(org.getId());
            blocked.setUserId(actor.getId());
            blocked.setUserEmail(actorEmail);
            blocked.setUserMessage(msg);
            blocked.setAssistantReply("Request blocked by tenant-isolation & instruction-safety guard: AI Copilot only answers authorized organization questions.");
            blocked.setCitationsJson("[]");
            blocked.setPromptInjectionBlocked(true);
            blocked = convRepo.save(blocked);
            return toReplyDto(blocked, List.of());
        }

        boolean isRecruiter = hasRecruiterAccess(actor, org.getId());
        List<CitationDto> citations = retrieveTenantSources(org.getId(), msg, isRecruiter);
        boolean requiresConfirm = detectActionIntent(msg);

        StringBuilder groundedSummary = new StringBuilder();
        if (citations.isEmpty()) {
            groundedSummary.append("No matching approved organization documents or records were found for your query in organization #")
                    .append(org.getId()).append(". Try adding policy/rubric documents to Knowledge Base.");
        } else {
            groundedSummary.append("Based strictly on authorized records in organization #").append(org.getId()).append(":\n");
            for (CitationDto c : citations) {
                groundedSummary.append("- [").append(c.sourceType()).append(" #").append(c.sourceId()).append("] ")
                        .append(c.title()).append(": ").append(c.excerpt()).append("\n");
            }
        }
        if (requiresConfirm) {
            groundedSummary.append("\n[Human Confirmation Required] Action/communication requests never execute automatically. Confirm explicitly before sending or updating candidate states.");
        }

        AiOrchestrationService.OrchestrationResult ai = orchestration.executeTask(
                org.getId(), actor.getId(), actorEmail, "COPILOT_RAG", "COPILOT_RAG",
                "User query: " + msg + " | Sources count=" + citations.size(),
                groundedSummary.toString());

        CopilotConversation conv = new CopilotConversation();
        conv.setOrganizationId(org.getId());
        conv.setUserId(actor.getId());
        conv.setUserEmail(actorEmail);
        conv.setUserMessage(msg);
        conv.setAssistantReply(ai.output());
        conv.setRequiresConfirmation(requiresConfirm);
        conv.setConfirmed(!requiresConfirm);
        try {
            conv.setCitationsJson(objectMapper.writeValueAsString(citations));
        } catch (Exception ex) {
            conv.setCitationsJson("[]");
        }
        conv = convRepo.save(conv);
        return toReplyDto(conv, citations);
    }

    @Transactional
    public CopilotReplyDto confirmAction(String actorEmail, Long conversationId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        CopilotConversation conv = convRepo.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Copilot conversation not found"));
        if (!Objects.equals(conv.getOrganizationId(), org.getId()) || !Objects.equals(conv.getUserId(), actor.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You may only confirm your own Copilot prompts within your organization");
        }
        conv.setConfirmed(true);
        conv = convRepo.save(conv);
        orchestration.recordApproval(org.getId(), null, "COPILOT_ACTION", String.valueOf(conversationId),
                true, actorEmail, "Human user confirmed Copilot action prompt");
        return toReplyDto(conv, List.of());
    }

    @Transactional(readOnly = true)
    public List<CopilotReplyDto> history(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMemberOrAuditedAdmin(actor, org.getId(), "View Copilot history");

        return convRepo.findByOrganizationIdAndUserIdOrderByCreatedAtDesc(org.getId(), actor.getId()).stream()
                .limit(20)
                .map(c -> toReplyDto(c, parseCitations(c.getCitationsJson())))
                .toList();
    }

    private List<CitationDto> retrieveTenantSources(Long orgId, String query, boolean isRecruiter) {
        String lowerQ = query.toLowerCase(Locale.ROOT);
        List<String> terms = Arrays.stream(lowerQ.split("\\s+")).filter(t -> t.length() >= 3).toList();
        List<CitationDto> results = new ArrayList<>();

        List<Map<String, Object>> docs = jdbcTemplate.queryForList(
                "SELECT id, title, content FROM ai_knowledge_documents WHERE organization_id = ? AND approved = TRUE",
                orgId);
        for (Map<String, Object> d : docs) {
            String title = String.valueOf(d.get("title"));
            String content = String.valueOf(d.get("content"));
            String combined = (title + " " + content).toLowerCase(Locale.ROOT);
            if (terms.isEmpty() || terms.stream().anyMatch(combined::contains)) {
                results.add(new CitationDto("KNOWLEDGE_DOC", String.valueOf(d.get("id")), title,
                        content.length() > 160 ? content.substring(0, 160) + "..." : content));
            }
        }

        List<Map<String, Object>> jobs = jdbcTemplate.queryForList(
                "SELECT id, title, description FROM job_postings WHERE organization_id = ? AND status = 'PUBLISHED' ORDER BY id DESC LIMIT 10",
                orgId);
        for (Map<String, Object> j : jobs) {
            String title = String.valueOf(j.get("title"));
            String desc = String.valueOf(j.get("description"));
            String combined = (title + " " + desc).toLowerCase(Locale.ROOT);
            if (terms.isEmpty() || terms.stream().anyMatch(combined::contains)) {
                results.add(new CitationDto("JOB_POSTING", String.valueOf(j.get("id")), title,
                        desc.length() > 160 ? desc.substring(0, 160) + "..." : desc));
            }
        }

        if (isRecruiter) {
            List<Map<String, Object>> matches = jdbcTemplate.queryForList(
                    "SELECT id, candidate_label, match_score, explanation FROM candidate_job_matches WHERE organization_id = ? ORDER BY match_score DESC LIMIT 5",
                    orgId);
            for (Map<String, Object> m : matches) {
                String label = String.valueOf(m.get("candidate_label"));
                String exp = String.valueOf(m.get("explanation"));
                if (lowerQ.contains("match") || lowerQ.contains("candidate") || lowerQ.contains("score")
                        || terms.stream().anyMatch((label + " " + exp).toLowerCase(Locale.ROOT)::contains)) {
                    results.add(new CitationDto("CANDIDATE_MATCH", String.valueOf(m.get("id")),
                            label + " (" + m.get("match_score") + "%)",
                            exp.length() > 140 ? exp.substring(0, 140) + "..." : exp));
                }
            }
        }
        return results.stream().limit(6).toList();
    }

    private boolean detectActionIntent(String msg) {
        String l = msg.toLowerCase(Locale.ROOT);
        return l.contains("send email") || l.contains("reject candidate") || l.contains("invite")
                || l.contains("move to") || l.contains("schedule") || l.contains("trigger workflow");
    }

    private boolean hasRecruiterAccess(User user, Long orgId) {
        if (tenantAccess.isPlatformAdmin(user)) return true;
        return tenantAccess.getActiveMemberships(user.getId()).stream()
                .anyMatch(m -> Objects.equals(m.getOrganization().getId(), orgId) && KNOWLEDGE_ADMIN_ROLES.contains(m.getRole()));
    }

    private List<CitationDto> parseCitations(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return Arrays.asList(objectMapper.readValue(json, CitationDto[].class));
        } catch (Exception ex) {
            return List.of();
        }
    }

    private KnowledgeDocDto toDocDto(Map<String, Object> r) {
        Object ts = r.get("created_at");
        Instant created = ts instanceof java.sql.Timestamp t ? t.toInstant()
                : (ts instanceof java.time.OffsetDateTime odt ? odt.toInstant() : Instant.now());
        return new KnowledgeDocDto(
                ((Number) r.get("id")).longValue(),
                ((Number) r.get("organization_id")).longValue(),
                String.valueOf(r.get("title")),
                String.valueOf(r.get("category")),
                String.valueOf(r.get("content")),
                Boolean.TRUE.equals(r.get("approved")),
                created
        );
    }

    private CopilotReplyDto toReplyDto(CopilotConversation c, List<CitationDto> citations) {
        return new CopilotReplyDto(
                c.getId(), c.getOrganizationId(), c.getUserMessage(), c.getAssistantReply(),
                citations, c.isPromptInjectionBlocked(), c.isRequiresConfirmation(),
                c.isConfirmed(), c.getCreatedAt()
        );
    }
}
