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

// Phase 3 Coding Engine APIs
export interface CodingLanguageDto {
  id: number;
  name: string;
  monacoId: string;
  version: string;
  defaultTemplate: string;
  timeLimitMs: number;
  memoryLimitKb: number;
}

export interface CodingProblemSummary {
  id: number;
  slug: string;
  title: string;
  difficulty: string;
  topics: string[];
  timeLimitMs: number;
  memoryLimitKb: number;
}

export interface CodingProblemDetail extends CodingProblemSummary {
  description: string;
  constraints?: string;
  inputFormat?: string;
  outputFormat?: string;
  examples?: string;
  hints?: string;
  editorial?: string;
  timeComplexity?: string;
  spaceComplexity?: string;
  publicTestCases: Array<{
    id: number;
    inputData: string;
    expectedOutput: string;
    isPublic: boolean;
  }>;
}

export interface CodeExecutionOutcome {
  status: string;
  stdout: string;
  stderr: string;
  compileOutput?: string;
  executionTimeMs: number;
  memoryUsedKb: number;
}

export interface CodeSubmissionResult {
  id: number;
  problemId: number;
  problemTitle: string;
  languageName: string;
  verdict: string;
  score: number;
  passedCases: number;
  totalCases: number;
  executionTimeMs: number;
  memoryUsedKb: number;
  compileOutput?: string;
  stderr?: string;
  createdAt: string;
}

export const codingApi = {
  getLanguages: async (): Promise<CodingLanguageDto[]> => {
    const res = await apiClient.get('/coding/languages');
    return res.data.data;
  },
  listProblems: async (params?: { difficulty?: string; topic?: string; search?: string }): Promise<CodingProblemSummary[]> => {
    const res = await apiClient.get('/coding/problems', { params });
    return res.data.data;
  },
  getProblem: async (id: number): Promise<CodingProblemDetail> => {
    const res = await apiClient.get(`/coding/problems/${id}`);
    return res.data.data;
  },
  runCode: async (problemId: number, payload: { languageId: number; sourceCode: string; customInput?: string }): Promise<CodeExecutionOutcome> => {
    const res = await apiClient.post(`/coding/problems/${problemId}/run`, payload);
    return res.data.data;
  },
  submitCode: async (problemId: number, payload: { languageId: number; sourceCode: string }): Promise<CodeSubmissionResult> => {
    const res = await apiClient.post(`/coding/problems/${problemId}/submit`, payload);
    return res.data.data;
  },
  getSubmissions: async (): Promise<CodeSubmissionResult[]> => {
    const res = await apiClient.get('/coding/submissions');
    return res.data.data;
  },
  listContests: async () => {
    const res = await apiClient.get('/coding/contests');
    return res.data.data;
  },
  registerContest: async (id: number) => {
    await apiClient.post(`/coding/contests/${id}/register`);
  },
  getLeaderboard: async () => {
    const res = await apiClient.get('/coding/leaderboard');
    return res.data.data;
  },
  getAnalytics: async () => {
    const res = await apiClient.get('/coding/analytics');
    return res.data.data;
  },
};

// Phase 4 Real-Time Interview APIs
export interface RoomTokenData {
  token: string;
  livekitUrl: string;
  roomCode: string;
  participantName: string;
}

export interface ChatMessageData {
  id: number;
  senderName: string;
  senderEmail: string;
  content: string;
  messageType: string;
  createdAt: string;
}

