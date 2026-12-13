package com.hireflow.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public class UserDtos {

    public record UserProfileResponse(
            Long id,
            String email,
            String fullName,
            String status,
            boolean emailVerified,
            Set<String> roles,
            String headline,
            String bio,
            String phone,
            String location,
            String avatarUrl,
            String resumeUrl,
            String githubUrl,
            String linkedinUrl,
            String technicalSkills,
            String educationDetails,
            String workExperience
    ) {}

    public record UpdateProfileRequest(
            @Size(max = 150) String fullName,
            @Size(max = 255) String headline,
            String bio,
            @Size(max = 50) String phone,
            @Size(max = 150) String location,
            @Size(max = 500) String githubUrl,
            @Size(max = 500) String linkedinUrl,
            String technicalSkills,
            String educationDetails,
            String workExperience
    ) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) {}
}
