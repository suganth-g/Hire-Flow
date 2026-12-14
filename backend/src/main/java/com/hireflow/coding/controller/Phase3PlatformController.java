package com.hireflow.coding.controller;

import com.hireflow.coding.entity.CodingProblem;
import com.hireflow.coding.service.Phase3PlatformService;
import com.hireflow.coding.service.Phase3PlatformService.*;
import com.hireflow.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/coding")
public class Phase3PlatformController {

    private final Phase3PlatformService platformService;

    public Phase3PlatformController(Phase3PlatformService platformService) {
        this.platformService = platformService;
    }

    @GetMapping("/contests")
    public ResponseEntity<ApiResponse<List<ContestDto>>> listContests(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(platformService.listContests(auth.getName())));
    }

    @PostMapping("/contests/{id}/register")
    public ResponseEntity<ApiResponse<Void>> registerContest(Authentication auth, @PathVariable Long id) {
        platformService.registerForContest(auth.getName(), id);
        return ResponseEntity.ok(ApiResponse.ok("Registered for contest", null));
    }

    @GetMapping("/contests/{id}/rankings")
    public ResponseEntity<ApiResponse<List<ContestRankingDto>>> contestRankings(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(platformService.getContestRankings(id)));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<ApiResponse<List<GlobalLeaderboardDto>>> leaderboard() {
        return ResponseEntity.ok(ApiResponse.ok(platformService.getGlobalLeaderboard()));
    }

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<CodingAnalyticsDto>> analytics(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(platformService.getAnalytics(auth.getName())));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','INTERVIEWER')")
    @GetMapping("/plagiarism")
    public ResponseEntity<ApiResponse<List<PlagiarismReportDto>>> plagiarismReports() {
        return ResponseEntity.ok(ApiResponse.ok(platformService.listPlagiarismReports()));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @PostMapping("/plagiarism/scan/{problemId}")
    public ResponseEntity<ApiResponse<List<PlagiarismReportDto>>> scanPlagiarism(@PathVariable Long problemId) {
        return ResponseEntity.ok(ApiResponse.ok("Plagiarism scan completed", platformService.scanPlagiarism(problemId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    @PostMapping("/admin/problems")
    public ResponseEntity<ApiResponse<CodingProblem>> createProblem(@RequestBody CreateProblemRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Problem created", platformService.createProblem(req)));
    }
}
