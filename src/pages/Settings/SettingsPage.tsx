import React, { useEffect, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { settingsApi, usersApi, type WorkspaceSettingsData } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import { Save, User, Sliders, Lock } from 'lucide-react';

export const SettingsPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const { data: profile } = useQuery({
    queryKey: ['user-profile'],
    queryFn: usersApi.getMe,
  });

  const { data: settings } = useQuery({
    queryKey: ['workspace-settings'],
    queryFn: settingsApi.get,
  });

  const [fullName, setFullName] = useState('');
  const [headline, setHeadline] = useState('');
  const [githubUrl, setGithubUrl] = useState('');
  const [linkedinUrl, setLinkedinUrl] = useState('');
  const [technicalSkills, setTechnicalSkills] = useState('');

  const [ws, setWs] = useState<WorkspaceSettingsData>({
    defaultLanguage: 'Java',
    emailNotifications: true,
    assessmentAlerts: true,
    interviewReminders: true,
    profileVisibility: 'PRIVATE',
    showOnLeaderboard: true,
    autoSaveCode: true,
    editorFontSize: 14,
    interviewAutoJoinMuted: true,
  });

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');

  useEffect(() => {
    if (profile) {
      setFullName(profile.fullName || '');
      setHeadline(profile.headline || '');
      setGithubUrl(profile.githubUrl || '');
      setLinkedinUrl(profile.linkedinUrl || '');
      setTechnicalSkills(profile.technicalSkills || '');
    }
  }, [profile]);

  useEffect(() => {
    if (settings) {
      setWs(settings);
    }
  }, [settings]);

  const profileMutation = useMutation({
    mutationFn: () =>
      usersApi.updateMe({ fullName, headline, githubUrl, linkedinUrl, technicalSkills }),
    onSuccess: () => {
      toast({ title: 'Profile updated successfully', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['user-profile'] });
    },
    onError: () => toast({ title: 'Failed to update profile', type: 'error' }),
  });

  const settingsMutation = useMutation({
    mutationFn: () => settingsApi.update(ws),
    onSuccess: () => {
      toast({ title: 'Workspace settings saved to database', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['workspace-settings'] });
    },
    onError: () => toast({ title: 'Failed to save settings', type: 'error' }),
  });

  const passwordMutation = useMutation({
    mutationFn: () => usersApi.changePassword(currentPassword, newPassword),
    onSuccess: () => {
      toast({ title: 'Password changed successfully', type: 'success' });
      setCurrentPassword('');
      setNewPassword('');
    },
    onError: () => toast({ title: 'Current password is incorrect', type: 'error' }),
  });

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold text-zinc-100">Settings &amp; Profile</h1>
        <p className="text-sm text-zinc-400 mt-1">
          Manage your profile, workspace preferences, notifications, and security
        </p>
      </div>

      {/* Profile Section */}
      <div className="p-6 rounded-xl bg-zinc-900/70 border border-zinc-800 space-y-4">
        <div className="flex items-center gap-2 text-zinc-100 font-semibold">
          <User className="w-5 h-5 text-indigo-400" />
          <h2>Profile Information</h2>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs text-zinc-400 mb-1">Full Name</label>
            <input
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              className="w-full px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
          </div>
          <div>
            <label className="block text-xs text-zinc-400 mb-1">Headline</label>
            <input
              type="text"
              value={headline}
              onChange={(e) => setHeadline(e.target.value)}
              placeholder="e.g. Full-Stack Software Engineer"
              className="w-full px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
          </div>
          <div>
            <label className="block text-xs text-zinc-400 mb-1">GitHub URL</label>
            <input
              type="url"
              value={githubUrl}
              onChange={(e) => setGithubUrl(e.target.value)}
              placeholder="https://github.com/username"
              className="w-full px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
          </div>
          <div>
            <label className="block text-xs text-zinc-400 mb-1">LinkedIn URL</label>
            <input
              type="url"
              value={linkedinUrl}
              onChange={(e) => setLinkedinUrl(e.target.value)}
              placeholder="https://linkedin.com/in/username"
              className="w-full px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
          </div>
          <div className="md:col-span-2">
            <label className="block text-xs text-zinc-400 mb-1">Technical Skills</label>
            <input
              type="text"
              value={technicalSkills}
              onChange={(e) => setTechnicalSkills(e.target.value)}
              placeholder="Java, Spring Boot, React, TypeScript, PostgreSQL"
              className="w-full px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            />
          </div>
        </div>
        <button
          onClick={() => profileMutation.mutate()}
          disabled={profileMutation.isPending}
          className="px-4 py-2 rounded-lg bg-indigo-600 hover:bg-indigo-500 text-sm font-medium text-white flex items-center gap-2"
        >
          <Save className="w-4 h-4" /> Save Profile
        </button>
      </div>

      {/* Workspace Preferences */}
      <div className="p-6 rounded-xl bg-zinc-900/70 border border-zinc-800 space-y-4">
        <div className="flex items-center gap-2 text-zinc-100 font-semibold">
          <Sliders className="w-5 h-5 text-indigo-400" />
          <h2>Workspace &amp; Notification Preferences</h2>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs text-zinc-400 mb-1">Default Programming Language</label>
            <select
              value={ws.defaultLanguage}
              onChange={(e) => setWs({ ...ws, defaultLanguage: e.target.value })}
              className="w-full px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            >
              {['Java', 'Python', 'C', 'C++', 'JavaScript'].map((l) => (
                <option key={l} value={l}>{l}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs text-zinc-400 mb-1">Profile Visibility</label>
            <select
              value={ws.profileVisibility}
              onChange={(e) => setWs({ ...ws, profileVisibility: e.target.value })}
              className="w-full px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
            >
              <option value="PRIVATE">Private</option>
              <option value="RECRUITERS">Recruiters Only</option>
              <option value="PUBLIC">Public</option>
            </select>
          </div>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm text-zinc-300">
          <label className="flex items-center gap-2">
            <input
              type="checkbox"
              checked={ws.emailNotifications}
              onChange={(e) => setWs({ ...ws, emailNotifications: e.target.checked })}
            />
            Email Notifications
          </label>
          <label className="flex items-center gap-2">
            <input
              type="checkbox"
              checked={ws.assessmentAlerts}
              onChange={(e) => setWs({ ...ws, assessmentAlerts: e.target.checked })}
            />
            Assessment Alerts
          </label>
          <label className="flex items-center gap-2">
            <input
              type="checkbox"
              checked={ws.interviewReminders}
              onChange={(e) => setWs({ ...ws, interviewReminders: e.target.checked })}
            />
            Interview Reminders
          </label>
          <label className="flex items-center gap-2">
            <input
              type="checkbox"
              checked={ws.showOnLeaderboard}
              onChange={(e) => setWs({ ...ws, showOnLeaderboard: e.target.checked })}
            />
            Show on Leaderboard
          </label>
        </div>
        <button
          onClick={() => settingsMutation.mutate()}
          disabled={settingsMutation.isPending}
          className="px-4 py-2 rounded-lg bg-indigo-600 hover:bg-indigo-500 text-sm font-medium text-white flex items-center gap-2"
        >
          <Save className="w-4 h-4" /> Save Workspace Settings
        </button>
      </div>

      {/* Password Change */}
      <div className="p-6 rounded-xl bg-zinc-900/70 border border-zinc-800 space-y-4">
        <div className="flex items-center gap-2 text-zinc-100 font-semibold">
          <Lock className="w-5 h-5 text-indigo-400" />
          <h2>Change Password</h2>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <input
            type="password"
            placeholder="Current Password"
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            className="px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
          />
          <input
            type="password"
            placeholder="New Password (min 8 chars)"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            className="px-3.5 py-2 rounded-lg bg-zinc-950 border border-zinc-800 text-sm text-zinc-100"
          />
        </div>
        <button
          onClick={() => passwordMutation.mutate()}
          disabled={!currentPassword || newPassword.length < 8 || passwordMutation.isPending}
          className="px-4 py-2 rounded-lg bg-zinc-800 hover:bg-zinc-700 disabled:opacity-50 text-sm font-medium text-zinc-100"
        >
          Update Password
        </button>
      </div>
    </div>
  );
};
