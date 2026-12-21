package com.hireflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.RoleRepository;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.global.service.LocalizationService;
import com.hireflow.global.service.ResilienceRegistry;
import com.hireflow.global.service.SecureStorageService;
import com.hireflow.global.service.TenantCacheService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hireflow_phase13;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "app.tenancy.strict-isolation=true",
        "app.redis.enabled=false",
        "app.rate-limit.enabled=false"
})
class Phase13GlobalScalingIntegrationTest {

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

    @Autowired
    private TenantCacheService cacheService;

    @Autowired
    private ResilienceRegistry resilienceRegistry;

    @Autowired
    private SecureStorageService storageService;

    @Autowired
    private LocalizationService localizationService;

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
        admin.setFullName("Global Ops Admin");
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

    @Test
    void phase13_globalScalingTenancyCacheResilienceAiQueueStorageDrSloAndLocalization() throws Exception {
        String adminToken = createAdminAndLogin("global-admin@hireflow.dev");
        String orgAOwner = registerAndGetToken("Tenant A Owner", "tenanta@hireflow.dev", "RECRUITER");
        String orgBOwner = registerAndGetToken("Tenant B Owner", "tenantb@hireflow.dev", "RECRUITER");

        // 1. RBAC protection on Global Operations Console
        mockMvc.perform(get("/api/v1/global/overview"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/global/overview")
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());

        // 2. Honest regional topology (only us-east-1 ACTIVE; EU/APAC PLANNED)
        mockMvc.perform(get("/api/v1/global/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeRegions").value(1))
                .andExpect(jsonPath("$.data.plannedRegions").value(2))
                .andExpect(jsonPath("$.data.drRestoreVerified").value(false));

        // 3. Create two isolated organizations & test strict tenant isolation
        MvcResult orgARes = mockMvc.perform(post("/api/v1/onboarding/register-organization")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Global Alpha\",\"industry\":\"Tech\",\"initialPlanCode\":\"STARTER\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long orgAId = objectMapper.readTree(orgARes.getResponse().getContentAsString())
                .path("data").path("organizationId").asLong();

        MvcResult orgBRes = mockMvc.perform(post("/api/v1/onboarding/register-organization")
                        .header("Authorization", "Bearer " + orgBOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Global Beta\",\"industry\":\"Finance\",\"initialPlanCode\":\"STARTER\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long orgBId = objectMapper.readTree(orgBRes.getResponse().getContentAsString())
                .path("data").path("organizationId").asLong();

        // Cross-tenant job & audit access blocked with strict isolation enabled
        mockMvc.perform(get("/api/v1/jobs?organizationId=" + orgBId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/audit-logs?organizationId=" + orgBId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());

        // Org A owner sees only Org A in /organizations
        mockMvc.perform(get("/api/v1/organizations")
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(orgAId));

        // 4. Data residency enforcement & tenant feature flags
        mockMvc.perform(put("/api/v1/global/tenants/" + orgAId + "/region-policy")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"primaryRegion\":\"eu-central-1\",\"dataResidencyRegion\":\"eu-central-1\",\"allowedRegions\":\"eu-central-1\",\"allowCrossRegionAi\":false,\"allowCrossRegionMedia\":false,\"isolationStrategy\":\"SHARED_DB\"}"))
                .andExpect(status().isOk());

        // Enqueueing AI job in disallowed region (us-east-1) must fail 403
        mockMvc.perform(post("/api/v1/global/ai/queue")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"taskType\":\"MATCH_EXPLAIN\",\"templateKey\":\"MATCH_EXPLAIN\",\"regionCode\":\"us-east-1\",\"idempotencyKey\":\"res-block-1\",\"inputPayload\":\"test\"}"))
                .andExpect(status().isForbidden());

        // Enqueueing AI job in allowed region succeeds and deduplicates on retry
        mockMvc.perform(post("/api/v1/global/ai/queue")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"taskType\":\"MATCH_EXPLAIN\",\"templateKey\":\"MATCH_EXPLAIN\",\"priority\":\"HIGH\",\"regionCode\":\"eu-central-1\",\"idempotencyKey\":\"idem-ai-1\",\"inputPayload\":\"Java Spring Boot engineer\"}"))
                .andExpect(status().isAccepted());

        mockMvc.perform(post("/api/v1/global/ai/queue")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"taskType\":\"MATCH_EXPLAIN\",\"templateKey\":\"MATCH_EXPLAIN\",\"priority\":\"HIGH\",\"regionCode\":\"eu-central-1\",\"idempotencyKey\":\"idem-ai-1\",\"inputPayload\":\"Java Spring Boot engineer\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.idempotencyKey").value("idem-ai-1"));

        mockMvc.perform(post("/api/v1/global/ai/queue/process?maxItems=5")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("COMPLETED"));

        // Tenant-level feature flag override
        mockMvc.perform(put("/api/v1/global/tenants/" + orgAId + "/feature-flags/ai_interview_copilot")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        // 5. Tenant-aware cache isolation & sensitive namespace guard
        cacheService.put(orgAId, "jobs", "latest", "orgA-jobs", 60);
        cacheService.put(orgBId, "jobs", "latest", "orgB-jobs", 60);
        assertThat(cacheService.get(orgAId, "jobs", "latest")).contains("orgA-jobs");
        assertThat(cacheService.get(orgBId, "jobs", "latest")).contains("orgB-jobs");
        cacheService.evict(orgAId, "jobs", "latest");
        assertThat(cacheService.get(orgAId, "jobs", "latest")).isEmpty();
        assertThat(cacheService.get(orgBId, "jobs", "latest")).contains("orgB-jobs");

        assertThatThrownBy(() -> cacheService.put(orgAId, "jwt", "token", "secret", 60))
                .isInstanceOf(SecurityException.class);

        // 6. Circuit breaker transitions
        resilienceRegistry.reset("JUDGE0");
        assertThat(resilienceRegistry.allowRequest("JUDGE0")).isTrue();
        resilienceRegistry.recordFailure("JUDGE0");
        resilienceRegistry.recordFailure("JUDGE0");
        resilienceRegistry.recordFailure("JUDGE0");
        assertThat(resilienceRegistry.getSnapshot("JUDGE0").state()).isEqualTo("OPEN");
        resilienceRegistry.reset("JUDGE0");
        assertThat(resilienceRegistry.getSnapshot("JUDGE0").state()).isEqualTo("CLOSED");

        // 7. Secure storage privacy, path traversal guard & signed URL verification
        var resumeMeta = storageService.registerObject(
                orgAId, null, "resumes/org-a/candidate-1.pdf", "PRIVATE_RESUME",
                "application/pdf", 1024L, storageService.computeSha256("pdf".getBytes()), 365
        );
        assertThat(resumeMeta.isCdnCacheable()).isFalse();
        assertThatThrownBy(() -> storageService.sanitizeObjectKey("../etc/passwd"))
                .isInstanceOf(RuntimeException.class);

        mockMvc.perform(post("/api/v1/global/storage/signed-url")
                        .header("Authorization", "Bearer " + orgBOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgBId + ",\"objectKey\":\"resumes/org-a/candidate-1.pdf\",\"ttlSeconds\":300}"))
                .andExpect(status().isForbidden());

        // 8. Localization & DST-safe timezone formatting
        var nySummer = localizationService.formatTimestamp(Instant.parse("2026-07-15T14:00:00Z"), "America/New_York", "en-US");
        assertThat(nySummer.dstActive()).isTrue();
        assertThat(nySummer.utcOffset()).isEqualTo("-04:00");
        var inrFormatted = localizationService.formatCurrency(49900L, "INR", "en-IN");
        assertThat(inrFormatted.currency()).isEqualTo("INR");

        // 9. DR verification honesty checks
        MvcResult bkpRes = mockMvc.perform(post("/api/v1/global/disaster-recovery/backups")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"regionCode\":\"us-east-1\",\"backupType\":\"LOGICAL_PG_DUMP\",\"storageLocation\":\"s3://hireflow-backups/test.dump\",\"sizeBytes\":2048,\"sha256Checksum\":\"abc123\",\"encrypted\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        long backupId = objectMapper.readTree(bkpRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // BACKUP_ONLY cannot mark DR as restore-verified
        mockMvc.perform(post("/api/v1/global/disaster-recovery/drills")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drillType\":\"BACKUP_ONLY\",\"backupId\":" + backupId + ",\"status\":\"PASSED\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.verified").value(false));

        // RESTORE_DRILL without measured rtoAchievedSeconds must fail 400
        mockMvc.perform(post("/api/v1/global/disaster-recovery/drills")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drillType\":\"RESTORE_DRILL\",\"backupId\":" + backupId + ",\"status\":\"PASSED\"}"))
                .andExpect(status().isBadRequest());

        // RESTORE_DRILL with measured RTO marks backup & DR status verified
        mockMvc.perform(post("/api/v1/global/disaster-recovery/drills")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drillType\":\"RESTORE_DRILL\",\"backupId\":" + backupId + ",\"rpoAchievedSeconds\":120,\"rtoAchievedSeconds\":480,\"status\":\"PASSED\",\"targetEnvironment\":\"isolated-drill\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.verified").value(true));

        // 10. SLO dashboard returns real/honest statuses & capacity snapshot persists
        mockMvc.perform(get("/api/v1/global/slos")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(6));

        mockMvc.perform(post("/api/v1/global/capacity/snapshot")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated());
    }
}