export const realtimeApi = {
  createRoom: async (interviewId: number, type = 'TECHNICAL') => {
    const res = await apiClient.post(`/interviews/${interviewId}/rooms?type=${type}`);
    return res.data.data;
  },
  joinRoom: async (roomCode: string) => {
    const res = await apiClient.post(`/interviews/rooms/${roomCode}/join`);
    return res.data.data;
  },
  leaveRoom: async (roomCode: string) => {
    await apiClient.post(`/interviews/rooms/${roomCode}/leave`);
  },
  getRoomToken: async (roomCode: string): Promise<RoomTokenData> => {
    const res = await apiClient.get(`/interviews/rooms/${roomCode}/token`);
    return res.data.data;
  },
  getMessages: async (interviewId: number): Promise<ChatMessageData[]> => {
    const res = await apiClient.get(`/interviews/${interviewId}/messages`);
    return res.data.data;
  },
  sendMessage: async (interviewId: number, content: string): Promise<ChatMessageData> => {
    const res = await apiClient.post(`/interviews/${interviewId}/messages`, { content, messageType: 'TEXT' });
    return res.data.data;
  },
  setRecordingConsent: async (interviewId: number, consented: boolean) => {
    await apiClient.post(`/interviews/${interviewId}/recordings/consent`, { consented });
  },
  startRecording: async (interviewId: number) => {
    const res = await apiClient.post(`/interviews/${interviewId}/recordings`);
    return res.data.data;
  },
  submitScorecard: async (
    interviewId: number,
    payload: { overallScore: number; recommendation: string; strengths: string; weaknesses: string; writtenFeedback: string }
  ) => {
    const res = await apiClient.post(`/interviews/${interviewId}/scorecards`, payload);
    return res.data.data;
  },
};

// Phase 5 AI Intelligence APIs
export interface AiGeneratedQuestionData {
  id: number;
  jobRole: string;
  topic: string;
  difficulty: string;
  title: string;
  description: string;
  expectedAnswer: string;
  evaluationRubric: string;
  createdAt: string;
}

export const aiApi = {
  getStatus: async (): Promise<{ configured: boolean; provider: string }> => {
    const res = await apiClient.get('/ai/status');
    return res.data.data;
  },
  generateSummary: async (interviewId: number) => {
    const res = await apiClient.post(`/ai/interviews/${interviewId}/summary`);
    return res.data.data;
  },
  analyzeSubmission: async (submissionId: number) => {
    const res = await apiClient.post(`/ai/submissions/${submissionId}/analysis`);
    return res.data.data;
  },
  generateQuestion: async (payload: { jobRole: string; topic: string; difficulty: string; language: string }): Promise<AiGeneratedQuestionData> => {
    const res = await apiClient.post('/ai/questions/generate', payload);
    return res.data.data;
  },
  listQuestions: async (): Promise<AiGeneratedQuestionData[]> => {
    const res = await apiClient.get('/ai/questions');
    return res.data.data;
  },
};

// Phase 6 & Phase 7 APIs
export const analyticsPhase6Api = {
  getDashboard: async () => {
    const res = await apiClient.get('/analytics/dashboard');
    return res.data.data;
  },
  getFunnel: async () => {
    const res = await apiClient.get('/analytics/recruitment/funnel');
    return res.data.data;
  },
  getForecasts: async () => {
    const res = await apiClient.get('/analytics/forecasts');
    return res.data.data;
  },
  listRecommendations: async () => {
    const res = await apiClient.get('/analytics/recommendations');
    return res.data.data;
  },
  generateRecommendation: async () => {
    const res = await apiClient.post('/analytics/recommendations/generate');
    return res.data.data;
  },
  updateRecommendationStatus: async (id: number, status: string) => {
    const res = await apiClient.put(`/analytics/recommendations/${id}/status`, { status });
    return res.data.data;
  },
};

export const enterpriseApi = {
  listOrganizations: async () => {
    const res = await apiClient.get('/organizations');
    return res.data.data;
  },
  listJobs: async (organizationId = 1) => {
    const res = await apiClient.get(`/jobs?organizationId=${organizationId}`);
    return res.data.data;
  },
  createJob: async (payload: { title: string; description: string; department?: string; location?: string }) => {
    const res = await apiClient.post('/jobs', payload);
    return res.data.data;
  },
  listAuditLogs: async () => {
    const res = await apiClient.get('/audit-logs');
    return res.data.data;
  },
};
