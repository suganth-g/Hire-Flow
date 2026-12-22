package com.hireflow.ai.controller;

import com.hireflow.ai.service.AiIntelligenceService;
import com.hireflow.ai.service.AiIntelligenceService.*;
import com.hireflow.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
public class AiIntelligenceController {

    private final AiIntelligenceService aiService;

    public AiIntelligenceController(AiIntelligenceService aiService) {
        this.aiService = aiService;
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> status() {
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "configured", aiService.isProviderConfigured(),
                "provider", "OPENAI_COMPATIBLE")));
    }

    @PostMapping("/interviews/{interviewId}/summary")
    public ResponseEntity<ApiResponse<SummaryDto>> generateSummary(Authentication auth,
            @PathVariable Long interviewId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("AI summary generated",
                        aiService.generateInterviewSummary(auth.getName(), interviewId)));
    }

    @GetMapping("/interviews/{interviewId}/summary")
    public ResponseEntity<ApiResponse<List<SummaryDto>>> getSummaries(@PathVariable Long interviewId) {
        return ResponseEntity.ok(ApiResponse.ok(aiService.getInterviewSummaries(interviewId)));
    }

    @PostMapping("/submissions/{submissionId}/analysis")
    public ResponseEntity<ApiResponse<CodeAnalysisDto>> analyzeSubmission(@PathVariable Long submissionId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Code analysis completed", aiService.analyzeSubmission(submissionId)));
    }

    @PostMapping("/questions/generate")
    public ResponseEntity<ApiResponse<QuestionDto>> generateQuestion(
            Authentication auth,
            @RequestBody GenerateQuestionRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Question generated", aiService.generateQuestion(auth.getName(), req)));
    }

    @GetMapping("/questions")
    public ResponseEntity<ApiResponse<List<QuestionDto>>> listQuestions() {
        return ResponseEntity.ok(ApiResponse.ok(aiService.listGeneratedQuestions()));
    }
}
