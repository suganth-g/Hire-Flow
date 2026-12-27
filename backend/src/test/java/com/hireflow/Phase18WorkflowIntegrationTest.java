package com.hireflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.assessment.entity.Assessment;
import com.hireflow.assessment.repository.AssessmentRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.OrganizationMembershipRepository;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.workflow.entity.ApprovalRequest;
import com.hireflow.workflow.repository.ApprovalRequestRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hireflow_phase18;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "app.tenancy.strict-isolation=true",
        "app.redis.enabled=false",
        "app.rate-limit.enabled=false"
})
class Phase18WorkflowIntegrationTest {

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
    private ApprovalRequestRepository approvalRequestRepository;

    @Autowired
    private AssessmentRepository assessmentRepository;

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
    void phase18_workflowBuilderExecutionApprovalsSlaCommsAssignmentsSecurityAndAnalytics() throws Exception {
        String orgAOwner = registerAndGetToken("Alice OrgAdmin", "alice-wf@hireflow.dev", "RECRUITER");
        String orgAMemberRecruiter = registerAndGetToken("Bob Recruiter", "bob-rec@hireflow.dev", "RECRUITER");
        String orgACandidate = registerAndGetToken("Cara Candidate", "cara-cand@hireflow.dev", "CANDIDATE");
        String orgBOwner = registerAndGetToken("Dave BetaAdmin", "dave-beta@hireflow.dev", "RECRUITER");

        long orgAId = objectMapper.readTree(
                mockMvc.perform(post("/api/v1/onboarding/register-organization")
                                .header("Authorization", "Bearer " + orgAOwner)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Workflow Alpha Inc\",\"industry\":\"Tech\",\"initialPlanCode\":\"ENTERPRISE\"}"))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
        ).path("data").path("organizationId").asLong();

