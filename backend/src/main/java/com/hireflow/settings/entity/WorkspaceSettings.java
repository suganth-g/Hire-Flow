package com.hireflow.settings.entity;

import com.hireflow.auth.entity.User;
import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "workspace_settings")
public class WorkspaceSettings extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "default_language", nullable = false, length = 50)
    private String defaultLanguage = "Java";

    @Column(name = "email_notifications", nullable = false)
    private boolean emailNotifications = true;

    @Column(name = "assessment_alerts", nullable = false)
    private boolean assessmentAlerts = true;

    @Column(name = "interview_reminders", nullable = false)
    private boolean interviewReminders = true;

    @Column(name = "profile_visibility", nullable = false, length = 30)
    private String profileVisibility = "PRIVATE";

    @Column(name = "show_on_leaderboard", nullable = false)
    private boolean showOnLeaderboard = true;

    @Column(name = "auto_save_code", nullable = false)
    private boolean autoSaveCode = true;

    @Column(name = "editor_font_size", nullable = false)
    private int editorFontSize = 14;

    @Column(name = "interview_auto_join_muted", nullable = false)
    private boolean interviewAutoJoinMuted = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getDefaultLanguage() { return defaultLanguage; }
    public void setDefaultLanguage(String defaultLanguage) { this.defaultLanguage = defaultLanguage; }
    public boolean isEmailNotifications() { return emailNotifications; }
    public void setEmailNotifications(boolean emailNotifications) { this.emailNotifications = emailNotifications; }
    public boolean isAssessmentAlerts() { return assessmentAlerts; }
    public void setAssessmentAlerts(boolean assessmentAlerts) { this.assessmentAlerts = assessmentAlerts; }
    public boolean isInterviewReminders() { return interviewReminders; }
    public void setInterviewReminders(boolean interviewReminders) { this.interviewReminders = interviewReminders; }
    public String getProfileVisibility() { return profileVisibility; }
    public void setProfileVisibility(String profileVisibility) { this.profileVisibility = profileVisibility; }
    public boolean isShowOnLeaderboard() { return showOnLeaderboard; }
    public void setShowOnLeaderboard(boolean showOnLeaderboard) { this.showOnLeaderboard = showOnLeaderboard; }
    public boolean isAutoSaveCode() { return autoSaveCode; }
    public void setAutoSaveCode(boolean autoSaveCode) { this.autoSaveCode = autoSaveCode; }
    public int getEditorFontSize() { return editorFontSize; }
    public void setEditorFontSize(int editorFontSize) { this.editorFontSize = editorFontSize; }
    public boolean isInterviewAutoJoinMuted() { return interviewAutoJoinMuted; }
    public void setInterviewAutoJoinMuted(boolean interviewAutoJoinMuted) { this.interviewAutoJoinMuted = interviewAutoJoinMuted; }
}
