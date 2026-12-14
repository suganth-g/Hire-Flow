package com.hireflow.coding.controller;

import com.hireflow.coding.service.CodingProblemService;
import com.hireflow.coding.service.CodingProblemService.*;
import com.hireflow.coding.service.Judge0ExecutionService.ExecutionOutcome;
import com.hireflow.common.dto.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/coding")
public class CodingProblemController {

    private final CodingProblemService codingService;

    public CodingProblemController(CodingProblemService codingService) {
        this.codingService = codingService;
    }

    @GetMapping("/languages")
    public ResponseEntity<ApiResponse<List<LanguageDto>>> languages() {
        return ResponseEntity.ok(ApiResponse.ok(codingService.getLanguages()));
    }

    @GetMapping("/problems")
    public ResponseEntity<ApiResponse<List<ProblemSummaryDto>>> listProblems(
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.ok(codingService.listProblems(difficulty, topic, search)));
    }

    @GetMapping("/problems/{id}")
    public ResponseEntity<ApiResponse<ProblemDetailDto>> getProblem(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(codingService.getProblem(id)));
    }

    @PostMapping("/problems/{id}/run")
    public ResponseEntity<ApiResponse<ExecutionOutcome>> runCode(
            @PathVariable Long id,
            @Valid @RequestBody RunCodeRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Execution completed", codingService.runCode(id, request)));
    }

    @PostMapping("/problems/{id}/submit")
    public ResponseEntity<ApiResponse<SubmissionResponseDto>> submitCode(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody SubmitCodeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Submission evaluated", codingService.submitCode(auth.getName(), id, request)));
    }

    @GetMapping("/submissions")
    public ResponseEntity<ApiResponse<List<SubmissionResponseDto>>> mySubmissions(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(codingService.getMySubmissions(auth.getName())));
    }
}
