package com.hireflow.dashboard.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.dashboard.service.DashboardService;
import com.hireflow.dashboard.service.DashboardService.DashboardStatsDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<DashboardStatsDto>> getDashboard(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getDashboard(auth.getName())));
    }
}
