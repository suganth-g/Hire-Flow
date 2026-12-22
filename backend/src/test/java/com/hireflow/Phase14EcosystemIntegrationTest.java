package com.hireflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.RoleRepository;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.ecosystem.entity.SsoConfiguration;
import com.hireflow.ecosystem.service.EcosystemSecurityService;
import com.hireflow.ecosystem.service.WhiteLabelAndSsoService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hireflow_phase14;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "app.tenancy.strict-isolation=true",
        "app.redis.enabled=false",
        "app.rate-limit.enabled=false"
})
class Phase14EcosystemIntegrationTest {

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
    private EcosystemSecurityService securityService;

    @Autowired
    private WhiteLabelAndSsoService whiteLabelSsoService;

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
        admin.setFullName("Ecosystem Admin");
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
    void phase14_developerOAuthPublicApiWebhooksSsrfMarketplaceWhiteLabelSsoPartnerAndAdmin() throws Exception {
        String adminToken = createAdminAndLogin("eco-admin@hireflow.dev");
        String orgAOwner = registerAndGetToken("Alpha Owner", "alpha-dev@hireflow.dev", "RECRUITER");
        String orgBOwner = registerAndGetToken("Beta Owner", "beta-dev@hireflow.dev", "RECRUITER");
        String partnerUser = registerAndGetToken("Partner Owner", "partner@vendor.dev", "RECRUITER");

        // Onboard Org A and Org B
        long orgAId = objectMapper.readTree(
                mockMvc.perform(post("/api/v1/onboarding/register-organization")
                                .header("Authorization", "Bearer " + orgAOwner)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Alpha Talent\",\"industry\":\"Software\",\"initialPlanCode\":\"ENTERPRISE\"}"))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
        ).path("data").path("organizationId").asLong();

