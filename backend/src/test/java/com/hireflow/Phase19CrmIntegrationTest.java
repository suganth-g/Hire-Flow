package com.hireflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.enterprise.entity.JobPosting;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.JobPostingRepository;
import com.hireflow.enterprise.repository.OrganizationMembershipRepository;
import com.hireflow.enterprise.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hireflow_phase19;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "app.tenancy.strict-isolation=true",
        "app.redis.enabled=false",
        "app.rate-limit.enabled=false"
})
class Phase19CrmIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository orgRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private JobPostingRepository jobRepository;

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

    @Test
    void phase19_crmDuplicatesPoolsSourcesConsentSuppressionRediscoveryReferralsTasksAndTenantIsolation() throws Exception {
        String orgAOwner = registerAndGetToken("Priya CrmAdmin", "priya-crm@hireflow.dev", "RECRUITER");
        String orgAEmployee = registerAndGetToken("Rohan Employee", "rohan-emp@hireflow.dev", "CANDIDATE");
        String registeredCandidate = registerAndGetToken("Carla Engineer", "carla.crm@hireflow.dev", "CANDIDATE");
        String orgBOwner = registerAndGetToken("Victor BetaAdmin", "victor-crm@hireflow.dev", "RECRUITER");

        assertThat(registeredCandidate).isNotBlank();

        long orgAId = objectMapper.readTree(
                mockMvc.perform(post("/api/v1/onboarding/register-organization")
                                .header("Authorization", "Bearer " + orgAOwner)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Apex Talent CRM\",\"industry\":\"Software\",\"initialPlanCode\":\"ENTERPRISE\"}"))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
        ).path("data").path("organizationId").asLong();

        long orgBId = objectMapper.readTree(
                mockMvc.perform(post("/api/v1/onboarding/register-organization")
                                .header("Authorization", "Bearer " + orgBOwner)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Nimbus Finance\",\"industry\":\"FinTech\",\"initialPlanCode\":\"STARTER\"}"))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
        ).path("data").path("organizationId").asLong();
        assertThat(orgBId).isNotEqualTo(orgAId);

        // Add employee Rohan as non-recruiter MEMBER in Org A so he can submit employee referrals cleanly
        User rohan = userRepository.findByEmail("rohan-emp@hireflow.dev").orElseThrow();
        Organization orgA = orgRepository.findById(orgAId).orElseThrow();
        OrganizationMembership empMember = new OrganizationMembership();
        empMember.setOrganization(orgA);
        empMember.setUser(rohan);
        empMember.setRole("MEMBER");
        empMember.setStatus("ACTIVE");
        membershipRepository.save(empMember);

        // Seed a JobPosting in Org A
        JobPosting job = new JobPosting();
        job.setOrganization(orgA);
        job.setTitle("Principal Java Microservices Engineer");
        job.setDescription("Build scalable SaaS services using Java, Spring Boot, PostgreSQL, Redis, and Docker.");
        job.setDepartment("Engineering");
        job.setLocation("Remote");
        job.setStatus("PUBLISHED");
        job = jobRepository.save(job);

        // 1. Bidirectional Tenant Isolation & RBAC Checks
        mockMvc.perform(get("/api/v1/crm/candidates?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/crm/analytics?organizationId=" + orgBId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/crm/candidates")
                        .header("Authorization", "Bearer " + orgAEmployee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"fullName\":\"Unauth\",\"email\":\"unauth@example.com\"}"))
                .andExpect(status().isForbidden());

        // 2. Candidate CRM Creation & Duplicate Prevention
        MvcResult createCandRes = mockMvc.perform(post("/api/v1/crm/candidates")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "fullName": "Carla Engineer",
                                  "email": "Carla.CRM@hireflow.dev",
                                  "phone": "+1-555-019-8800",
                                  "location": "Bengaluru",
                                  "headline": "Senior Java & Spring Boot Architect",
                                  "skills": "Java, Spring Boot, PostgreSQL, Docker",
                                  "experienceYears": 7,
                                  "availabilityStatus": "TWO_WEEKS",
                                  "interestLevel": "HIGH",
                                  "primarySource": "CAREER_WEBSITE",
                                  "tags": ["backend", "enterprise-ready"]
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("carla.crm@hireflow.dev"))
                .andReturn();
        long carlaId = objectMapper.readTree(createCandRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Exact normalized email duplicate blocked with 409 CONFLICT
        mockMvc.perform(post("/api/v1/crm/candidates")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "fullName": "Carla Duplicate",
                                  "email": "CARLA.CRM@hireflow.dev"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isConflict());

        // Matching phone with different email produces duplicateWarning without uncertain auto-merge
        mockMvc.perform(post("/api/v1/crm/candidates")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "fullName": "Arjun Frontend",
                                  "email": "arjun.ui@hireflow.dev",
                                  "phone": "+1 555 019 8800",
                                  "skills": "React, TypeScript, CSS",
                                  "experienceYears": 4,
                                  "primarySource": "JOB_BOARD"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.duplicateWarning").isNotEmpty());

        // Notes, Activities, Tags, Archive & Restore
        mockMvc.perform(post("/api/v1/crm/candidates/" + carlaId + "/notes")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"noteBody\":\"Strong distributed architecture experience\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/crm/candidates/" + carlaId + "/activities")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"activityType\":\"FOLLOW_UP\",\"subject\":\"Introductory call completed\",\"outcome\":\"INTERESTED\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/crm/candidates/" + carlaId + "/link-job")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"jobId\":" + job.getId() + ",\"notes\":\"Matched from CRM\"}"))
                .andExpect(status().isOk());

        // 3. Talent Pools (Custom category & bulk member assignment)
        MvcResult poolRes = mockMvc.perform(post("/api/v1/crm/pools")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "name": "Java Cloud Architects",
                                  "category": "DISTRIBUTED_SYSTEMS",
                                  "customCategory": true,
                                  "visibility": "TEAM",
                                  "tags": "java,spring-boot,postgresql"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated())
                .andReturn();
        long poolId = objectMapper.readTree(poolRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/crm/pools/" + poolId + "/members")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateProfileIds\":[" + carlaId + "],\"availabilityNote\":\"Notice period 2 weeks\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.members.length()").value(1));

        // 4. AI Talent Rediscovery Safety (blocks protected attributes, returns explainable matches, supports override & saved search)
        mockMvc.perform(post("/api/v1/crm/rediscovery/search")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"query\":\"senior java religion\"}"))
                .andExpect(status().isBadRequest());

        MvcResult rediscRes = mockMvc.perform(post("/api/v1/crm/rediscovery/search")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "jobId": %d,
                                  "requiredSkills": ["Java", "Spring Boot"],
                                  "minExperienceYears": 5,
                                  "saveSearch": true,
                                  "searchName": "Java 5+ Years Bench"
                                }
                                """.formatted(orgAId, job.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matches[0].candidateProfileId").value(carlaId))
                .andReturn();
        JsonNode rediscData = objectMapper.readTree(rediscRes.getResponse().getContentAsString()).path("data");
        long resultId = rediscData.path("matches").get(0).path("resultId").asLong();
        long savedSearchId = rediscData.path("savedSearchId").asLong();

        mockMvc.perform(post("/api/v1/crm/rediscovery/results/" + resultId + "/override")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"overrideStatus\":\"SHORTLISTED_BY_HUMAN\",\"notes\":\"Verified technical pedigree\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overrideStatus").value("SHORTLISTED_BY_HUMAN"));

        mockMvc.perform(post("/api/v1/crm/rediscovery/saved-searches/" + savedSearchId + "/rerun?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk());

        // 5. Campaign & Engagement Dispatch -> Consent Withdrawal -> Suppression Verification
        MvcResult campRes = mockMvc.perform(post("/api/v1/crm/campaigns")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"name\":\"Backend Fall 2027\",\"campaignType\":\"TECHNICAL_HIRING\",\"targetPoolIds\":[" + poolId + "]}"))
                .andExpect(status().isCreated())
                .andReturn();
        long campId = objectMapper.readTree(campRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/v1/crm/campaigns/" + campId + "/status")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Consented in-app campaign outreach succeeds
        mockMvc.perform(post("/api/v1/crm/campaigns/" + campId + "/outreach")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateProfileIds\":[" + carlaId + "],\"channel\":\"IN_APP\",\"subject\":\"Backend Opening\",\"message\":\"Interested in interviewing?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.attemptedOrSent").value(1));

        // Direct EMAIL outreach honestly reports PROVIDER_NOT_CONFIGURED (never fakes delivery)
        mockMvc.perform(post("/api/v1/crm/engagement/send")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateProfileId\":" + carlaId + ",\"channel\":\"EMAIL\",\"subject\":\"Follow-up\",\"message\":\"Checking in\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveryStatus").value("PROVIDER_NOT_CONFIGURED"));

        // Candidate withdraws CAMPAIGN_OUTREACH consent -> subsequent campaign outreach MUST be suppressed!
        mockMvc.perform(post("/api/v1/crm/privacy/consents")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateProfileId\":" + carlaId + ",\"consentPurpose\":\"CAMPAIGN_OUTREACH\",\"granted\":false,\"notes\":\"Candidate opted out of campaigns\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.granted").value(false));

        mockMvc.perform(post("/api/v1/crm/campaigns/" + campId + "/outreach")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateProfileIds\":[" + carlaId + "],\"channel\":\"IN_APP\",\"subject\":\"Second Ping\",\"message\":\"Should suppress\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suppressedByConsent").value(1));

        // Data Export Privacy Request generates JSON snapshot
        mockMvc.perform(post("/api/v1/crm/privacy/requests")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateProfileId\":" + carlaId + ",\"requestType\":\"DATA_EXPORT\",\"notes\":\"GDPR export test\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.exportPayloadJson").isNotEmpty());

        // 6. Employee Referrals: Confidentiality for non-recruiter referrer vs full recruiter view
        MvcResult refRes = mockMvc.perform(post("/api/v1/crm/referrals")
                        .header("Authorization", "Bearer " + orgAEmployee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateName\":\"Meera Referral\",\"candidateEmail\":\"meera.ref@example.com\",\"jobId\":" + job.getId() + ",\"skills\":\"Java, Kubernetes\",\"comments\":\"Worked together on core platform\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.confidentialFieldsRedacted").value(true))
                .andReturn();
        long refId = objectMapper.readTree(refRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/crm/referrals?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAEmployee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.referrals[0].confidentialFieldsRedacted").value(true));

        mockMvc.perform(put("/api/v1/crm/referrals/" + refId + "/status")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"referralStatus\":\"INTERVIEWING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confidentialFieldsRedacted").value(false))
                .andExpect(jsonPath("$.data.referralStatus").value("INTERVIEWING"));

        // 7. Recruiter Tasks & Analytics
        MvcResult taskRes = mockMvc.perform(post("/api/v1/crm/tasks")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"candidateProfileId\":" + carlaId + ",\"taskKind\":\"FOLLOW_UP\",\"title\":\"Schedule technical screen\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long taskId = objectMapper.readTree(taskRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/crm/tasks/" + taskId + "/complete?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        mockMvc.perform(get("/api/v1/crm/analytics?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCandidateProfiles").value(3))
                .andExpect(jsonPath("$.data.totalReferrals").value(1))
                .andExpect(jsonPath("$.data.completedTasksCount").value(1));
    }
}
