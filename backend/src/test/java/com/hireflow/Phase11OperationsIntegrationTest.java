package com.hireflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.RoleRepository;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.coding.service.Judge0ExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hireflow_phase11;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "app.billing.webhook-secret=test_whsec_phase11_secret_value_12345",
        "app.rate-limit.enabled=false"
})
class Phase11OperationsIntegrationTest {

    private static final String WEBHOOK_SECRET = "test_whsec_phase11_secret_value_12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String registerAndGetToken(String name, String email, String role) throws Exception {
        String json = String.format("""
                {
                  "fullName": "%s",
                  "email": "%s",
                  "password": "Password123!",
                  "role": "%s"
                }
                """, name, email, role);
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private String createAdminAndLogin(String email) throws Exception {
        Role adminRole = roleRepository.findByName("ADMIN").orElseThrow();
        User admin = new User();
        admin.setEmail(email);
        admin.setFullName("Platform Admin");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        admin.setStatus("ACTIVE");
        admin.setEmailVerified(true);
        admin.getRoles().add(adminRole);
        userRepository.save(admin);

        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"AdminPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private String signStripePayload(String payload) throws Exception {
        long ts = Instant.now().getEpochSecond();
        String signed = ts + "." + payload;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String sig = HexFormat.of().formatHex(mac.doFinal(signed.getBytes(StandardCharsets.UTF_8)));
        return "t=" + ts + ",v1=" + sig;
    }

    @Test
    void phase11_onboardingBillingWebhooksSupportMonitoringIncidentsPrivacyAndTenantIsolation() throws Exception {
        // 1. Actuator readiness public probe works without authentication
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());

        // Self-registration with ADMIN must downgrade to STUDENT (privilege escalation protection)
        String spoofToken = registerAndGetToken("Spoof User", "spoof@hireflow.dev", "ADMIN");
        mockMvc.perform(get("/api/v1/platform/health")
                        .header("Authorization", "Bearer " + spoofToken))
                .andExpect(status().isForbidden());

        String orgAOwner = registerAndGetToken("OrgA Owner", "orga@hireflow.dev", "RECRUITER");
        String orgBOwner = registerAndGetToken("OrgB Owner", "orgb@hireflow.dev", "RECRUITER");
        String invitee = registerAndGetToken("Teammate One", "teammate@hireflow.dev", "RECRUITER");
        String wrongUser = registerAndGetToken("Wrong Accepter", "wrong@hireflow.dev", "RECRUITER");
        String studentToken = registerAndGetToken("Candidate User", "cand@hireflow.dev", "STUDENT");
        String adminToken = createAdminAndLogin("opsadmin@hireflow.dev");