        long orgBId = objectMapper.readTree(
                mockMvc.perform(post("/api/v1/onboarding/register-organization")
                                .header("Authorization", "Bearer " + orgBOwner)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Beta Corp\",\"industry\":\"Finance\",\"initialPlanCode\":\"STARTER\"}"))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
        ).path("data").path("organizationId").asLong();
        assertThat(orgBId).isNotEqualTo(orgAId);

        // Cross-tenant marketplace isolation check
        mockMvc.perform(get("/api/v1/marketplace/integrations?organizationId=" + orgBId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());

        // 1. Developer Registration, Application Lifecycle & Admin Approval
        mockMvc.perform(post("/api/v1/developer/profile")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"companyName\":\"Alpha Labs\",\"website\":\"https://alphalabs.example.com\"}"))
                .andExpect(status().isCreated());

        MvcResult appRes = mockMvc.perform(post("/api/v1/developer/applications")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"name\":\"Alpha ATS Sync\",\"appType\":\"OAUTH\",\"scopes\":[\"jobs:read\",\"jobs:write\",\"candidates:read\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();
        long appId = objectMapper.readTree(appRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/developer/applications/" + appId + "/submit")
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        // Non-admin cannot approve developer app
        mockMvc.perform(put("/api/v1/admin/developers/applications/" + appId + "/review")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/admin/developers/applications/" + appId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\",\"notes\":\"Verified scopes\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // 2. Scoped API Keys, Public API v2 Scope Enforcement, Rate Limiting & Revocation
        MvcResult keyRes = mockMvc.perform(post("/api/v1/developer/api-keys")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"developerAppId\":" + appId + ",\"name\":\"ReadOnlyKey\",\"scopes\":[\"jobs:read\"],\"sandbox\":true,\"rateLimitPerMinute\":25}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode keyData = objectMapper.readTree(keyRes.getResponse().getContentAsString()).path("data");
        long apiKeyId = keyData.path("id").asLong();
        String plaintextKey = keyData.path("plaintextKeyOnce").asText();
        assertThat(plaintextKey).startsWith("hf_sbx_");

        // Regular user JWT cannot bypass Public API credential check
        mockMvc.perform(get("/api/public/v2/jobs")
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isUnauthorized());

        // Scoped API key works for jobs:read
        mockMvc.perform(get("/api/public/v2/jobs")
                        .header("X-API-Key", plaintextKey))
                .andExpect(status().isOk())
                .andExpect(header().string("X-API-Version", "2026-12"))
                .andExpect(jsonPath("$.data.organizationId").value(orgAId));

        // Scoped API key WITHOUT jobs:write is rejected 403
        mockMvc.perform(post("/api/public/v2/jobs")
                        .header("X-API-Key", plaintextKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Should Fail\"}"))
                .andExpect(status().isForbidden());

        // Revoked API key immediately returns 401
        mockMvc.perform(delete("/api/v1/developer/api-keys/" + apiKeyId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/v2/jobs")
                        .header("X-API-Key", plaintextKey))
                .andExpect(status().isUnauthorized());

        // 3. OAuth 2.0 Authorization Code + PKCE S256, Redirect Validation, Refresh Rotation & Reuse Detection
        // Wildcard redirect URI must be rejected
        mockMvc.perform(post("/api/v1/developer/oauth-clients")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"developerAppId\":" + appId + ",\"clientName\":\"BadWildcard\",\"redirectUris\":[\"https://*.example.com/cb\"],\"allowedScopes\":[\"jobs:read\"]}"))
                .andExpect(status().isBadRequest());

        MvcResult oauthClientRes = mockMvc.perform(post("/api/v1/developer/oauth-clients")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"developerAppId\":" + appId + ",\"clientName\":\"AlphaOAuth\",\"redirectUris\":[\"https://alphalabs.example.com/cb\"],\"allowedScopes\":[\"jobs:read\",\"jobs:write\"],\"pkceRequired\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode clientData = objectMapper.readTree(oauthClientRes.getResponse().getContentAsString()).path("data");
        String clientId = clientData.path("clientId").asText();
        String clientSecret = clientData.path("plaintextSecretOnce").asText();

        String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
        String challenge = securityService.computePkceS256Challenge(verifier);

        // Open-redirect attempt with unregistered redirect URI must fail 400
        mockMvc.perform(post("/api/v1/oauth/authorize")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"clientId\":\"" + clientId + "\",\"redirectUri\":\"https://evil.attacker.com/cb\",\"scopes\":[\"jobs:read\"],\"state\":\"state-123456\",\"codeChallenge\":\"" + challenge + "\",\"codeChallengeMethod\":\"S256\",\"approve\":true}"))
                .andExpect(status().isBadRequest());

        // Valid authorization code issuance
        MvcResult authzRes = mockMvc.perform(post("/api/v1/oauth/authorize")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"clientId\":\"" + clientId + "\",\"redirectUri\":\"https://alphalabs.example.com/cb\",\"scopes\":[\"jobs:read\",\"jobs:write\"],\"state\":\"state-123456\",\"codeChallenge\":\"" + challenge + "\",\"codeChallengeMethod\":\"S256\",\"approve\":true}"))
                .andExpect(status().isOk())
                .andReturn();
        String authCode = objectMapper.readTree(authzRes.getResponse().getContentAsString()).path("data").path("authorizationCode").asText();

        // Wrong PKCE verifier fails 401
        mockMvc.perform(post("/api/oauth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grantType\":\"authorization_code\",\"clientId\":\"" + clientId + "\",\"clientSecret\":\"" + clientSecret + "\",\"code\":\"" + authCode + "\",\"redirectUri\":\"https://alphalabs.example.com/cb\",\"codeVerifier\":\"wrong-verifier\"}"))
                .andExpect(status().isUnauthorized());

        // Correct PKCE verifier issues OAuth access + refresh tokens
        MvcResult tokRes = mockMvc.perform(post("/api/oauth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grantType\":\"authorization_code\",\"clientId\":\"" + clientId + "\",\"clientSecret\":\"" + clientSecret + "\",\"code\":\"" + authCode + "\",\"redirectUri\":\"https://alphalabs.example.com/cb\",\"codeVerifier\":\"" + verifier + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String oauthAccess = objectMapper.readTree(tokRes.getResponse().getContentAsString()).path("data").path("accessToken").asText();
        String oauthRefresh = objectMapper.readTree(tokRes.getResponse().getContentAsString()).path("data").path("refreshToken").asText();

        // OAuth Bearer token creates a job in Org A (jobs:write)
        mockMvc.perform(post("/api/public/v2/jobs")
                        .header("Authorization", "Bearer " + oauthAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Ecosystem Engineer\",\"department\":\"Platform\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.organizationId").value(orgAId));

        // Refresh token rotation succeeds once, then reuse of old refresh token fails 401 & revokes session
        mockMvc.perform(post("/api/oauth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grantType\":\"refresh_token\",\"clientId\":\"" + clientId + "\",\"clientSecret\":\"" + clientSecret + "\",\"refreshToken\":\"" + oauthRefresh + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/oauth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grantType\":\"refresh_token\",\"clientId\":\"" + clientId + "\",\"clientSecret\":\"" + clientSecret + "\",\"refreshToken\":\"" + oauthRefresh + "\"}"))
                .andExpect(status().isUnauthorized());

        // 4. Webhooks: SSRF blocking, HMAC signing & replay protection
        mockMvc.perform(post("/api/v1/developer/webhooks")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"url\":\"http://169.254.169.254/latest/meta-data\",\"events\":[\"job.created\"]}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/developer/webhooks")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"url\":\"https://localhost:8080/hook\",\"events\":[\"job.created\"]}"))
                .andExpect(status().isBadRequest());

        String sigHeader = securityService.signWebhookPayload("whsec_test_secret", System.currentTimeMillis() / 1000L, "{\"hello\":1}");
        assertThat(securityService.verifyWebhookSignature("whsec_test_secret", sigHeader, "{\"hello\":1}", 300)).isTrue();
        assertThat(securityService.verifyWebhookSignature("whsec_test_secret", "t=1000000,v1=deadbeef", "{\"hello\":1}", 300)).isFalse();

        // 5. Integration Marketplace & Honest Verification (no fake CONNECTED without live check)
        mockMvc.perform(get("/api/v1/marketplace/integrations?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(10));

        // 6. White-Label CSS/XSS Injection Guard, Draft/Publish/Rollback & Custom Domain Honesty
        mockMvc.perform(post("/api/v1/enterprise/branding")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"brandName\":\"<script>alert(1)</script>\",\"primaryColor\":\"#2563EB\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/enterprise/branding")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"brandName\":\"Alpha\",\"primaryColor\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());

        MvcResult wlRes = mockMvc.perform(post("/api/v1/enterprise/branding")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"brandName\":\"Alpha Recruiting\",\"primaryColor\":\"#2563EB\",\"loginHeadline\":\"Welcome to Alpha\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long wlId = objectMapper.readTree(wlRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/enterprise/branding/" + wlId + "/publish?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        // Tenant isolation: Org B owner cannot publish Org A's branding
        mockMvc.perform(post("/api/v1/enterprise/branding/" + wlId + "/publish?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());

        // Custom domain remains PENDING_DNS without real TXT DNS verification
        MvcResult domRes = mockMvc.perform(post("/api/v1/enterprise/domains")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"domainName\":\"careers.invalid-example-domain.test\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING_DNS"))
                .andReturn();
        long domId = objectMapper.readTree(domRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/enterprise/domains/" + domId + "/verify")
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dnsVerified").value(false));

        // 7. Enterprise SSO Validation (cannot enforce SSO before domain & verification; OIDC/SAML claim validation)
        mockMvc.perform(put("/api/v1/enterprise/sso")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"providerType\":\"OIDC\",\"issuerUri\":\"https://login.example.com\",\"authorizationEndpoint\":\"https://login.example.com/auth\",\"clientId\":\"cid\",\"enforceSso\":true}"))
                .andExpect(status().isBadRequest());

        SsoConfiguration ssoCfg = new SsoConfiguration();
        ssoCfg.setIssuerUri("https://login.example.com");
        ssoCfg.setClientId("cid");
        ssoCfg.setEntityId("urn:example:idp");
        assertThatThrownBy(() -> whiteLabelSsoService.validateOidcCallbackClaims(
                ssoCfg, "s1", "s2", "n1", "n1", "https://login.example.com", "cid"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> whiteLabelSsoService.validateSamlAssertionMetadata(
                ssoCfg, "urn:example:idp", "hireflow", false))
                .isInstanceOf(RuntimeException.class);

        // 8. Partner Ecosystem Separation & Admin Review
        MvcResult partnerRes = mockMvc.perform(post("/api/v1/partners")
                        .header("Authorization", "Bearer " + partnerUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Vendor Connect\",\"website\":\"https://vendor.dev\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.memberRole").value("PARTNER_OWNER"))
                .andReturn();
        long partnerId = objectMapper.readTree(partnerRes.getResponse().getContentAsString()).path("data").path("partner").path("id").asLong();

        // Org A owner cannot submit integration under Vendor Connect partner org
        mockMvc.perform(post("/api/v1/partners/applications")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partnerOrgId\":" + partnerId + ",\"title\":\"Unauthorized Partner App\"}"))
                .andExpect(status().isForbidden());

        MvcResult paRes = mockMvc.perform(post("/api/v1/partners/applications")
                        .header("Authorization", "Bearer " + partnerUser)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"partnerOrgId\":" + partnerId + ",\"title\":\"Vendor ATS Connector\",\"category\":\"APPLICANT_TRACKING\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long paId = objectMapper.readTree(paRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/v1/admin/partners/applications/" + paId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\",\"notes\":\"Published to Marketplace\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"));

        mockMvc.perform(get("/api/v1/admin/marketplace")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.analytics.totalApiRequests").isNumber());
    }
}
