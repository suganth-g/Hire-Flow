package com.hireflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HireFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullStackFlow_authProfileAssessmentInterviewSettingsDashboardNotifications() throws Exception {
        // 1. Protected route without token should fail
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isForbidden());

        // 2. Register
        String registerJson = """
                {
                  "fullName": "Ada Lovelace",
                  "email": "ada@hireflow.dev",
                  "password": "Password123!",
                  "role": "STUDENT"
                }
                """;
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode regBody = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String accessToken = regBody.path("data").path("accessToken").asText();
        String refreshToken = regBody.path("data").path("refreshToken").asText();
        assertThat(accessToken).isNotBlank();
        assertThat(refreshToken).isNotBlank();

        // 3. Refresh token rotation
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String newAccessToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
        assertThat(newAccessToken).isNotBlank();

        // 4. Profile GET & PUT
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + newAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"headline\":\"Senior Algorithm Engineer\",\"githubUrl\":\"https://github.com/ada\"}"))
                .andExpect(status().isOk());

        // 5. Assessments list & submit
        mockMvc.perform(get("/api/v1/assessments")
                        .header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isOk());

        String submitJson = """
                {
                  "questionId": 1,
                  "language": "Java",
                  "sourceCode": "public int[] twoSum(int[] nums, int target) { return new int[]{0, 1}; }",
                  "timeSpentSeconds": 120
                }
                """;
        mockMvc.perform(post("/api/v1/assessments/1/submissions")
                        .header("Authorization", "Bearer " + newAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitJson))
                .andExpect(status().isCreated());

        // 6. Interview create & list
        String interviewJson = """
                {
                  "title": "System Design Round",
                  "description": "Architecture discussion",
                  "scheduledAt": "2026-12-20T10:00:00Z",
                  "durationMinutes": 45,
                  "participants": [{"email": "interviewer@hireflow.dev", "role": "INTERVIEWER"}]
                }
                """;
        mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + newAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(interviewJson))
                .andExpect(status().isCreated());

        // 7. Settings PUT & GET
        mockMvc.perform(put("/api/v1/settings")
                        .header("Authorization", "Bearer " + newAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultLanguage\":\"Python\",\"emailNotifications\":true,\"assessmentAlerts\":true,\"interviewReminders\":true,\"profileVisibility\":\"PUBLIC\",\"showOnLeaderboard\":true,\"autoSaveCode\":true,\"editorFontSize\":16,\"interviewAutoJoinMuted\":false}"))
                .andExpect(status().isOk());

        // 8. Dashboard & Notifications
        mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isOk());
    }
}