        // Unauthenticated billing/privacy/monitoring calls must return 401
        mockMvc.perform(get("/api/v1/subscriptions"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/privacy/consents"))
                .andExpect(status().isUnauthorized());

        // 2. Enterprise Onboarding & Invitations
        MvcResult orgARes = mockMvc.perform(post("/api/v1/onboarding/register-organization")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alpha Recruiting\",\"industry\":\"FinTech\",\"companySize\":\"11-50\",\"initialPlanCode\":\"PROFESSIONAL\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.hasOrganization").value(true))
                .andReturn();
        long orgAId = objectMapper.readTree(orgARes.getResponse().getContentAsString())
                .path("data").path("organizationId").asLong();

        MvcResult orgBRes = mockMvc.perform(post("/api/v1/onboarding/register-organization")
                        .header("Authorization", "Bearer " + orgBOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Beta Staffing\",\"industry\":\"Healthcare\",\"initialPlanCode\":\"FREE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long orgBId = objectMapper.readTree(orgBRes.getResponse().getContentAsString())
                .path("data").path("organizationId").asLong();
        assertThat(orgBId).isNotEqualTo(orgAId);

        // Tenant check: Org A owner cannot inspect Org B subscription
        mockMvc.perform(get("/api/v1/subscriptions?organizationId=" + orgBId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());

        // Duplicate trial on Org A must fail with 409
        mockMvc.perform(post("/api/v1/subscriptions/trial")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"planCode\":\"STARTER\"}"))
                .andExpect(status().isConflict());

        // Invite teammate to Org A; wrong user cannot accept; right user accepts
        MvcResult invRes = mockMvc.perform(post("/api/v1/onboarding/invitations")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"email\":\"teammate@hireflow.dev\",\"role\":\"RECRUITER\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String invToken = objectMapper.readTree(invRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(post("/api/v1/onboarding/invitations/" + invToken + "/accept")
                        .header("Authorization", "Bearer " + wrongUser))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/onboarding/invitations/" + invToken + "/accept")
                        .header("Authorization", "Bearer " + invitee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("RECRUITER"));

        // 3. Subscriptions, Paid Checkout Guard, Webhook Verification & Replay Protection
        // STUDENT cannot modify plans
        mockMvc.perform(put("/api/v1/subscriptions/plans/STARTER")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxUsers\":999}"))
                .andExpect(status().isForbidden());

        // ADMIN configures STARTER plan
        mockMvc.perform(put("/api/v1/subscriptions/plans/STARTER")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxUsers\":15}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maxUsers").value(15));

        // Initiating paid checkout without STRIPE_SECRET_KEY returns GATEWAY_NOT_CONFIGURED (never fakes activation)
        MvcResult checkoutRes = mockMvc.perform(post("/api/v1/billing/checkout")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"planCode\":\"STARTER\",\"billingCycle\":\"MONTHLY\",\"idempotencyKey\":\"idem-orgA-001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("GATEWAY_NOT_CONFIGURED"))
                .andExpect(jsonPath("$.data.verified").value(false))
                .andReturn();
        assertThat(objectMapper.readTree(checkoutRes.getResponse().getContentAsString()).path("data").path("verified").asBoolean()).isFalse();

        // Invalid webhook signature rejected with 401
        String webhookPayload = """
                {
                  "id": "evt_test_phase11_001",
                  "type": "checkout.session.completed",
                  "data": {
                    "object": {
                      "id": "cs_test_1",
                      "amount_total": 4900,
                      "currency": "usd",
                      "metadata": {
                        "organizationId": %d,
                        "planCode": "STARTER",
                        "billingCycle": "MONTHLY",
                        "idempotencyKey": "idem-orgA-001"
                      }
                    }
                  }
                }
                """.formatted(orgAId);

        mockMvc.perform(post("/api/v1/billing/webhooks")
                        .header("Stripe-Signature", "t=1700000000,v1=deadbeef")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isUnauthorized());

        // Valid HMAC-SHA256 signed webhook activates subscription and generates PAID invoice
        String validSig = signStripePayload(webhookPayload);
        mockMvc.perform(post("/api/v1/billing/webhooks")
                        .header("Stripe-Signature", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duplicate").value(false))
                .andExpect(jsonPath("$.data.status").value("SUBSCRIPTION_ACTIVATED"));

        // Replay of exact same webhook event is idempotently detected
        mockMvc.perform(post("/api/v1/billing/webhooks")
                        .header("Stripe-Signature", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duplicate").value(true))
                .andExpect(jsonPath("$.data.status").value("ALREADY_PROCESSED"));

        mockMvc.perform(get("/api/v1/billing/invoices?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("PAID"));

        // 4. Tenant Isolation: Org B owner cannot inspect Org A subscription, invoices, onboarding, or analytics
        mockMvc.perform(get("/api/v1/subscriptions?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/billing/invoices?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/onboarding/status?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/platform/analytics?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());

        // 5. Customer Support Authorization, Internal Notes & File Validation
        MvcResult ticketRes = mockMvc.perform(post("/api/v1/support/tickets")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"category\":\"BILLING\",\"subject\":\"Invoice Inquiry\",\"description\":\"Need tax ID on invoice\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ticketId = objectMapper.readTree(ticketRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Org B cannot read Org A's ticket
        mockMvc.perform(get("/api/v1/support/tickets/" + ticketId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());

        // Non-agent cannot post internal note
        mockMvc.perform(post("/api/v1/support/tickets/" + ticketId + "/messages")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageBody\":\"Trying internal note\",\"internalNote\":true}"))
                .andExpect(status().isForbidden());

        // Support/Admin posts internal note; Org A cannot see it
        mockMvc.perform(post("/api/v1/support/tickets/" + ticketId + "/messages")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageBody\":\"Internal escalation note\",\"internalNote\":true}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/support/tickets/" + ticketId + "/messages")
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Disallowed attachment extension (.exe) must be rejected; .txt succeeds and downloads safely
        MockMultipartFile exeFile = new MockMultipartFile("file", "bad.exe", "application/octet-stream", "MZ".getBytes());
        mockMvc.perform(multipart("/api/v1/support/tickets/" + ticketId + "/attachments")
                        .file(exeFile)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isBadRequest());

        MockMultipartFile logFile = new MockMultipartFile("file", "diag.txt", "text/plain", "diagnostic log line".getBytes());
        MvcResult attRes = mockMvc.perform(multipart("/api/v1/support/tickets/" + ticketId + "/attachments")
                        .file(logFile)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isCreated())
                .andReturn();
        String attachmentUrl = objectMapper.readTree(attRes.getResponse().getContentAsString())
                .path("data").path("attachmentUrl").asText();

        mockMvc.perform(get(attachmentUrl)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk());

        // Unauthorized user cannot download ticket attachment
        mockMvc.perform(get(attachmentUrl)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());

        // 6. Platform Monitoring, Incidents, Releases & Customer Success Analytics (ADMIN)
        mockMvc.perform(get("/api/v1/platform/health?record=true")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.services[0].serviceName").value("POSTGRESQL"))
                .andExpect(jsonPath("$.data.services[0].status").value("UP"));

        mockMvc.perform(post("/api/v1/platform/incidents")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauthorized\",\"description\":\"Should fail\"}"))
                .andExpect(status().isForbidden());

        MvcResult incRes = mockMvc.perform(post("/api/v1/platform/incidents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Judge0 Latency Spike\",\"description\":\"Elevated compile queue latency\",\"severity\":\"HIGH\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long incId = objectMapper.readTree(incRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/v1/platform/incidents/" + incId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"recoveryActions\":\"Scaled worker pool\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));

        MvcResult relRes = mockMvc.perform(post("/api/v1/platform/releases")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":\"1.11.2\",\"environment\":\"staging\",\"gitSha\":\"abc1234\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long relId = objectMapper.readTree(relRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/platform/releases/" + relId + "/smoke-test")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.smokeTestPassed").value(true));

        // Verify verified MRR reflects real paid invoice (4900 cents)
        mockMvc.perform(get("/api/v1/platform/analytics")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verifiedMrrCents").value(4900))
                .andExpect(jsonPath("$.data.verifiedPaidInvoices").value(1));

        // 7. Privacy Consents, Data Export IDOR & Deletion Confirmation
        mockMvc.perform(post("/api/v1/privacy/consents")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consentType\":\"PRIVACY_POLICY\",\"policyVersion\":\"2026.1\",\"accepted\":true}"))
                .andExpect(status().isCreated());

        MvcResult expRes = mockMvc.perform(post("/api/v1/privacy/export-requests")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exportFormat\":\"JSON\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long expId = objectMapper.readTree(expRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Owner can download; another user gets 403 (IDOR blocked)
        mockMvc.perform(get("/api/v1/privacy/export-requests/" + expId + "/download")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/privacy/export-requests/" + expId + "/download")
                        .header("Authorization", "Bearer " + wrongUser))
                .andExpect(status().isForbidden());

        // Deletion with wrong phrase must fail with 400
        mockMvc.perform(post("/api/v1/privacy/deletion-requests")
                        .header("Authorization", "Bearer " + wrongUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmationPhrase\":\"WRONG\",\"currentPassword\":\"Password123!\"}"))
                .andExpect(status().isBadRequest());

        MvcResult delRes = mockMvc.perform(post("/api/v1/privacy/deletion-requests")
                        .header("Authorization", "Bearer " + wrongUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmationPhrase\":\"DELETE MY ACCOUNT\",\"currentPassword\":\"Password123!\",\"reason\":\"Closing test account\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andReturn();
        long delId = objectMapper.readTree(delRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/privacy/deletion-requests/" + delId + "/execute")
                        .header("Authorization", "Bearer " + wrongUser))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EXECUTED"));

        // 8. External Provider Failure Handling (Judge0 unreachable port must fail gracefully, never execute locally)
        Judge0ExecutionService unreachableJudge0 = new Judge0ExecutionService(true, "http://127.0.0.1:59999");
        Judge0ExecutionService.ExecutionOutcome outcome = unreachableJudge0.execute(62, "class Main {}", "", "", 1000, 65536);
        assertThat(outcome.status()).isEqualTo("RUNTIME_ERROR");
        assertThat(outcome.stderr()).contains("unreachable");
    }
}
