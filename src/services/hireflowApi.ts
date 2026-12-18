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

// Phase 11: Production Operations, Billing, Onboarding, Support, Monitoring, Analytics & Privacy APIs
export interface SubscriptionPlanData {
  id: number;
  code: string;
  name: string;
  description: string;
  monthlyPriceCents: number;
  annualPriceCents: number;
  currency: string;
  maxUsers: number;
  maxJobs: number;
  maxCandidates: number;
  maxInterviewsPerMonth: number;
  maxAssessments: number;
  maxAiCalls: number;
  maxStorageMb: number;
  features: string;
  trialDays: number;
  active: boolean;
}

export interface OrganizationSubscriptionData {
  id: number;
  organizationId: number;
  organizationName: string;
  planCode: string;
  planName: string;
  status: string;
  billingCycle: string;
  trialEndsAt?: string;
  currentPeriodStart?: string;
  currentPeriodEnd?: string;
  gracePeriodEndsAt?: string;
  cancelAtPeriodEnd: boolean;
  maxUsers: number;
  maxJobs: number;
  maxCandidates: number;
  maxInterviewsPerMonth: number;
  maxAssessments: number;
  maxAiCalls: number;
  maxStorageMb: number;
  gatewayConfigured: boolean;
}

export interface UsageSummaryData {
  organizationId: number;
  periodMonth: string;
  planCode: string;
  activeJobs: number;
  maxJobs: number;
  recruiterSeats: number;
  maxUsers: number;
  candidateRecords: number;
  maxCandidates: number;
  monthlyInterviews: number;
  maxInterviewsPerMonth: number;
  codingAssessments: number;
  maxAssessments: number;
  aiCalls: number;
  maxAiCalls: number;
  storageMb: number;
  maxStorageMb: number;
}

export interface InvoiceData {
  id: number;
  invoiceNumber: string;
  organizationId: number;
  planCode: string;
  amountCents: number;
  currency: string;
  status: string;
  periodStart?: string;
  periodEnd?: string;
  dueAt?: string;
  paidAt?: string;
  lineItems?: string;
  createdAt: string;
}

export interface PaymentTransactionData {
  id: number;
  organizationId: number;
  planCode: string;
  amountCents: number;
  currency: string;
  status: string;
  provider: string;
  providerPaymentId?: string;
  idempotencyKey: string;
  verified: boolean;
  failureReason?: string;
  createdAt: string;
}

export interface OnboardingStatusData {
  hasOrganization: boolean;
  organizationId?: number;
  organizationName?: string;
  organizationSlug?: string;
  industry?: string;
  website?: string;
  companySize?: string;
  timezone: string;
  stagesConfig: string;
  completed: boolean;
  progressPercent: number;
  checklist: Array<{ key: string; label: string; done: boolean; actionPath: string }>;
}

export interface TeamInvitationData {
  id: number;
  organizationId: number;
  email: string;
  role: string;
  token: string;
  status: string;
  expiresAt: string;
  acceptedAt?: string;
  createdAt: string;
}

export interface OrgMemberData {
  id: number;
  userId: number;
  fullName: string;
  email: string;
  role: string;
  status: string;
  joinedAt: string;
}

export interface SupportTicketData {
  id: number;
  ticketNumber: string;
  organizationId: number;
  organizationName: string;
  createdByEmail?: string;
  assignedToEmail?: string;
  category: string;
  subject: string;
  description: string;
  priority: string;
  status: string;
  resolvedAt?: string;
  closedAt?: string;
  createdAt: string;
  updatedAt?: string;
}

export interface SupportMessageData {
  id: number;
  ticketId: number;
  senderEmail: string;
  messageBody: string;
  internalNote: boolean;
  attachmentName?: string;
  attachmentUrl?: string;
  attachmentSizeBytes?: number;
  createdAt: string;
}

export interface ServiceProbeData {
  serviceName: string;
  status: string;
  latencyMs: number;
  details: string;
  checkedAt: string;
}

