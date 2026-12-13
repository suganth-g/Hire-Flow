package com.hireflow.assessment.controller;

import com.hireflow.assessment.service.AssessmentService;
import com.hireflow.assessment.service.AssessmentService.*;
import com.hireflow.common.dto.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class AssessmentController {

    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @GetMapping("/assessments")
    public ResponseEntity<ApiResponse<List<AssessmentSummaryDto>>> listAssessments(
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.ok(assessmentService.listAssessments(difficulty, topic, search)));
    }

    @GetMapping("/assessments/{id}")
    public ResponseEntity<ApiResponse<AssessmentDetailDto>> getAssessment(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(assessmentService.getAssessmentDetail(id)));
    }

    @PostMapping("/assessments/{id}/submissions")
    public ResponseEntity<ApiResponse<SubmissionDto>> submitCode(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody SubmitCodeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Submission evaluated", assessmentService.submitCode(auth.getName(), id, request)));
    }

    @GetMapping("/submissions/history")
    public ResponseEntity<ApiResponse<List<SubmissionDto>>> history(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(assessmentService.getSubmissionHistory(auth.getName())));
    }

    @GetMapping("/assessments/leaderboard")
    public ResponseEntity<ApiResponse<List<LeaderboardEntryDto>>> leaderboard() {
        return ResponseEntity.ok(ApiResponse.ok(assessmentService.getLeaderboard()));
    }
}
