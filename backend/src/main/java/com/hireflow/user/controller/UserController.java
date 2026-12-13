package com.hireflow.user.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.user.dto.UserDtos.*;
import com.hireflow.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getMe(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getCurrentProfile(auth.getName())));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateMe(
            Authentication auth,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Profile updated", userService.updateProfile(auth.getName(), request)));
    }

    @PostMapping("/me/avatar")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadAvatar(
            Authentication auth,
            @RequestParam("file") MultipartFile file) {
        String url = userService.uploadFile(auth.getName(), file, "avatars");
        return ResponseEntity.ok(ApiResponse.ok("Avatar uploaded", Map.of("avatarUrl", url)));
    }

    @PostMapping("/me/resume")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadResume(
            Authentication auth,
            @RequestParam("file") MultipartFile file) {
        String url = userService.uploadFile(auth.getName(), file, "resumes");
        return ResponseEntity.ok(ApiResponse.ok("Resume uploaded", Map.of("resumeUrl", url)));
    }

    @PutMapping("/me/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            Authentication auth,
            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Password updated successfully", null));
    }
}