export interface SystemHealthDashboardData {
  overallStatus: string;
  environment: string;
  releaseVersion: string;
  openIncidents: number;
  activeWebSocketConnections: number;
  activeInterviewRooms: number;
  jvm: {
    usedMemoryMb: number;
    maxMemoryMb: number;
    availableProcessors: number;
    systemLoadAverage: number;
    uptimeSeconds: number;
  };
  services: ServiceProbeData[];
  checkedAt: string;
}

export interface IncidentData {
  id: number;
  incidentKey: string;
  title: string;
  description: string;
  severity: string;
  status: string;
  ownerEmail?: string;
  customerImpact?: string;
  recoveryActions?: string;
  postIncidentReport?: string;
  resolvedAt?: string;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface ReleaseData {
  id: number;
  version: string;
  environment: string;
  gitSha?: string;
  status: string;
  smokeTestPassed: boolean;
  notes?: string;
  deployedBy: string;
  deployedAt: string;
}

export const subscriptionApi = {
  listPlans: async (): Promise<SubscriptionPlanData[]> => {
    const res = await apiClient.get('/subscriptions/plans');
    return res.data.data;
  },
  updatePlan: async (code: string, payload: Partial<SubscriptionPlanData>): Promise<SubscriptionPlanData> => {
    const res = await apiClient.put(`/subscriptions/plans/${code}`, payload);
    return res.data.data;
  },
  getCurrent: async (organizationId?: number): Promise<OrganizationSubscriptionData> => {
    const res = await apiClient.get('/subscriptions', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  startTrial: async (planCode: string, organizationId?: number): Promise<OrganizationSubscriptionData> => {
    const res = await apiClient.post('/subscriptions/trial', { planCode, organizationId });
    return res.data.data;
  },
  getUsage: async (organizationId?: number): Promise<UsageSummaryData> => {
    const res = await apiClient.get('/subscriptions/usage', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  cancel: async (organizationId?: number, immediate = false): Promise<OrganizationSubscriptionData> => {
    const res = await apiClient.post('/subscriptions/cancel', { organizationId, immediate });
    return res.data.data;
  },
};

export const billingApi = {
  checkout: async (payload: {
    organizationId?: number;
    planCode: string;
    billingCycle: string;
    idempotencyKey?: string;
  }) => {
    const res = await apiClient.post('/billing/checkout', payload);
    return res.data.data;
  },
  listInvoices: async (organizationId?: number): Promise<InvoiceData[]> => {
    const res = await apiClient.get('/billing/invoices', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  listTransactions: async (organizationId?: number): Promise<PaymentTransactionData[]> => {
    const res = await apiClient.get('/billing/transactions', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
};

export const onboardingApi = {
  registerOrganization: async (payload: {
    name: string;
    industry?: string;
    website?: string;
    companySize?: string;
    timezone?: string;
    initialPlanCode?: string;
  }): Promise<OnboardingStatusData> => {
    const res = await apiClient.post('/onboarding/register-organization', payload);
    return res.data.data;
  },
  getStatus: async (organizationId?: number): Promise<OnboardingStatusData> => {
    const res = await apiClient.get('/onboarding/status', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  updateSettings: async (payload: {
    organizationId?: number;
    industry?: string;
    website?: string;
    companySize?: string;
    timezone?: string;
    stagesConfig?: string;
  }): Promise<OnboardingStatusData> => {
    const res = await apiClient.put('/onboarding/settings', payload);
    return res.data.data;
  },
  complete: async (organizationId?: number): Promise<OnboardingStatusData> => {
    const res = await apiClient.post('/onboarding/complete', { organizationId });
    return res.data.data;
  },
  listMembers: async (organizationId?: number): Promise<OrgMemberData[]> => {
    const res = await apiClient.get('/onboarding/members', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  listInvitations: async (organizationId?: number): Promise<TeamInvitationData[]> => {
    const res = await apiClient.get('/onboarding/invitations', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  createInvitation: async (payload: { organizationId?: number; email: string; role: string }): Promise<TeamInvitationData> => {
    const res = await apiClient.post('/onboarding/invitations', payload);
    return res.data.data;
  },
  acceptInvitation: async (token: string): Promise<OrgMemberData> => {
    const res = await apiClient.post(`/onboarding/invitations/${encodeURIComponent(token)}/accept`);
    return res.data.data;
  },
  revokeInvitation: async (id: number): Promise<void> => {
    await apiClient.delete(`/onboarding/invitations/${id}`);
  },
};

export const supportApi = {
  listTickets: async (params?: { status?: string; priority?: string; search?: string }): Promise<SupportTicketData[]> => {
    const res = await apiClient.get('/support/tickets', { params });
    return res.data.data;
  },
  createTicket: async (payload: {
    organizationId?: number;
    category: string;
    subject: string;
    description: string;
    priority: string;
  }): Promise<SupportTicketData> => {
    const res = await apiClient.post('/support/tickets', payload);
    return res.data.data;
  },
  updateTicket: async (id: number, payload: { status?: string; priority?: string; assignedToEmail?: string }): Promise<SupportTicketData> => {
    const res = await apiClient.put(`/support/tickets/${id}`, payload);
    return res.data.data;
  },
  listMessages: async (ticketId: number): Promise<SupportMessageData[]> => {
    const res = await apiClient.get(`/support/tickets/${ticketId}/messages`);
    return res.data.data;
  },
  addMessage: async (ticketId: number, payload: { messageBody: string; internalNote?: boolean }): Promise<SupportMessageData> => {
    const res = await apiClient.post(`/support/tickets/${ticketId}/messages`, payload);
    return res.data.data;
  },
  uploadAttachment: async (ticketId: number, file: File, note?: string): Promise<SupportMessageData> => {
    const form = new FormData();
    form.append('file', file);
    if (note) form.append('note', note);
    const res = await apiClient.post(`/support/tickets/${ticketId}/attachments`, form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return res.data.data;
  },
  downloadAttachment: async (urlPath: string, fileName: string) => {
    const relative = urlPath.replace(/^\/api\/v1/, '');
    const res = await apiClient.get(relative, { responseType: 'blob' });
    const url = URL.createObjectURL(res.data);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    a.click();
    URL.revokeObjectURL(url);
  },
};

export const platformOpsApi = {
  getHealth: async (record = false): Promise<SystemHealthDashboardData> => {
    const res = await apiClient.get('/platform/health', { params: { record } });
    return res.data.data;
  },
  getMetrics: async () => {
    const res = await apiClient.get('/platform/metrics');
    return res.data.data;
  },
  listIncidents: async (): Promise<IncidentData[]> => {
    const res = await apiClient.get('/platform/incidents');
    return res.data.data;
  },
  createIncident: async (payload: { title: string; description: string; severity: string; customerImpact?: string }): Promise<IncidentData> => {
    const res = await apiClient.post('/platform/incidents', payload);
    return res.data.data;
  },
  updateIncident: async (id: number, payload: { status?: string; severity?: string; ownerEmail?: string; recoveryActions?: string; postIncidentReport?: string }): Promise<IncidentData> => {
    const res = await apiClient.put(`/platform/incidents/${id}`, payload);
    return res.data.data;
  },
  getIncidentEvents: async (id: number) => {
    const res = await apiClient.get(`/platform/incidents/${id}/events`);
    return res.data.data;
  },
  addIncidentEvent: async (id: number, payload: { eventType: string; notes: string }) => {
    const res = await apiClient.post(`/platform/incidents/${id}/events`, payload);
    return res.data.data;
  },
  listReleases: async (): Promise<ReleaseData[]> => {
    const res = await apiClient.get('/platform/releases');
    return res.data.data;
  },
  recordRelease: async (payload: { version: string; environment: string; gitSha?: string; notes?: string }): Promise<ReleaseData> => {
    const res = await apiClient.post('/platform/releases', payload);
    return res.data.data;
  },
  runSmokeTest: async (id: number): Promise<ReleaseData> => {
    const res = await apiClient.post(`/platform/releases/${id}/smoke-test`);
    return res.data.data;
  },
  rollbackRelease: async (id: number, reason: string): Promise<ReleaseData> => {
    const res = await apiClient.post(`/platform/releases/${id}/rollback`, { reason });
    return res.data.data;
  },
  getAnalytics: async (params?: { organizationId?: number; startDate?: string; endDate?: string }) => {
    const res = await apiClient.get('/platform/analytics', { params });
    return res.data.data;
  },
  getAdminOverview: async () => {
    const res = await apiClient.get('/platform/admin/overview');
    return res.data.data;
  },
  listAdminUsers: async () => {
    const res = await apiClient.get('/platform/admin/users');
    return res.data.data;
  },
  updateUserStatus: async (id: number, status: string) => {
    const res = await apiClient.put(`/platform/admin/users/${id}/status`, { status });
    return res.data.data;
  },
  listAdminOrganizations: async () => {
    const res = await apiClient.get('/platform/admin/organizations');
    return res.data.data;
  },
  updateOrgStatus: async (id: number, status: string) => {
    const res = await apiClient.put(`/platform/admin/organizations/${id}/status`, { status });
    return res.data.data;
  },
};

export const privacyApi = {
  listConsents: async () => {
    const res = await apiClient.get('/privacy/consents');
    return res.data.data;
  },
  recordConsent: async (payload: { consentType: string; policyVersion: string; accepted: boolean; organizationId?: number }) => {
    const res = await apiClient.post('/privacy/consents', payload);
    return res.data.data;
  },
  listExports: async () => {
    const res = await apiClient.get('/privacy/export-requests');
    return res.data.data;
  },
  requestExport: async (exportFormat = 'JSON', organizationId?: number) => {
    const res = await apiClient.post('/privacy/export-requests', { exportFormat, organizationId });
    return res.data.data;
  },
  downloadExport: async (id: number) => {
    const res = await apiClient.get(`/privacy/export-requests/${id}/download`, { responseType: 'blob' });
    const url = URL.createObjectURL(res.data);
    const a = document.createElement('a');
    a.href = url;
    a.download = `hireflow-data-export-${id}.json`;
    a.click();
    URL.revokeObjectURL(url);
  },
  listDeletions: async () => {
    const res = await apiClient.get('/privacy/deletion-requests');
    return res.data.data;
  },
  requestDeletion: async (payload: { confirmationPhrase: string; currentPassword: string; reason?: string }) => {
    const res = await apiClient.post('/privacy/deletion-requests', payload);
    return res.data.data;
  },
  executeDeletion: async (id: number) => {
    const res = await apiClient.post(`/privacy/deletion-requests/${id}/execute`);
    return res.data.data;
  },
  getRetention: async (organizationId?: number) => {
    const res = await apiClient.get('/privacy/retention', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  updateRetention: async (payload: {
    organizationId?: number;
    candidateRetentionDays: number;
    recordingRetentionDays: number;
    auditLogRetentionDays: number;
    legalHoldEnabled: boolean;
  }) => {
    const res = await apiClient.put('/privacy/retention', payload);
    return res.data.data;
  },
  getAccessHistory: async () => {
    const res = await apiClient.get('/privacy/access-history');
    return res.data.data;
  },
};

export interface CandidateApplicationData {
  id: number;
  jobId: number;
  jobTitle: string;
  organizationId: number;
  candidateId: number;
  candidateName: string;
  candidateEmail: string;
  stage: string;
  notes?: string;
  appliedAt: string;
  location?: string;
  skills?: string;
}

export const applicationsApi = {
  list: async (organizationId?: number): Promise<CandidateApplicationData[]> => {
    const res = await apiClient.get('/applications', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  apply: async (jobId: number, notes?: string) => {
    const res = await apiClient.post('/applications', { jobId, notes });
    return res.data.data;
  },
  updateStage: async (id: number, stage: string) => {
    const res = await apiClient.put(`/applications/${id}/stage`, { stage });
    return res.data.data;
  },
};

// Phase 12 Advanced AI Automation & Governance APIs
export interface ResumeParseDto {
  jobId: number;
  organizationId: number;
  candidateUserId?: number;
  fileName: string;
  fileSizeBytes: number;
  version: number;
  duplicateOfJobId?: number;
  status: string;
  fullName?: string;
  email?: string;
  phone?: string;
  location?: string;
  summary?: string;
  technicalSkills?: string;
  softSkills?: string;
  experienceYears?: number;
  workExperience?: string;
  education?: string;
  certifications?: string;
  projects?: string;
  languages?: string;
  achievements?: string;
  missingFields?: string;
  confidenceScore: number;
  recruiterCorrected: boolean;
  correctedByEmail?: string;
  modelUsed?: string;
  fallbackUsed?: boolean;
  createdAt: string;
}

export interface JdIntelligenceDto {
  executionId: number;
  title: string;
  department: string;
  location: string;
  suggestedDescription: string;
  extractedRequiredSkills: string[];
  extractedOptionalSkills: string[];
  responsibilities: string[];
  biasWarnings: Array<{ term: string; suggestion: string }>;
  ambiguityWarnings: string[];
  modelUsed: string;
  fallbackUsed: boolean;
}

export interface CandidateMatchDto {
  id: number;
  organizationId: number;
  jobId: number;
  jobTitle: string;
  candidateUserId?: number;
  parseJobId?: number;
  candidateLabel: string;
  matchScore: number;
  skillsOverlap?: string;
  skillsGap?: string;
  missingInformation?: string;
  relevantExperienceSummary?: string;
  explanation: string;
  mandatoryMet: boolean;
  humanReviewStatus: string;
  reviewedByEmail?: string;
  reviewedAt?: string;
  evidences: Array<{ signalType: string; signalName: string; matched: boolean; evidenceText: string; weight: number }>;
  updatedAt: string;
}

export interface PredictiveOverviewDto {
  organizationId: number;
  openJobs: number;
  totalApplications: number;
  activeInterviews: number;
  completedAiExecutions: number;
  completedWorkflows: number;
  estimatedAvgTimeToHireDays: number;
  predictedOfferConversionPercent: number;
  primaryBottleneckStage: string;
  interviewerWorkloadForecast: string;
  stageFunnel: Array<{ stage: string; count: number; sharePercent: number }>;
  statisticalInsights: string[];
  methodologyAndLimitations: string;
}

export const phase12AiApi = {
  uploadResume: async (file: File, organizationId?: number): Promise<ResumeParseDto> => {
    const form = new FormData();
    form.append('file', file);
    const res = await apiClient.post('/ai/resumes/upload', form, {
      params: organizationId ? { organizationId } : undefined,
    });
    return res.data.data;
  },
  parseResumeText: async (payload: { organizationId?: number; fileName?: string; rawText: string }): Promise<ResumeParseDto> => {
    const res = await apiClient.post('/ai/resumes/parse-text', payload);
    return res.data.data;
  },
  listResumes: async (organizationId?: number): Promise<ResumeParseDto[]> => {
    const res = await apiClient.get('/ai/resumes', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  correctResume: async (jobId: number, payload: Partial<ResumeParseDto>, organizationId?: number): Promise<ResumeParseDto> => {
    const res = await apiClient.put(`/ai/resumes/${jobId}/correction`, payload, {
      params: organizationId ? { organizationId } : undefined,
    });
    return res.data.data;
  },
  analyzeJd: async (payload: {
    organizationId?: number;
    title: string;
    department?: string;
    location?: string;
    experienceLevel?: string;
    requiredSkills?: string;
    optionalSkills?: string;
    existingDescription?: string;
  }): Promise<JdIntelligenceDto> => {
    const res = await apiClient.post('/ai/jobs/analyze', payload);
    return res.data.data;
  },
  approveJd: async (payload: {
    organizationId?: number;
    jobId?: number;
    title: string;
    department?: string;
    location?: string;
    employmentType?: string;
    description: string;
    vacancies?: number;
  }) => {
    const res = await apiClient.post('/ai/jobs/approve', payload);
    return res.data.data;
  },
  evaluateMatch: async (payload: { organizationId?: number; jobId: number; parseJobId: number }): Promise<CandidateMatchDto> => {
    const res = await apiClient.post('/ai/matching/evaluate', payload);
    return res.data.data;
  },
  recalculateMatches: async (jobId: number, organizationId?: number): Promise<CandidateMatchDto[]> => {
    const res = await apiClient.post(`/ai/matching/jobs/${jobId}/recalculate`, null, {
      params: organizationId ? { organizationId } : undefined,
    });
    return res.data.data;
  },
  listMatches: async (jobId?: number, organizationId?: number): Promise<CandidateMatchDto[]> => {
    const res = await apiClient.get('/ai/matching', {
      params: { ...(jobId ? { jobId } : {}), ...(organizationId ? { organizationId } : {}) },
    });
    return res.data.data;
  },
  reviewMatch: async (matchId: number, payload: { organizationId?: number; decisionStatus: string; notes?: string }): Promise<CandidateMatchDto> => {
    const res = await apiClient.put(`/ai/matching/${matchId}/review`, payload);
    return res.data.data;
  },
  semanticSearch: async (payload: { organizationId?: number; query: string; skills?: string[]; minExperienceYears?: number; location?: string; jobId?: number }) => {
    const res = await apiClient.post('/ai/candidates/search', payload);
    return res.data.data;
  },
  searchHistory: async (organizationId?: number) => {
    const res = await apiClient.get('/ai/candidates/search/history', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  generateInterviewPrep: async (payload: { organizationId?: number; interviewId: number; jobRole?: string; difficulty?: string; focusTopics?: string }) => {
    const res = await apiClient.post('/ai/interviews/preparation', payload);
    return res.data.data;
  },
  analyzeInterviewResponses: async (payload: { organizationId?: number; interviewId: number; candidateResponsesText: string }) => {
    const res = await apiClient.post('/ai/interviews/analysis', payload);
    return res.data.data;
  },
  draftCodingChallenge: async (payload: { organizationId?: number; topic: string; difficulty: string; targetRole: string }) => {
    const res = await apiClient.post('/ai/coding/draft', payload);
    return res.data.data;
  },
  assistOnCode: async (payload: { organizationId?: number; problemId?: number; submissionId?: number; language?: string; sourceCode?: string; mode?: string }) => {
    const res = await apiClient.post('/ai/coding/assist', payload);
    return res.data.data;
  },
  listWorkflows: async (organizationId?: number) => {
    const res = await apiClient.get('/ai/workflows', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  createWorkflow: async (payload: { organizationId?: number; name: string; triggerEvent: string; actionType: string; actionConfig?: string; requireHumanApproval: boolean; enabled: boolean }) => {
    const res = await apiClient.post('/ai/workflows', payload);
    return res.data.data;
  },
  toggleWorkflow: async (workflowId: number, enabled: boolean, organizationId?: number) => {
    const res = await apiClient.put(`/ai/workflows/${workflowId}/toggle`, { organizationId, enabled });
    return res.data.data;
  },
  triggerWorkflow: async (payload: { organizationId?: number; workflowId?: number; triggerEvent?: string; idempotencyKey?: string; loopDepth?: number; payloadSummary?: string }) => {
    const res = await apiClient.post('/ai/workflows/trigger', payload);
    return res.data.data;
  },
  approveWorkflowExecution: async (executionId: number, organizationId?: number) => {
    const res = await apiClient.post(`/ai/workflows/executions/${executionId}/approve`, null, {
      params: organizationId ? { organizationId } : undefined,
    });
    return res.data.data;
  },
  listWorkflowExecutions: async (organizationId?: number) => {
    const res = await apiClient.get('/ai/workflows/executions', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  listKnowledge: async (organizationId?: number) => {
    const res = await apiClient.get('/ai/copilot/knowledge', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  addKnowledge: async (payload: { organizationId?: number; title: string; category: string; content: string; approved: boolean }) => {
    const res = await apiClient.post('/ai/copilot/knowledge', payload);
    return res.data.data;
  },
  askCopilot: async (payload: { organizationId?: number; message: string }) => {
    const res = await apiClient.post('/ai/copilot/ask', payload);
    return res.data.data;
  },
  confirmCopilotAction: async (conversationId: number, organizationId?: number) => {
    const res = await apiClient.post(`/ai/copilot/${conversationId}/confirm`, null, {
      params: organizationId ? { organizationId } : undefined,
    });
    return res.data.data;
  },
  copilotHistory: async (organizationId?: number) => {
    const res = await apiClient.get('/ai/copilot/history', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
  getPredictiveOverview: async (organizationId?: number): Promise<PredictiveOverviewDto> => {
    const res = await apiClient.get('/ai/analytics/predictive', { params: organizationId ? { organizationId } : undefined });
    return res.data.data;
  },
};

export const aiAdminApi = {
  overview: async () => {
    const res = await apiClient.get('/admin/ai/overview');
    return res.data.data;
  },
  providers: async () => {
    const res = await apiClient.get('/admin/ai/providers');
    return res.data.data;
  },
  updateProvider: async (id: number, payload: { enabled: boolean; modelName: string; timeoutMs: number; maxRetries: number; priorityOrder: number }) => {
    const res = await apiClient.put(`/admin/ai/providers/${id}`, payload);
    return res.data.data;
  },
  models: async () => {
    const res = await apiClient.get('/admin/ai/models');
    return res.data.data;
  },
  prompts: async () => {
    const res = await apiClient.get('/admin/ai/prompts');
    return res.data.data;
  },
  promptVersions: async (id: number) => {
    const res = await apiClient.get(`/admin/ai/prompts/${id}/versions`);
    return res.data.data;
  },
  createPromptVersion: async (id: number, payload: { systemPrompt: string; userPromptTemplate: string; outputSchemaHint: string }) => {
    const res = await apiClient.post(`/admin/ai/prompts/${id}/versions`, payload);
    return res.data.data;
  },
  executions: async () => {
    const res = await apiClient.get('/admin/ai/executions');
    return res.data.data;
  },
  getLimits: async (organizationId: number) => {
    const res = await apiClient.get(`/admin/ai/limits/${organizationId}`);
    return res.data.data;
  },
  updateLimits: async (organizationId: number, payload: { aiEnabled: boolean; monthlyCallLimit: number; monthlyTokenLimit: number; allowExternalProvider: boolean; dataMinimizationEnabled: boolean }) => {
    const res = await apiClient.put(`/admin/ai/limits/${organizationId}`, payload);
    return res.data.data;
  },
  governanceEvents: async () => {
    const res = await apiClient.get('/admin/ai/governance-events');
    return res.data.data;
  },
  evaluations: async () => {
    const res = await apiClient.get('/admin/ai/evaluations');
    return res.data.data;
  },
  recordEvaluation: async (payload: { organizationId?: number; modelName: string; taskType: string; accuracyRating: number; fairnessCheckPassed: boolean; notes: string }) => {
    const res = await apiClient.post('/admin/ai/evaluations', payload);
    return res.data.data;
  },
};
