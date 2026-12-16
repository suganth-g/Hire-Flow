package com.hireflow.billing.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.User;
import com.hireflow.billing.entity.*;
import com.hireflow.billing.repository.*;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class SubscriptionService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionService.class);

    public record PlanDto(
            Long id, String code, String name, String description,
            int monthlyPriceCents, int annualPriceCents, String currency,
            int maxUsers, int maxJobs, int maxCandidates, int maxInterviewsPerMonth,
            int maxAssessments, int maxAiCalls, int maxStorageMb,
            String features, int trialDays, boolean active
    ) {}

    public record UpdatePlanRequest(
            String description, Integer monthlyPriceCents, Integer annualPriceCents,
            Integer maxUsers, Integer maxJobs, Integer maxCandidates,
            Integer maxInterviewsPerMonth, Integer maxAssessments, Integer maxAiCalls,
            Integer maxStorageMb, String features, Boolean active
    ) {}

    public record SubscriptionDto(
            Long id, Long organizationId, String organizationName, String planCode, String planName,
            String status, String billingCycle, Instant trialEndsAt,
            Instant currentPeriodStart, Instant currentPeriodEnd, Instant gracePeriodEndsAt,
            boolean cancelAtPeriodEnd, int maxUsers, int maxJobs, int maxCandidates,
            int maxInterviewsPerMonth, int maxAssessments, int maxAiCalls, int maxStorageMb,
            boolean gatewayConfigured
    ) {}

    public record UsageSummaryDto(
            Long organizationId, String periodMonth, String planCode,
            int activeJobs, int maxJobs,
            int recruiterSeats, int maxUsers,
            int candidateRecords, int maxCandidates,
            int monthlyInterviews, int maxInterviewsPerMonth,
            int codingAssessments, int maxAssessments,
            int aiCalls, int maxAiCalls,
            int storageMb, int maxStorageMb
    ) {}

    public record CheckoutRequest(
            Long organizationId, String planCode, String billingCycle,
            String idempotencyKey, String successUrl, String cancelUrl
    ) {}

    public record CheckoutResultDto(
            Long transactionId, String planCode, String billingCycle, int amountCents,
            String currency, String status, boolean gatewayConfigured, boolean verified,
            String checkoutUrl, String message
    ) {}

    public record InvoiceDto(
            Long id, String invoiceNumber, Long organizationId, String planCode,
            int amountCents, String currency, String status,
            Instant periodStart, Instant periodEnd, Instant dueAt, Instant paidAt, String lineItems, Instant createdAt
    ) {}

    public record TransactionDto(
            Long id, Long organizationId, String planCode, int amountCents, String currency,
            String status, String provider, String providerPaymentId, String idempotencyKey,
            boolean verified, String failureReason, Instant createdAt
    ) {}

    public record WebhookProcessResult(boolean accepted, boolean duplicate, String eventType, String status) {}

    private final SubscriptionPlanRepository planRepository;
    private final OrganizationSubscriptionRepository subscriptionRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final UsageRecordRepository usageRepository;
    private final TenantAccessService tenantAccess;
    private final PaymentGateway paymentGateway;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final int defaultTrialDays;
    private final int gracePeriodDays;

    public SubscriptionService(
            SubscriptionPlanRepository planRepository,
            OrganizationSubscriptionRepository subscriptionRepository,
            PaymentTransactionRepository transactionRepository,
            InvoiceRepository invoiceRepository,
            UsageRecordRepository usageRepository,
            TenantAccessService tenantAccess,
            PaymentGateway paymentGateway,
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            @Value("${app.billing.trial-days:14}") int defaultTrialDays,
            @Value("${app.billing.grace-period-days:7}") int gracePeriodDays) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.transactionRepository = transactionRepository;
        this.invoiceRepository = invoiceRepository;
        this.usageRepository = usageRepository;
        this.tenantAccess = tenantAccess;
        this.paymentGateway = paymentGateway;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.defaultTrialDays = defaultTrialDays;
        this.gracePeriodDays = gracePeriodDays;
    }

    @Transactional(readOnly = true)
    public List<PlanDto> listPlans() {
        return planRepository.findByActiveTrueOrderByMonthlyPriceCentsAsc().stream()
                .map(this::toPlanDto)
                .toList();
    }

    @Transactional
    public PlanDto updatePlan(String adminEmail, String code, UpdatePlanRequest req) {
        SubscriptionPlan plan = planRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found: " + code));
        if (req.description() != null) plan.setDescription(req.description());
        if (req.monthlyPriceCents() != null) plan.setMonthlyPriceCents(req.monthlyPriceCents());
        if (req.annualPriceCents() != null) plan.setAnnualPriceCents(req.annualPriceCents());
        if (req.maxUsers() != null) plan.setMaxUsers(req.maxUsers());
        if (req.maxJobs() != null) plan.setMaxJobs(req.maxJobs());
        if (req.maxCandidates() != null) plan.setMaxCandidates(req.maxCandidates());
        if (req.maxInterviewsPerMonth() != null) plan.setMaxInterviewsPerMonth(req.maxInterviewsPerMonth());
        if (req.maxAssessments() != null) plan.setMaxAssessments(req.maxAssessments());
        if (req.maxAiCalls() != null) plan.setMaxAiCalls(req.maxAiCalls());
        if (req.maxStorageMb() != null) plan.setMaxStorageMb(req.maxStorageMb());
        if (req.features() != null) plan.setFeatures(req.features());
        if (req.active() != null) plan.setActive(req.active());
        plan = planRepository.save(plan);
        tenantAccess.recordAudit(null, adminEmail, "UPDATE_SUBSCRIPTION_PLAN", "SUBSCRIPTION_PLAN", plan.getCode());
        return toPlanDto(plan);
    }

    @Transactional
    public OrganizationSubscription ensureDefaultSubscription(Organization org) {
        return subscriptionRepository.findByOrganizationId(org.getId())
                .orElseGet(() -> {
                    SubscriptionPlan free = planRepository.findByCodeIgnoreCase("FREE")
                            .orElseThrow(() -> new ResourceNotFoundException("FREE plan not seeded"));
                    OrganizationSubscription sub = new OrganizationSubscription();
                    sub.setOrganization(org);
                    applyPlanLimits(sub, free);
                    sub.setStatus("ACTIVE");
                    sub.setBillingCycle("MONTHLY");
                    sub.setCurrentPeriodStart(Instant.now());
                    sub.setCurrentPeriodEnd(Instant.now().plus(30, ChronoUnit.DAYS));
                    return subscriptionRepository.save(sub);
                });
    }

    @Transactional(readOnly = true)
    public SubscriptionDto getCurrentSubscription(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireMemberOrAuditedAdmin(user, org.getId(), "View subscription details");
        OrganizationSubscription sub = subscriptionRepository.findByOrganizationId(org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not initialized for organization"));
        return toSubscriptionDto(sub);
    }

    @Transactional
    public SubscriptionDto startTrial(String email, Long requestedOrgId, String planCode) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireOrgRole(user, org.getId(), Set.of("ORG_ADMIN", "ADMIN"));

        SubscriptionPlan plan = planRepository.findByCodeIgnoreCase(planCode != null ? planCode : "PROFESSIONAL")
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found"));

        OrganizationSubscription sub = subscriptionRepository.findByOrganizationId(org.getId())
                .orElseGet(() -> {
                    OrganizationSubscription created = new OrganizationSubscription();
                    created.setOrganization(org);
                    return created;
                });

        if (sub.getTrialEndsAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Organization has already used its free trial period");
        }
        int days = plan.getTrialDays() > 0 ? plan.getTrialDays() : defaultTrialDays;
        Instant now = Instant.now();
        applyPlanLimits(sub, plan);
        sub.setStatus("TRIALING");
        sub.setBillingCycle("MONTHLY");
        sub.setTrialEndsAt(now.plus(days, ChronoUnit.DAYS));
        sub.setCurrentPeriodStart(now);
        sub.setCurrentPeriodEnd(now.plus(days, ChronoUnit.DAYS));
        sub.setCancelAtPeriodEnd(false);
        sub.setUpdatedAt(now);
        sub = subscriptionRepository.save(sub);

        tenantAccess.recordAudit(org, user.getEmail(), "START_TRIAL:" + plan.getCode(), "SUBSCRIPTION", String.valueOf(sub.getId()));
        return toSubscriptionDto(sub);
    }

    @Transactional
    public SubscriptionDto cancelSubscription(String email, Long requestedOrgId, boolean immediate) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireOrgRole(user, org.getId(), Set.of("ORG_ADMIN", "ADMIN"));

        OrganizationSubscription sub = subscriptionRepository.findByOrganizationId(org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        if (immediate || "TRIALING".equalsIgnoreCase(sub.getStatus()) || "FREE".equalsIgnoreCase(sub.getPlanCode())) {
            sub.setStatus("CANCELLED");
        } else {
            sub.setCancelAtPeriodEnd(true);
        }
        sub.setUpdatedAt(Instant.now());
        sub = subscriptionRepository.save(sub);
        tenantAccess.recordAudit(org, user.getEmail(), "CANCEL_SUBSCRIPTION", "SUBSCRIPTION", String.valueOf(sub.getId()));
        return toSubscriptionDto(sub);
    }

    @Transactional
    public CheckoutResultDto initiateCheckout(String email, CheckoutRequest req) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, req.organizationId());
        tenantAccess.requireOrgRole(user, org.getId(), Set.of("ORG_ADMIN", "ADMIN"));

        SubscriptionPlan plan = planRepository.findByCodeIgnoreCase(req.planCode())
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found: " + req.planCode()));
        if (!plan.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selected plan is currently inactive");
        }

        String cycle = "ANNUAL".equalsIgnoreCase(req.billingCycle()) ? "ANNUAL" : "MONTHLY";
        int amountCents = "ANNUAL".equals(cycle) ? plan.getAnnualPriceCents() : plan.getMonthlyPriceCents();
        String idempotencyKey = (req.idempotencyKey() != null && !req.idempotencyKey().isBlank())
                ? req.idempotencyKey().trim()
                : "chk-" + org.getId() + "-" + UUID.randomUUID();

        var existingTx = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existingTx.isPresent()) {
            PaymentTransaction tx = existingTx.get();
            return new CheckoutResultDto(
                    tx.getId(), tx.getPlanCode(), cycle, tx.getAmountCents(), tx.getCurrency(),
                    tx.getStatus(), paymentGateway.isConfigured(), tx.isVerified(), null,
                    "Returning existing idempotent transaction"
            );
        }

        OrganizationSubscription sub = ensureDefaultSubscription(org);

        // Switching to FREE tier requires no external payment
        if (amountCents == 0) {
            Instant now = Instant.now();
            applyPlanLimits(sub, plan);
            sub.setStatus("ACTIVE");
            sub.setBillingCycle(cycle);
            sub.setCancelAtPeriodEnd(false);
            sub.setGracePeriodEndsAt(null);
            sub.setCurrentPeriodStart(now);
            sub.setCurrentPeriodEnd(now.plus(30, ChronoUnit.DAYS));
            sub.setUpdatedAt(now);
            sub = subscriptionRepository.save(sub);

            PaymentTransaction tx = new PaymentTransaction();
            tx.setOrganization(org);
            tx.setSubscription(sub);
            tx.setPlanCode(plan.getCode());
            tx.setAmountCents(0);
            tx.setCurrency(plan.getCurrency());
            tx.setStatus("SUCCEEDED");
            tx.setProvider("INTERNAL_FREE");
            tx.setIdempotencyKey(idempotencyKey);
            tx.setVerified(true);
            tx = transactionRepository.save(tx);

            createInvoice(org, sub, tx, plan.getCode(), 0, plan.getCurrency(), "PAID", "Free Plan Activation");
            tenantAccess.recordAudit(org, user.getEmail(), "ACTIVATE_FREE_PLAN", "SUBSCRIPTION", String.valueOf(sub.getId()));

            return new CheckoutResultDto(
                    tx.getId(), plan.getCode(), cycle, 0, plan.getCurrency(),
                    "SUCCEEDED", paymentGateway.isConfigured(), true, null,
                    "Free plan activated."
            );
        }

        PaymentTransaction tx = new PaymentTransaction();
        tx.setOrganization(org);
        tx.setSubscription(sub);
        tx.setPlanCode(plan.getCode());
        tx.setAmountCents(amountCents);
        tx.setCurrency(plan.getCurrency());
        tx.setProvider(paymentGateway.getProviderName());
        tx.setIdempotencyKey(idempotencyKey);
        tx.setVerified(false);

        PaymentGateway.CheckoutSessionResponse gwRes = paymentGateway.createCheckoutSession(
                new PaymentGateway.CheckoutSessionRequest(
                        org.getId(), org.getName(), plan.getCode(), cycle,
                        amountCents, plan.getCurrency(), idempotencyKey,
                        req.successUrl(), req.cancelUrl()
                )
        );

        tx.setProviderPaymentId(gwRes.providerSessionId());
        tx.setStatus(gwRes.status());
        tx = transactionRepository.save(tx);
        tenantAccess.recordAudit(org, user.getEmail(), "INITIATE_CHECKOUT:" + plan.getCode(), "PAYMENT_TRANSACTION", String.valueOf(tx.getId()));

        return new CheckoutResultDto(
                tx.getId(), plan.getCode(), cycle, amountCents, plan.getCurrency(),
                gwRes.status(), gwRes.gatewayConfigured(), false, gwRes.checkoutUrl(), gwRes.message()
        );
    }

    @Transactional
    public WebhookProcessResult handleWebhook(String rawPayload, String signatureHeader) {
        if (!paymentGateway.isWebhookVerificationConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Webhook verification secret is not configured");
        }
        if (!paymentGateway.verifyWebhookSignature(rawPayload, signatureHeader)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid payment webhook signature");
        }

        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            String eventId = root.path("id").asText("");
            String eventType = root.path("type").asText("");
            if (eventId.isBlank() || eventType.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Malformed webhook payload");
            }

            // Idempotency / replay guard
            if (transactionRepository.findByWebhookEventId(eventId).isPresent()) {
                return new WebhookProcessResult(true, true, eventType, "ALREADY_PROCESSED");
            }

            JsonNode obj = root.path("data").path("object");
            String idempotencyKey = obj.path("metadata").path("idempotencyKey").asText("");
            String sessionId = obj.path("id").asText("");
            long orgId = obj.path("metadata").path("organizationId").asLong(0L);
            String planCode = obj.path("metadata").path("planCode").asText("");
            String billingCycle = obj.path("metadata").path("billingCycle").asText("MONTHLY");

            PaymentTransaction tx = !idempotencyKey.isBlank()
                    ? transactionRepository.findByIdempotencyKey(idempotencyKey).orElse(null)
                    : null;

            if (tx == null && orgId > 0) {
                Organization org = tenantAccess.requireOrganization(orgId);
                OrganizationSubscription sub = ensureDefaultSubscription(org);
                tx = new PaymentTransaction();
                tx.setOrganization(org);
                tx.setSubscription(sub);
                tx.setPlanCode(!planCode.isBlank() ? planCode : sub.getPlanCode());
                tx.setAmountCents(obj.path("amount_total").asInt(0));
                tx.setCurrency(obj.path("currency").asText("USD").toUpperCase());
                tx.setProvider(paymentGateway.getProviderName());
                tx.setProviderPaymentId(sessionId);
                tx.setIdempotencyKey("wh-" + eventId);
            }

            if (tx == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to match payment transaction for webhook event");
            }

            tx.setWebhookEventId(eventId);
            Instant now = Instant.now();

            if ("checkout.session.completed".equals(eventType) || "invoice.payment_succeeded".equals(eventType)) {
                final String resolvedPlanCode = tx.getPlanCode();
                SubscriptionPlan plan = planRepository.findByCodeIgnoreCase(resolvedPlanCode)
                        .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + resolvedPlanCode));
                OrganizationSubscription sub = tx.getSubscription() != null
                        ? tx.getSubscription()
                        : ensureDefaultSubscription(tx.getOrganization());

                applyPlanLimits(sub, plan);
                sub.setStatus("ACTIVE");
                sub.setBillingCycle(billingCycle);
                sub.setGracePeriodEndsAt(null);
                sub.setCancelAtPeriodEnd(false);
                sub.setCurrentPeriodStart(now);
                sub.setCurrentPeriodEnd(now.plus("ANNUAL".equalsIgnoreCase(billingCycle) ? 365 : 30, ChronoUnit.DAYS));
                sub.setUpdatedAt(now);
                subscriptionRepository.save(sub);

                tx.setStatus("SUCCEEDED");
                tx.setVerified(true);
                tx = transactionRepository.save(tx);

                createInvoice(tx.getOrganization(), sub, tx, plan.getCode(), tx.getAmountCents(), tx.getCurrency(), "PAID",
                        "Subscription payment verified via " + paymentGateway.getProviderName());
                tenantAccess.recordAudit(tx.getOrganization(), "billing-webhook", "PAYMENT_VERIFIED:" + plan.getCode(), "INVOICE", eventId);
                return new WebhookProcessResult(true, false, eventType, "SUBSCRIPTION_ACTIVATED");
            } else if ("invoice.payment_failed".equals(eventType)) {
                OrganizationSubscription sub = tx.getSubscription() != null
                        ? tx.getSubscription()
                        : ensureDefaultSubscription(tx.getOrganization());
                sub.setStatus("PAST_DUE");
                sub.setGracePeriodEndsAt(now.plus(gracePeriodDays, ChronoUnit.DAYS));
                sub.setUpdatedAt(now);
                subscriptionRepository.save(sub);

                tx.setStatus("FAILED");
                tx.setVerified(false);
                tx.setFailureReason(obj.path("failure_message").asText("Payment failed"));
                tx = transactionRepository.save(tx);

                createInvoice(tx.getOrganization(), sub, tx, tx.getPlanCode(), tx.getAmountCents(), tx.getCurrency(), "FAILED",
                        "Payment failed — grace period active until " + sub.getGracePeriodEndsAt());
                return new WebhookProcessResult(true, false, eventType, "PAST_DUE_GRACE_PERIOD");
            }

            tx.setStatus("IGNORED");
            transactionRepository.save(tx);
            return new WebhookProcessResult(true, false, eventType, "IGNORED");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid webhook payload: " + e.getMessage());
        }
    }

    @Transactional
    public UsageSummaryDto getUsage(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireMemberOrAuditedAdmin(user, org.getId(), "Inspect subscription usage");
        OrganizationSubscription sub = ensureDefaultSubscription(org);

        String periodMonth = YearMonth.now(ZoneOffset.UTC).toString();
        int jobs = queryInt("SELECT COUNT(*) FROM job_postings WHERE organization_id = ?", org.getId());
        int seats = queryInt("SELECT COUNT(*) FROM organization_memberships WHERE organization_id = ? AND status = 'ACTIVE'", org.getId());
        int candidates = queryInt(
                "SELECT COUNT(*) FROM candidate_applications ca JOIN job_postings jp ON ca.job_id = jp.id WHERE jp.organization_id = ?",
                org.getId()
        );
        int interviews = queryInt("SELECT COUNT(*) FROM interviews");
        int assessments = queryInt("SELECT COUNT(*) FROM assessments");
        int aiCalls = queryInt("SELECT COUNT(*) FROM ai_usage_logs");
        int storageMb = 0;

        UsageRecord rec = usageRepository.findByOrganizationIdAndPeriodMonth(org.getId(), periodMonth)
                .orElseGet(() -> {
                    UsageRecord created = new UsageRecord();
                    created.setOrganization(org);
                    created.setPeriodMonth(periodMonth);
                    return created;
                });
        rec.setActiveJobs(jobs);
        rec.setRecruiterSeats(seats);
        rec.setCandidateRecords(candidates);
        rec.setMonthlyInterviews(interviews);
        rec.setCodingAssessments(assessments);
        rec.setAiCalls(aiCalls);
        rec.setStorageMb(storageMb);
        rec.setUpdatedAt(Instant.now());
        usageRepository.save(rec);

        return new UsageSummaryDto(
                org.getId(), periodMonth, sub.getPlanCode() != null ? sub.getPlanCode() : sub.getPlanName(),
                jobs, sub.getMaxJobs(),
                seats, sub.getMaxUsers(),
                candidates, sub.getMaxCandidates(),
                interviews, sub.getMaxInterviewsPerMonth(),
                assessments, sub.getMaxAssessments(),
                aiCalls, sub.getMaxAiCalls(),
                storageMb, sub.getMaxStorageMb()
        );
    }

    @Transactional(readOnly = true)
    public List<InvoiceDto> listInvoices(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireMemberOrAuditedAdmin(user, org.getId(), "View billing invoices");
        return invoiceRepository.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(this::toInvoiceDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> listTransactions(String email, Long requestedOrgId) {
        User user = tenantAccess.getUser(email);
        Organization org = tenantAccess.resolveOrganization(user, requestedOrgId);
        tenantAccess.requireMemberOrAuditedAdmin(user, org.getId(), "View payment transactions");
        return transactionRepository.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(tx -> new TransactionDto(
                        tx.getId(), org.getId(), tx.getPlanCode(), tx.getAmountCents(), tx.getCurrency(),
                        tx.getStatus(), tx.getProvider(), tx.getProviderPaymentId(), tx.getIdempotencyKey(),
                        tx.isVerified(), tx.getFailureReason(), tx.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public void assertCanAddSeat(Long organizationId, int currentSeats) {
        OrganizationSubscription sub = subscriptionRepository.findByOrganizationId(organizationId).orElse(null);
        if (sub != null && currentSeats >= sub.getMaxUsers()) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "Recruiter seat limit (" + sub.getMaxUsers() + ") reached for current plan");
        }
    }

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void enforceExpiredTrialsAndGracePeriods() {
        try {
            Instant now = Instant.now();
            for (OrganizationSubscription sub : subscriptionRepository.findAll()) {
                if ("TRIALING".equalsIgnoreCase(sub.getStatus()) && sub.getTrialEndsAt() != null && sub.getTrialEndsAt().isBefore(now)) {
                    sub.setStatus("EXPIRED");
                    sub.setUpdatedAt(now);
                    subscriptionRepository.save(sub);
                } else if ("PAST_DUE".equalsIgnoreCase(sub.getStatus()) && sub.getGracePeriodEndsAt() != null && sub.getGracePeriodEndsAt().isBefore(now)) {
                    sub.setStatus("CANCELLED");
                    sub.setUpdatedAt(now);
                    subscriptionRepository.save(sub);
                }
            }
        } catch (Exception ex) {
            log.warn("Scheduled subscription lifecycle check failed: {}", ex.getMessage());
        }
    }

    private Invoice createInvoice(
            Organization org, OrganizationSubscription sub, PaymentTransaction tx,
            String planCode, int amountCents, String currency, String status, String lineItems) {
        Invoice inv = new Invoice();
        inv.setInvoiceNumber("INV-" + YearMonth.now(ZoneOffset.UTC) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        inv.setOrganization(org);
        inv.setSubscription(sub);
        inv.setTransaction(tx);
        inv.setPlanCode(planCode);
        inv.setAmountCents(amountCents);
        inv.setCurrency(currency);
        inv.setStatus(status);
        inv.setPeriodStart(sub.getCurrentPeriodStart());
        inv.setPeriodEnd(sub.getCurrentPeriodEnd());
        inv.setDueAt(Instant.now().plus(7, ChronoUnit.DAYS));
        if ("PAID".equals(status)) {
            inv.setPaidAt(Instant.now());
        }
        inv.setLineItems(lineItems);
        return invoiceRepository.save(inv);
    }

    private void applyPlanLimits(OrganizationSubscription sub, SubscriptionPlan plan) {
        sub.setPlanName(plan.getName());
        sub.setPlanCode(plan.getCode());
        sub.setMaxUsers(plan.getMaxUsers());
        sub.setMaxJobs(plan.getMaxJobs());
        sub.setMaxCandidates(plan.getMaxCandidates());
        sub.setMaxInterviewsPerMonth(plan.getMaxInterviewsPerMonth());
        sub.setMaxAssessments(plan.getMaxAssessments());
        sub.setMaxAiCalls(plan.getMaxAiCalls());
        sub.setMaxStorageMb(plan.getMaxStorageMb());
    }

    private int queryInt(String sql, Object... args) {
        Integer val = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return val != null ? val : 0;
    }

    private PlanDto toPlanDto(SubscriptionPlan p) {
        return new PlanDto(
                p.getId(), p.getCode(), p.getName(), p.getDescription(),
                p.getMonthlyPriceCents(), p.getAnnualPriceCents(), p.getCurrency(),
                p.getMaxUsers(), p.getMaxJobs(), p.getMaxCandidates(),
                p.getMaxInterviewsPerMonth(), p.getMaxAssessments(), p.getMaxAiCalls(),
                p.getMaxStorageMb(), p.getFeatures(), p.getTrialDays(), p.isActive()
        );
    }

    private SubscriptionDto toSubscriptionDto(OrganizationSubscription s) {
        return new SubscriptionDto(
                s.getId(), s.getOrganization().getId(), s.getOrganization().getName(),
                s.getPlanCode() != null ? s.getPlanCode() : s.getPlanName(), s.getPlanName(),
                s.getStatus(), s.getBillingCycle(), s.getTrialEndsAt(),
                s.getCurrentPeriodStart(), s.getCurrentPeriodEnd(), s.getGracePeriodEndsAt(),
                s.isCancelAtPeriodEnd(), s.getMaxUsers(), s.getMaxJobs(), s.getMaxCandidates(),
                s.getMaxInterviewsPerMonth(), s.getMaxAssessments(), s.getMaxAiCalls(),
                s.getMaxStorageMb(), paymentGateway.isConfigured()
        );
    }

    private InvoiceDto toInvoiceDto(Invoice inv) {
        return new InvoiceDto(
                inv.getId(), inv.getInvoiceNumber(), inv.getOrganization().getId(), inv.getPlanCode(),
                inv.getAmountCents(), inv.getCurrency(), inv.getStatus(),
                inv.getPeriodStart(), inv.getPeriodEnd(), inv.getDueAt(), inv.getPaidAt(),
                inv.getLineItems(), inv.getCreatedAt()
        );
    }
}