        long orgBId = objectMapper.readTree(
                mockMvc.perform(post("/api/v1/onboarding/register-organization")
                                .header("Authorization", "Bearer " + orgBOwner)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Workflow Beta Ltd\",\"industry\":\"Finance\",\"initialPlanCode\":\"STARTER\"}"))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()
        ).path("data").path("organizationId").asLong();
        assertThat(orgBId).isNotEqualTo(orgAId);

        // Add Bob as RECRUITER (non-ORG_ADMIN, non-HIRING_MANAGER) to Org A
        User bob = userRepository.findByEmail("bob-rec@hireflow.dev").orElseThrow();
        Organization orgA = orgRepository.findById(orgAId).orElseThrow();
        OrganizationMembership bobMember = new OrganizationMembership();
        bobMember.setOrganization(orgA);
        bobMember.setUser(bob);
        bobMember.setRole("RECRUITER");
        bobMember.setStatus("ACTIVE");
        membershipRepository.save(bobMember);

        // 1. Cross-tenant isolation check: Org B owner cannot read Org A workflows or analytics, and vice versa
        mockMvc.perform(get("/api/v1/workflows?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/workflows?organizationId=" + orgBId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/workflows/analytics?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgBOwner))
                .andExpect(status().isForbidden());

        // Candidate role blocked from creating workflows
        mockMvc.perform(post("/api/v1/workflows")
                        .header("Authorization", "Bearer " + orgACandidate)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"name\":\"Candidate Forbidden\"}"))
                .andExpect(status().isForbidden());

        // 2. Workflow Builder: Create, graph validation, draft versioning, publish, duplicate, status update
        MvcResult wfCreateRes = mockMvc.perform(post("/api/v1/workflows")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "name": "Senior Platform Engineer Pipeline",
                                  "description": "Custom multi-stage hiring workflow",
                                  "category": "HIRING_PIPELINE",
                                  "nodes": [
                                    {"nodeKey":"start","nodeType":"START","label":"Start","stageOrder":1,"slaHours":12},
                                    {"nodeKey":"intake","nodeType":"APPLICATION_RECEIVED","label":"Intake","stageOrder":2,"slaHours":24},
                                    {"nodeKey":"approval_gate","nodeType":"APPROVAL","label":"HM Approval","stageOrder":3,"slaHours":24},
                                    {"nodeKey":"human_gate","nodeType":"MANUAL_DECISION","label":"Final Human Decision","stageOrder":4,"slaHours":24},
                                    {"nodeKey":"done","nodeType":"END","label":"End","stageOrder":5,"slaHours":12}
                                  ],
                                  "connections": [
                                    {"sourceNodeKey":"start","targetNodeKey":"intake","conditionLabel":"Trigger"},
                                    {"sourceNodeKey":"intake","targetNodeKey":"approval_gate","conditionLabel":"Ready"},
                                    {"sourceNodeKey":"approval_gate","targetNodeKey":"human_gate","conditionLabel":"Approved"},
                                    {"sourceNodeKey":"human_gate","targetNodeKey":"done","conditionLabel":"Proceed"}
                                  ]
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.summary.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.validation.valid").value(true))
                .andReturn();

        long wfId = objectMapper.readTree(wfCreateRes.getResponse().getContentAsString())
                .path("data").path("summary").path("id").asLong();

        // Preview invalid workflow (unreachable node, missing END)
        mockMvc.perform(post("/api/v1/workflows/validate-preview")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "nodes": [
                                    {"nodeKey":"start","nodeType":"START","label":"Start","stageOrder":1},
                                    {"nodeKey":"orphan","nodeType":"RESUME_REVIEW","label":"Orphan","stageOrder":2}
                                  ],
                                  "connections": []
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(false));

        // Publish v1 -> workflow becomes ACTIVE
        mockMvc.perform(post("/api/v1/workflows/" + wfId + "/publish")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"changeNotes\":\"Release v1\",\"activate\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.summary.publishedVersion").value(1));

        // Draft edit after publishing must create v2 DRAFT without mutating immutable v1
        mockMvc.perform(put("/api/v1/workflows/" + wfId + "/draft")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "changeNotes": "Draft v2 with screening stage",
                                  "nodes": [
                                    {"nodeKey":"start","nodeType":"START","label":"Start","stageOrder":1},
                                    {"nodeKey":"screen","nodeType":"RECRUITER_SCREENING","label":"Recruiter Screen","stageOrder":2},
                                    {"nodeKey":"done","nodeType":"END","label":"End","stageOrder":3}
                                  ],
                                  "connections": [
                                    {"sourceNodeKey":"start","targetNodeKey":"screen"},
                                    {"sourceNodeKey":"screen","targetNodeKey":"done"}
                                  ]
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.activeVersion").value(2))
                .andExpect(jsonPath("$.data.summary.publishedVersion").value(1));

        // Duplicate workflow
        mockMvc.perform(post("/api/v1/workflows/" + wfId + "/duplicate?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.summary.name").value("Senior Platform Engineer Pipeline (Copy)"));

        // 3. Automation Rules Security: Reject unsafe condition expression & reject AUTO_REJECT decision
        mockMvc.perform(post("/api/v1/workflows/rules")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "name": "Bad Auto Reject",
                                  "triggerEvent": "APPLICATION_SUBMITTED",
                                  "actionType": "AUTO_REJECT"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/workflows/rules")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "name": "Unsafe Expression Rule",
                                  "triggerEvent": "APPLICATION_SUBMITTED",
                                  "conditionField": "Runtime.getRuntime()",
                                  "conditionOperator": "EQUALS",
                                  "conditionValue": "${T(java.lang.Runtime)}",
                                  "actionType": "CREATE_TASK"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/workflows/rules")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "workflowId": %d,
                                  "name": "Run Pipeline on Application Submit",
                                  "triggerEvent": "APPLICATION_SUBMITTED",
                                  "conditionField": "application.stage",
                                  "conditionOperator": "EQUALS",
                                  "conditionValue": "APPLIED",
                                  "actionType": "CREATE_TASK",
                                  "requiresHumanApproval": true
                                }
                                """.formatted(orgAId, wfId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.enabled").value(true));

        // 4. Execution Engine: Idempotency deduplication, pinned v1 execution, Approval Gate -> Manual Decision Gate
        MvcResult exec1Res = mockMvc.perform(post("/api/v1/workflows/executions/trigger")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "workflowId": %d,
                                  "triggerEvent": "MANUAL_TRIGGER",
                                  "idempotencyKey": "run-key-001"
                                }
                                """.formatted(orgAId, wfId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.versionNumber").value(1))
                .andExpect(jsonPath("$.data.status").value("WAITING_APPROVAL"))
                .andExpect(jsonPath("$.data.deduplicated").value(false))
                .andReturn();

        long exec1Id = objectMapper.readTree(exec1Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate event with same idempotencyKey returns deduplicated=true & same execution ID
        mockMvc.perform(post("/api/v1/workflows/executions/trigger")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "workflowId": %d,
                                  "triggerEvent": "MANUAL_TRIGGER",
                                  "idempotencyKey": "run-key-001"
                                }
                                """.formatted(orgAId, wfId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(exec1Id))
                .andExpect(jsonPath("$.data.deduplicated").value(true));

        // 5. Approval RBAC & Progression:
        // Bob (RECRUITER) is NOT HIRING_MANAGER and NOT delegated -> blocked (403)
        List<ApprovalRequest> pendingReqs = approvalRequestRepository
                .findByOrganizationIdAndStatusInOrderByDueAtAscCreatedAtDesc(orgAId, List.of("PENDING", "IN_REVIEW"));
        assertThat(pendingReqs).hasSize(1);
        long approvalReqId = pendingReqs.get(0).getId();

        mockMvc.perform(post("/api/v1/workflows/approval-requests/" + approvalReqId + "/decide")
                        .header("Authorization", "Bearer " + orgAMemberRecruiter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"decision\":\"APPROVED\",\"comments\":\"Unauthorized attempt\"}"))
                .andExpect(status().isForbidden());

        // Alice (ORG_ADMIN) approves -> workflow resumes and pauses at MANUAL_DECISION
        mockMvc.perform(post("/api/v1/workflows/approval-requests/" + approvalReqId + "/decide")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"decision\":\"APPROVED\",\"comments\":\"HM approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        mockMvc.perform(get("/api/v1/workflows/executions/" + exec1Id + "?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("WAITING_MANUAL_DECISION"));

        // Human completes MANUAL_DECISION -> execution completes cleanly
        mockMvc.perform(post("/api/v1/workflows/executions/" + exec1Id + "/manual-decision")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"outcome\":\"PROCEED\",\"notes\":\"Proceed to offer prep\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // 6. Failure -> Retry -> Dead-letter -> Manual Retry -> Cancel
        MvcResult failExecRes = mockMvc.perform(post("/api/v1/workflows/executions/trigger")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "workflowId": %d,
                                  "triggerEvent": "RETRY_TEST",
                                  "idempotencyKey": "run-fail-001",
                                  "simulateFailure": true
                                }
                                """.formatted(orgAId, wfId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andReturn();
        long failExecId = objectMapper.readTree(failExecRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/workflows/executions/" + failExecId + "/retry?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("WAITING_APPROVAL"));

        mockMvc.perform(post("/api/v1/workflows/executions/" + failExecId + "/cancel?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // 7. Interview & Assessment Automation
        mockMvc.perform(post("/api/v1/workflows/operations/availability")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":" + orgAId + ",\"emails\":[\"bob-rec@hireflow.dev\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].registeredUser").value(true));

        mockMvc.perform(post("/api/v1/workflows/operations/schedule-interview")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "title": "System Design Panel",
                                  "candidateEmail": "cara-cand@hireflow.dev",
                                  "panelEmails": ["bob-rec@hireflow.dev"],
                                  "scheduledAt": "%s",
                                  "durationMinutes": 45
                                }
                                """.formatted(orgAId, Instant.now().plus(2, ChronoUnit.DAYS).toString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"));

        Assessment existingAssessment = assessmentRepository.findAll().stream().findFirst().orElse(null);
        if (existingAssessment != null) {
            mockMvc.perform(post("/api/v1/workflows/operations/assign-assessment")
                            .header("Authorization", "Bearer " + orgAOwner)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "organizationId": %d,
                                      "assessmentId": %d,
                                      "candidateEmail": "cara-cand@hireflow.dev",
                                      "evaluatorEmail": "bob-rec@hireflow.dev"
                                    }
                                    """.formatted(orgAId, existingAssessment.getId())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.status").value("ASSIGNED"));
        }

        // 8. SLA Escalation: Create policy, create overdue approval request, sweep SLAs
        mockMvc.perform(post("/api/v1/workflows/escalations/policies")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "name": "Approval SLA 24h",
                                  "targetType": "APPROVAL_SLA",
                                  "slaHours": 24,
                                  "reminderIntervalHours": 6,
                                  "escalateToRole": "ORG_ADMIN",
                                  "escalateToEmail": "alice-wf@hireflow.dev"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated());

        MvcResult arOverdueRes = mockMvc.perform(post("/api/v1/workflows/approval-requests")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "approvalType": "OFFER_APPROVAL",
                                  "title": "Offer Approval for Cara",
                                  "targetResourceType": "APPLICATION",
                                  "targetResourceId": "99"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated())
                .andReturn();
        long overdueArId = objectMapper.readTree(arOverdueRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        ApprovalRequest overdueAr = approvalRequestRepository.findById(overdueArId).orElseThrow();
        overdueAr.setDueAt(Instant.now().minus(3, ChronoUnit.HOURS));
        approvalRequestRepository.save(overdueAr);

        MvcResult sweepRes = mockMvc.perform(post("/api/v1/workflows/escalations/sweep?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode swept = objectMapper.readTree(sweepRes.getResponse().getContentAsString()).path("data");
        assertThat(swept.size()).isGreaterThanOrEqualTo(1);
        long escId = swept.get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/workflows/escalations/" + escId + "/resolve?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));

        // 9. Communication Template Versioning, Safe Escaping, and Honest Email Provider Status
        MvcResult inAppTplRes = mockMvc.perform(post("/api/v1/workflows/templates")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "templateKey": "CANDIDATE_STAGE_ALERT",
                                  "name": "Candidate Stage Alert",
                                  "channel": "IN_APP",
                                  "category": "RECRUITER_NOTIFICATION",
                                  "subjectTemplate": "Update for {{candidateName}}",
                                  "bodyTemplate": "Candidate {{candidateName}} reached {{stageName}}."
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.version").value(1))
                .andReturn();
        long inAppTplId = objectMapper.readTree(inAppTplRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/workflows/templates/dispatch")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "templateId": %d,
                                  "recipientEmail": "bob-rec@hireflow.dev",
                                  "variables": {
                                    "candidateName": "<script>alert(1)</script>Cara",
                                    "stageName": "INTERVIEW"
                                  }
                                }
                                """.formatted(orgAId, inAppTplId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED_IN_APP"))
                .andExpect(jsonPath("$.data.bodyRendered").value("Candidate &lt;script&gt;alert(1)&lt;/script&gt;Cara reached INTERVIEW."));

        // EMAIL delivery must honestly report PROVIDER_NOT_CONFIGURED (never fake DELIVERED)
        MvcResult emailTplRes = mockMvc.perform(post("/api/v1/workflows/templates")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "templateKey": "INTERVIEW_EMAIL_NOTICE",
                                  "name": "Interview Email Notice",
                                  "channel": "EMAIL",
                                  "category": "INTERVIEW_REMINDER",
                                  "subjectTemplate": "Interview Invite",
                                  "bodyTemplate": "Hello {{candidateName}}"
                                }
                                """.formatted(orgAId)))
                .andExpect(status().isCreated())
                .andReturn();
        long emailTplId = objectMapper.readTree(emailTplRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/workflows/templates/dispatch")
                        .header("Authorization", "Bearer " + orgAOwner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationId": %d,
                                  "templateId": %d,
                                  "recipientEmail": "cara-cand@hireflow.dev",
                                  "variables": {"candidateName": "Cara"}
                                }
                                """.formatted(orgAId, emailTplId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PROVIDER_NOT_CONFIGURED"));

        // 10. Real DB-Backed Analytics
        mockMvc.perform(get("/api/v1/workflows/analytics?organizationId=" + orgAId)
                        .header("Authorization", "Bearer " + orgAOwner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeWorkflows").value(1))
                .andExpect(jsonPath("$.data.totalExecutions").value(2))
                .andExpect(jsonPath("$.data.successfulExecutions").value(1));
    }
}
