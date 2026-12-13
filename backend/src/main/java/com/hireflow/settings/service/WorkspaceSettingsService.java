package com.hireflow.settings.service;

import com.hireflow.auth.entity.User;
import com.hireflow.settings.entity.WorkspaceSettings;
import com.hireflow.settings.repository.WorkspaceSettingsRepository;
import com.hireflow.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceSettingsService {

    public record SettingsDto(
            String defaultLanguage,
            boolean emailNotifications,
            boolean assessmentAlerts,
            boolean interviewReminders,
            String profileVisibility,
            boolean showOnLeaderboard,
            boolean autoSaveCode,
            int editorFontSize,
            boolean interviewAutoJoinMuted
    ) {}

    private final WorkspaceSettingsRepository settingsRepository;
    private final UserService userService;

    public WorkspaceSettingsService(WorkspaceSettingsRepository settingsRepository, UserService userService) {
        this.settingsRepository = settingsRepository;
        this.userService = userService;
    }

    @Transactional
    public SettingsDto getSettings(String email) {
        User user = userService.getAuthenticatedUser(email);
        WorkspaceSettings s = settingsRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    WorkspaceSettings created = new WorkspaceSettings();
                    created.setUser(user);
                    return settingsRepository.save(created);
                });
        return toDto(s);
    }

    @Transactional
    public SettingsDto updateSettings(String email, SettingsDto request) {
        User user = userService.getAuthenticatedUser(email);
        WorkspaceSettings s = settingsRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    WorkspaceSettings created = new WorkspaceSettings();
                    created.setUser(user);
                    return created;
                });

        if (request.defaultLanguage() != null) s.setDefaultLanguage(request.defaultLanguage());
        s.setEmailNotifications(request.emailNotifications());
        s.setAssessmentAlerts(request.assessmentAlerts());
        s.setInterviewReminders(request.interviewReminders());
        if (request.profileVisibility() != null) s.setProfileVisibility(request.profileVisibility());
        s.setShowOnLeaderboard(request.showOnLeaderboard());
        s.setAutoSaveCode(request.autoSaveCode());
        if (request.editorFontSize() >= 10 && request.editorFontSize() <= 24) {
            s.setEditorFontSize(request.editorFontSize());
        }
        s.setInterviewAutoJoinMuted(request.interviewAutoJoinMuted());

        s = settingsRepository.save(s);
        return toDto(s);
    }

    private SettingsDto toDto(WorkspaceSettings s) {
        return new SettingsDto(
                s.getDefaultLanguage(),
                s.isEmailNotifications(),
                s.isAssessmentAlerts(),
                s.isInterviewReminders(),
                s.getProfileVisibility(),
                s.isShowOnLeaderboard(),
                s.isAutoSaveCode(),
                s.getEditorFontSize(),
                s.isInterviewAutoJoinMuted()
        );
    }
}
