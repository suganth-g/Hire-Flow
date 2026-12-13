package com.hireflow.interview.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.interview.service.InterviewService;
import com.hireflow.interview.service.InterviewService.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<InterviewDto>>> list(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.ok(interviewService.listInterviews(status)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<InterviewDto>> create(
            Authentication auth,
            @Valid @RequestBody CreateInterviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Interview scheduled", interviewService.createInterview(auth.getName(), request)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<InterviewDto>> update(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody UpdateInterviewRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Interview updated", interviewService.updateInterview(auth.getName(), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> cancel(Authentication auth, @PathVariable Long id) {
        interviewService.cancelInterview(auth.getName(), id);
        return ResponseEntity.ok(ApiResponse.ok("Interview cancelled", null));
    }

    @PostMapping("/{id}/feedback")
    public ResponseEntity<ApiResponse<FeedbackDto>> addFeedback(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody FeedbackRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Feedback submitted", interviewService.addFeedback(auth.getName(), id, request)));
    }
}
