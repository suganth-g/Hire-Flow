package com.hireflow.analytics.controller;

import com.hireflow.analytics.service.AnalyticsPhase6Service;
import com.hireflow.analytics.service.AnalyticsPhase6Service.*;
import com.hireflow.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsPhase6Controller {

    private final AnalyticsPhase6Service analyticsService;

    public AnalyticsPhase6Controller(AnalyticsPhase6Service analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<EnterpriseAnalyticsDto>> dashboard() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getDashboardAnalytics()));
    }

    @GetMapping("/recruitment/funnel")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> funnel() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getRecruitmentFunnel()));
    }

    @PostMapping("/recommendations/generate")
    public ResponseEntity<ApiResponse<RecommendationDto>> generateRec(Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Recommendation generated",
                        analyticsService.generateRecommendation(auth.getName())));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<ApiResponse<List<RecommendationDto>>> listRecs(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.listRecommendations(auth.getName())));
    }

    @PutMapping("/recommendations/{id}/status")
    public ResponseEntity<ApiResponse<RecommendationDto>> updateRecStatus(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Status updated",
                analyticsService.updateRecommendationStatus(auth.getName(), id, body.get("status"))));
    }

    @GetMapping("/forecasts")
    public ResponseEntity<ApiResponse<List<ForecastDto>>> forecasts() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getOperationalForecasts()));
    }
}
