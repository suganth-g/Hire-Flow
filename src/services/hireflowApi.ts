import { apiClient } from './apiClient';

export interface UserProfileData {
  id: number;
  email: string;
  fullName: string;
  status: string;
  emailVerified: boolean;
  roles: string[];
  headline?: string;
  bio?: string;
  phone?: string;
  location?: string;
  avatarUrl?: string;
  resumeUrl?: string;
  githubUrl?: string;
  linkedinUrl?: string;
  technicalSkills?: string;
  educationDetails?: string;
  workExperience?: string;
}

export interface DashboardStatsData {
  totalAssessments: number;
  completedAssessments: number;
  pendingAssessments: number;
  averageScore: number;
  upcomingInterviews: number;
  completedInterviews: number;
  unreadNotifications: number;
  recentActivities: Array<{
    type: string;
    title: string;
    subtitle: string;
    timestamp: string;
  }>;
}

export interface AssessmentSummary {
  id: number;
  title: string;
  description: string;
  difficulty: string;
  topic: string;
  durationMinutes: number;
  supportedLanguages: string;
  status: string;
}

export interface AssessmentDetail extends AssessmentSummary {
  questions: Array<{
    id: number;
    title: string;
    description: string;
    inputExample?: string;
    outputExample?: string;
    constraints?: string;
    points: number;
    sampleTestCases: Array<{
      id: number;
      inputData: string;
      expectedOutput: string;
      sample: boolean;
    }>;
  }>;
}

export interface SubmissionRecord {
  id: number;
  assessmentId: number;
  assessmentTitle: string;
  questionId: number;
  language: string;
  status: string;
  score: number;
  passedCases: number;
  totalCases: number;
  executionTimeMs: number;
  timeSpentSeconds: number;
  createdAt: string;
}

export interface InterviewRecord {
  id: number;
  title: string;
  description?: string;
  roomId: string;
  scheduledAt: string;
  durationMinutes: number;
  status: string;
  meetingNotes?: string;
  participants: Array<{
    id: number;
    email: string;
    role: string;
    invitationStatus: string;
  }>;
  feedback: Array<{
    id: number;
    authorName: string;
    rating: number;
    technicalScore?: number;
    communicationScore?: number;
    comments: string;
    recommendation: string;
    createdAt: string;
  }>;
}

export interface WorkspaceSettingsData {
  defaultLanguage: string;
  emailNotifications: boolean;
  assessmentAlerts: boolean;
  interviewReminders: boolean;
  profileVisibility: string;
  showOnLeaderboard: boolean;
  autoSaveCode: boolean;
  editorFontSize: number;
  interviewAutoJoinMuted: boolean;
}

export interface NotificationRecord {
  id: number;
  title: string;
  message: string;
  type: string;
  read: boolean;
  referenceId?: string;
  createdAt: string;
}

export const usersApi = {
  getMe: async (): Promise<UserProfileData> => {
    const res = await apiClient.get('/users/me');
    return res.data.data;
  },
  updateMe: async (payload: Partial<UserProfileData>): Promise<UserProfileData> => {
    const res = await apiClient.put('/users/me', payload);
    return res.data.data;
  },
  uploadAvatar: async (file: File): Promise<{ avatarUrl: string }> => {
    const form = new FormData();
    form.append('file', file);
    const res = await apiClient.post('/users/me/avatar', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return res.data.data;
  },
  uploadResume: async (file: File): Promise<{ resumeUrl: string }> => {
    const form = new FormData();
    form.append('file', file);
    const res = await apiClient.post('/users/me/resume', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return res.data.data;
  },
  changePassword: async (currentPassword: string, newPassword: string): Promise<void> => {
    await apiClient.put('/users/me/password', { currentPassword, newPassword });
  },
};

export const dashboardApi = {
  getDashboard: async (): Promise<DashboardStatsData> => {
    const res = await apiClient.get('/dashboard');
    return res.data.data;
  },
};

export const assessmentsApi = {
  list: async (params?: { difficulty?: string; topic?: string; search?: string }): Promise<AssessmentSummary[]> => {
    const res = await apiClient.get('/assessments', { params });
    return res.data.data;
  },
  getById: async (id: number): Promise<AssessmentDetail> => {
    const res = await apiClient.get(`/assessments/${id}`);
    return res.data.data;
  },
  submitCode: async (
    assessmentId: number,
    payload: { questionId: number; language: string; sourceCode: string; timeSpentSeconds?: number }
  ): Promise<SubmissionRecord> => {
    const res = await apiClient.post(`/assessments/${assessmentId}/submissions`, payload);
    return res.data.data;
  },
  getHistory: async (): Promise<SubmissionRecord[]> => {
    const res = await apiClient.get('/submissions/history');
    return res.data.data;
  },
  getLeaderboard: async (): Promise<Array<{ userId: number; fullName: string; assessmentTitle: string; language: string; score: number; executionTimeMs: number }>> => {
    const res = await apiClient.get('/assessments/leaderboard');
    return res.data.data;
  },
};

export const interviewsApi = {
  list: async (status?: string): Promise<InterviewRecord[]> => {
    const res = await apiClient.get('/interviews', { params: status ? { status } : undefined });
    return res.data.data;
  },
  create: async (payload: {
    title: string;
    description?: string;
    scheduledAt: string;
    durationMinutes?: number;
    participants?: Array<{ email: string; role: string }>;
  }): Promise<InterviewRecord> => {
    const res = await apiClient.post('/interviews', payload);
    return res.data.data;
  },
  update: async (
    id: number,
    payload: Partial<{ title: string; description: string; scheduledAt: string; durationMinutes: number; status: string; meetingNotes: string }>
  ): Promise<InterviewRecord> => {
    const res = await apiClient.put(`/interviews/${id}`, payload);
    return res.data.data;
  },
  cancel: async (id: number): Promise<void> => {
    await apiClient.delete(`/interviews/${id}`);
  },
  addFeedback: async (
    id: number,
    payload: { rating: number; technicalScore?: number; communicationScore?: number; comments: string; recommendation?: string }
  ) => {
    const res = await apiClient.post(`/interviews/${id}/feedback`, payload);
    return res.data.data;
  },
};

export const settingsApi = {
  get: async (): Promise<WorkspaceSettingsData> => {
    const res = await apiClient.get('/settings');
    return res.data.data;
  },
  update: async (payload: WorkspaceSettingsData): Promise<WorkspaceSettingsData> => {
    const res = await apiClient.put('/settings', payload);
    return res.data.data;
  },
};

export const notificationsApi = {
  list: async (): Promise<NotificationRecord[]> => {
    const res = await apiClient.get('/notifications');
    return res.data.data;
  },
  unreadCount: async (): Promise<{ count: number }> => {
    const res = await apiClient.get('/notifications/unread-count');
    return res.data.data;
  },
  markRead: async (id: number): Promise<NotificationRecord> => {
    const res = await apiClient.put(`/notifications/${id}/read`);
    return res.data.data;
  },
};
