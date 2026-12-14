package com.hireflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HireFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    void fullSystemQa_authRbacSecurityCodingRealtimeAiAnalyticsEnterprise() throws Exception {
        // 1. Public root health endpoint returns 200; protected endpoint without token returns 401
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());

        // Unauthenticated resume download must be rejected (401)
        mockMvc.perform(get("/uploads/resumes/test.pdf"))
                .andExpect(status().isUnauthorized());

        // 2. Register STUDENT + verify refresh token rotation + duplicate email rejection + invalid login
        String studentRegJson = """
                {
                  "fullName": "Ada Lovelace",
                  "email": "ada@hireflow.dev",
                  "password": "Password123!",
                  "role": "STUDENT"
                }
                """;
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(studentRegJson))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode regBody = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String studentToken = regBody.path("data").path("accessToken").asText();
        String refreshToken = regBody.path("data").path("refreshToken").asText();
        assertThat(studentToken).isNotBlank();
        assertThat(refreshToken).isNotBlank();

        // Duplicate email must fail with 409
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(studentRegJson))
                .andExpect(status().isConflict());

        // Wrong password must fail with 401
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ada@hireflow.dev\",\"password\":\"WrongPass!\"}"))
                .andExpect(status().isUnauthorized());

        // Refresh token rotation + reuse detection
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String rotatedStudentToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        // Reusing old refresh token must fail with 401
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isUnauthorized());

        // 3. File upload security: rejecting executable (.exe) upload
        MockMultipartFile maliciousFile = new MockMultipartFile("file", "payload.exe", "application/octet-stream", "MZ".getBytes());
        mockMvc.perform(multipart("/api/v1/users/me/resume")
                        .file(maliciousFile)
                        .header("Authorization", "Bearer " + rotatedStudentToken))
                .andExpect(status().isBadRequest());

        // Valid PDF resume upload succeeds
        MockMultipartFile validPdf = new MockMultipartFile("file", "resume.pdf", "application/pdf", "%PDF-1.4".getBytes());
        mockMvc.perform(multipart("/api/v1/users/me/resume")
                        .file(validPdf)
                        .header("Authorization", "Bearer " + rotatedStudentToken))
                .andExpect(status().isOk());

        // 4. RBAC Enforcement: STUDENT must get 403 Forbidden on privileged endpoints
        mockMvc.perform(post("/api/v1/coding/admin/problems")
                        .header("Authorization", "Bearer " + rotatedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Secret\",\"description\":\"Test\",\"difficulty\":\"HARD\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", "Bearer " + rotatedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauthorized Job\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + rotatedStudentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/interviews/1/scorecards")
                        .header("Authorization", "Bearer " + rotatedStudentToken))
                .andExpect(status().isForbidden());

        // 5. Register RECRUITER and INTERVIEWER and verify privileged endpoints succeed
        String recruiterToken = registerAndGetToken("Grace Hopper", "grace@hireflow.dev", "RECRUITER");
        String interviewerToken = registerAndGetToken("Alan Turing", "alan@hireflow.dev", "INTERVIEWER");

        mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Staff Backend Engineer\",\"description\":\"Java & Spring Boot\",\"department\":\"Engineering\",\"location\":\"Remote\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/audit-logs?organizationId=1")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());

        // 6. Phase 3 Coding Engine: languages, problems, run scenarios (ACCEPTED, COMPILATION_ERROR, TLE, RUNTIME_ERROR), submit
        mockMvc.perform(get("/api/v1/coding/languages")
                        .header("Authorization", "Bearer " + rotatedStudentToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/coding/problems/1/run")
                        .header("Authorization", "Bearer " + rotatedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"languageId\":1,\"sourceCode\":\"bad\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPILATION_ERROR"));

        mockMvc.perform(post("/api/v1/coding/problems/1/run")
                        .header("Authorization", "Bearer " + rotatedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"languageId\":1,\"sourceCode\":\"public class Main { void f() { while(true) {} } }\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("TIME_LIMIT_EXCEEDED"));

        MvcResult codeSubRes = mockMvc.perform(post("/api/v1/coding/problems/1/submit")
                        .header("Authorization", "Bearer " + rotatedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"languageId\":1,\"sourceCode\":\"public class Main { public static void main(String[] a) { System.out.println(0); } }\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.verdict").value("ACCEPTED"))
                .andReturn();
        long codingSubId = objectMapper.readTree(codeSubRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 7. Phase 4 Real-Time Interview: create interview, room, consent check before recording, scorecard
        MvcResult interviewRes = mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Live System Design\",\"scheduledAt\":\"2026-12-25T10:00:00Z\",\"durationMinutes\":45}"))
                .andExpect(status().isCreated())
                .andReturn();
        long interviewId = objectMapper.readTree(interviewRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        String roomId = objectMapper.readTree(interviewRes.getResponse().getContentAsString())
                .path("data").path("roomId").asText();

        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/rooms")
                        .header("Authorization", "Bearer " + interviewerToken))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/interviews/rooms/" + roomId + "/join")
                        .header("Authorization", "Bearer " + interviewerToken))
                .andExpect(status().isOk());

        // Recording without consent must fail with 403
        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/recordings")
                        .header("Authorization", "Bearer " + interviewerToken))
                .andExpect(status().isForbidden());

        // Grant consent then start recording succeeds
        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/recordings/consent")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"consented\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/recordings")
                        .header("Authorization", "Bearer " + interviewerToken))
                .andExpect(status().isCreated());

        // Interviewer submits scorecard
        mockMvc.perform(post("/api/v1/interviews/" + interviewId + "/scorecards")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"overallScore\":5,\"recommendation\":\"STRONG_HIRE\",\"strengths\":\"Algorithms\",\"writtenFeedback\":\"Excellent\"}"))
                .andExpect(status().isCreated());

        // 8. Phase 5 AI, Phase 6 Analytics & Recommendations, Phase 9 Feature Flags
        mockMvc.perform(get("/api/v1/ai/status")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/ai/interviews/" + interviewId + "/summary")
                        .header("Authorization", "Bearer " + interviewerToken))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/ai/submissions/" + codingSubId + "/analysis")
                        .header("Authorization", "Bearer " + rotatedStudentToken))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/ai/questions/generate")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobRole\":\"Java Engineer\",\"topic\":\"Concurrency\",\"difficulty\":\"MEDIUM\",\"language\":\"Java\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/analytics/dashboard")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/analytics/recommendations/generate")
                        .header("Authorization", "Bearer " + rotatedStudentToken))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/platform/feature-flags")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());
    }
}
