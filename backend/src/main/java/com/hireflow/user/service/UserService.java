package com.hireflow.user.service;

import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.user.dto.UserDtos.*;
import com.hireflow.user.entity.UserProfile;
import com.hireflow.user.repository.UserProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final Path uploadDir;

    public UserService(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.upload.dir:uploads}") String uploadDir) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile(String email) {
        User user = getAuthenticatedUser(email);
        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserProfile p = new UserProfile();
                    p.setUser(user);
                    return p;
                });
        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse updateProfile(String email, UpdateProfileRequest request) {
        User user = getAuthenticatedUser(email);
        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
            userRepository.save(user);
        }

        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserProfile p = new UserProfile();
                    p.setUser(user);
                    return p;
                });

        if (request.headline() != null) profile.setHeadline(request.headline());
        if (request.bio() != null) profile.setBio(request.bio());
        if (request.phone() != null) profile.setPhone(request.phone());
        if (request.location() != null) profile.setLocation(request.location());
        if (request.githubUrl() != null) profile.setGithubUrl(request.githubUrl());
        if (request.linkedinUrl() != null) profile.setLinkedinUrl(request.linkedinUrl());
        if (request.technicalSkills() != null) profile.setTechnicalSkills(request.technicalSkills());
        if (request.educationDetails() != null) profile.setEducationDetails(request.educationDetails());
        if (request.workExperience() != null) profile.setWorkExperience(request.workExperience());

        profile = userProfileRepository.save(profile);
        return toResponse(user, profile);
    }

    private static final java.util.Set<String> ALLOWED_AVATAR_EXT = java.util.Set.of(".png", ".jpg", ".jpeg", ".webp");
    private static final java.util.Set<String> ALLOWED_RESUME_EXT = java.util.Set.of(".pdf", ".doc", ".docx");

    @Transactional
    public String uploadFile(String email, MultipartFile file, String type) {
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "File must not be empty");
        }
        if (!"avatars".equals(type) && !"resumes".equals(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid upload type");
        }
        User user = getAuthenticatedUser(email);
        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserProfile p = new UserProfile();
                    p.setUser(user);
                    return p;
                });

        try {
            String ext = "";
            String orig = file.getOriginalFilename();
            if (orig != null && orig.contains(".")) {
                ext = orig.substring(orig.lastIndexOf(".")).toLowerCase();
            }
            java.util.Set<String> allowed = "avatars".equals(type) ? ALLOWED_AVATAR_EXT : ALLOWED_RESUME_EXT;
            if (!allowed.contains(ext)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported file type: " + ext);
            }

            Path targetDir = uploadDir.resolve(type).normalize();
            Files.createDirectories(targetDir);
            String filename = user.getId() + "-" + UUID.randomUUID() + ext;
            Path targetPath = targetDir.resolve(filename).normalize();
            if (!targetPath.startsWith(targetDir)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file path");
            }
            file.transferTo(targetPath);

            String relativeUrl = "/uploads/" + type + "/" + filename;
            if ("avatars".equals(type)) {
                profile.setAvatarUrl(relativeUrl);
            } else {
                profile.setResumeUrl(relativeUrl);
            }
            userProfileRepository.save(profile);
            return relativeUrl;
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store file");
        }
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = getAuthenticatedUser(email);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    private UserProfileResponse toResponse(User user, UserProfile profile) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getStatus(),
                user.isEmailVerified(),
                user.getRoles().stream().map(Role::getName).collect(Collectors.toSet()),
                profile.getHeadline(),
                profile.getBio(),
                profile.getPhone(),
                profile.getLocation(),
                profile.getAvatarUrl(),
                profile.getResumeUrl(),
                profile.getGithubUrl(),
                profile.getLinkedinUrl(),
                profile.getTechnicalSkills(),
                profile.getEducationDetails(),
                profile.getWorkExperience()
        );
    }
}
