package com.hireflow.crm.service;

import com.hireflow.common.exception.ApiException;
import com.hireflow.crm.entity.CandidateActivity;
import com.hireflow.crm.entity.CandidateCommunicationPreference;
import com.hireflow.crm.entity.CandidateCrmProfile;
import com.hireflow.crm.entity.CandidateEngagementEvent;
import com.hireflow.crm.entity.CrmAuditEvent;
import com.hireflow.crm.repository.CandidateActivityRepository;
import com.hireflow.crm.repository.CandidateCrmProfileRepository;
import com.hireflow.crm.repository.CandidateEngagementEventRepository;
import com.hireflow.crm.repository.CrmAuditEventRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Shared CRM security hygiene, deduplication normalization, protected-attribute blocker,
 * audit logger, and transparent relationship-engagement scorer (explicitly separate from hire quality).
 */
@Service
public class CrmAuditAndScoringHelper {

    private static final Pattern UNSAFE_SCRIPT = Pattern.compile(
            "(?i)(<script|javascript:|onerror=|onload=|\\$\\{)", Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> PROTECTED_ATTRIBUTE_TERMS = Set.of(
            "race", "religion", "gender", "sex", "ethnicity", "caste", "marital status",
            "pregnancy", "disability", "political affiliation", "sexual orientation", "national origin", "age >", "age <"
    );

    private final CrmAuditEventRepository auditRepo;
    private final CandidateActivityRepository activityRepo;
    private final CandidateEngagementEventRepository engagementRepo;
    private final CandidateCrmProfileRepository profileRepo;

    public CrmAuditAndScoringHelper(
            CrmAuditEventRepository auditRepo,
            CandidateActivityRepository activityRepo,
            CandidateEngagementEventRepository engagementRepo,
            CandidateCrmProfileRepository profileRepo) {
        this.auditRepo = auditRepo;
        this.activityRepo = activityRepo;
        this.engagementRepo = engagementRepo;
        this.profileRepo = profileRepo;
    }

    @Transactional
    public void recordAudit(
            Long orgId, String actorEmail, String category, String eventType,
            String resourceType, String resourceId, String severity, String details) {
        CrmAuditEvent ev = new CrmAuditEvent();
        ev.setOrganizationId(orgId);
        ev.setActorEmail(actorEmail != null ? actorEmail : "system@hireflow.local");
        ev.setCategory(category);
        ev.setEventType(eventType);
        ev.setResourceType(resourceType);
        ev.setResourceId(resourceId);
        ev.setSeverity(severity != null ? severity : "INFO");
        ev.setDetails(details != null ? details : "");
        auditRepo.save(ev);
    }

    public String normalizeEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A valid candidate email address is required");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        String digits = phone.replaceAll("[^0-9+]", "");
        return digits.length() >= 7 ? digits : null;
    }

    public void assertSafeInput(String label, String text) {
        if (text != null && UNSAFE_SCRIPT.matcher(text).find()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Disallowed script markup in " + label);
        }
    }

    public void rejectProtectedAttributes(Long orgId, String actorEmail, String text) {
        if (text == null || text.isBlank()) return;
        String lower = text.toLowerCase(Locale.ROOT);
        for (String term : PROTECTED_ATTRIBUTE_TERMS) {
            if (lower.contains(term)) {
                recordAudit(orgId, actorEmail, "SECURITY", "PROTECTED_ATTRIBUTE_SEARCH_BLOCKED", "AI_REDISCOVERY", null,
                        "WARN", "Blocked search or matching criterion referencing protected attribute: " + term);
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Protected characteristics ('" + term + "') cannot be used as matching or ranking criteria");
            }
        }
    }

    public String escapeHtml(String raw) {
        if (raw == null) return "";
        return raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    /**
     * Recomputes transparent engagement indicators (never used as hiring quality score;
     * does not penalize candidates who opted out of outreach).
     */
    @Transactional
    public void recomputeEngagementIndicator(CandidateCrmProfile profile, CandidateCommunicationPreference pref) {
        if (pref != null && pref.isDoNotContact()) {
            profile.setEngagementSummary("Communication paused per candidate opt-out/Do-Not-Contact preference (no inactivity penalty).");
            profileRepo.save(profile);
            return;
        }
        List<CandidateActivity> acts = activityRepo.findByOrganizationIdAndCandidateProfileIdOrderByOccurredAtDesc(
                profile.getOrganizationId(), profile.getId());
        List<CandidateEngagementEvent> events = engagementRepo.findByOrganizationIdAndCandidateProfileIdOrderByOccurredAtDesc(
                profile.getOrganizationId(), profile.getId());

        int score = 10;
        List<String> factors = new ArrayList<>();

        long recentEvents = events.stream()
                .filter(e -> e.getOccurredAt() != null && e.getOccurredAt().isAfter(Instant.now().minus(30, ChronoUnit.DAYS)))
                .count();
        if (recentEvents > 0) {
            int pts = (int) Math.min(30, recentEvents * 10);
            score += pts;
            factors.add("+" + pts + " recent communications (" + recentEvents + ")");
        }

        long responses = events.stream().filter(e -> "INBOUND".equalsIgnoreCase(e.getDirection())).count();
        if (responses > 0) {
            int pts = (int) Math.min(25, responses * 15);
            score += pts;
            factors.add("+" + pts + " candidate responses (" + responses + ")");
        }

        long followUps = acts.stream().filter(a -> "FOLLOW_UP".equalsIgnoreCase(a.getActivityType())).count();
        if (followUps > 0) {
            int pts = (int) Math.min(15, followUps * 5);
            score += pts;
            factors.add("+" + pts + " follow-up activities (" + followUps + ")");
        }

        if ("HIGH".equalsIgnoreCase(profile.getInterestLevel())) {
            score += 20;
            factors.add("+20 candidate expressed high interest");
        } else if ("WARM".equalsIgnoreCase(profile.getInterestLevel())) {
            score += 10;
            factors.add("+10 candidate interest warm");
        }

        score = Math.min(100, score);
        profile.setEngagementScore(score);
        profile.setEngagementSummary("Engagement indicator only (not suitability): "
                + (factors.isEmpty() ? "Baseline profile created" : String.join(", ", factors)));
        profileRepo.save(profile);
    }
}
