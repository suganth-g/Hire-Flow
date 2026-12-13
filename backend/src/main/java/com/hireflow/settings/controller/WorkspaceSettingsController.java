package com.hireflow.settings.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.settings.service.WorkspaceSettingsService;
import com.hireflow.settings.service.WorkspaceSettingsService.SettingsDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/settings")
public class WorkspaceSettingsController {

    private final WorkspaceSettingsService settingsService;

    public WorkspaceSettingsController(WorkspaceSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SettingsDto>> get(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(settingsService.getSettings(auth.getName())));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<SettingsDto>> update(Authentication auth, @RequestBody SettingsDto request) {
        return ResponseEntity.ok(ApiResponse.ok("Settings saved", settingsService.updateSettings(auth.getName(), request)));
    }
}
