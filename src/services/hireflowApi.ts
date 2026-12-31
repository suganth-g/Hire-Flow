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

export interface DeveloperAccountDto {
  id: number;
  userId: number;
  organizationId?: number;
  displayName: string;
  companyName?: string;
  website?: string;
  contactEmail: string;
  bio?: string;
  status: string;
  sandboxEnabled: boolean;
}

export interface DeveloperApplicationDto {
  id: number;
  developerAccountId: number;
  organizationId: number;
  name: string;
  slug: string;
  description?: string;
  appType: string;
  status: string;
  scopes: string;
  homepageUrl?: string;
  webhookUrl?: string;
  reviewNotes?: string;
  createdAt: string;
}

export interface ApiKeyViewDto {
  id: number;
  organizationId: number;
  developerAppId?: number;
  name: string;
  keyPrefix: string;
  plaintextKeyOnce?: string;
  scopes: string;
  revoked: boolean;
  rateLimitPerMinute: number;
  lastUsedAt?: string;
  expiresAt?: string;
  createdAt: string;
}

export interface OAuthClientDto {
  id: number;
  developerAppId: number;
  organizationId: number;
  clientId: string;
  clientSecretPrefix: string;
  plaintextSecretOnce?: string;
  clientName: string;
  redirectUris: string[];
  allowedScopes: string[];
  pkceRequired: boolean;
  status: string;
  createdAt?: string;
}

export interface WebhookEndpointDto {
  id: number;
  organizationId: number;
  url: string;
  events: string[];
  secretHint: string;
  signingSecretOnce?: string;
  enabled: boolean;
  description?: string;
  failureCount: number;
  lastDeliveryAt?: string;
  lastStatusCode?: number;
  createdAt: string;
}

export interface WebhookDeliveryDto {
  id: number;
  webhookEndpointId: number;
  eventType: string;
  eventId: string;
  status: string;
  attemptCount: number;
  maxAttempts: number;
  responseStatus?: number;
  responseExcerpt?: string;
  errorMessage?: string;
  durationMs: number;
  createdAt: string;
}

export interface MarketplaceCatalogDto {
  id: number;
  integrationKey: string;
  name: string;
  category: string;
  description: string;
  supportedFeatures: string[];
  requiredScopes: string[];
  authType: string;
  setupInstructions: string;
  providerStatus: string;
  version: string;
  installed: boolean;
  connectionStatus: string;
  configSummary?: string;
  lastVerifiedAt?: string;
  lastError?: string;
}

export interface WhiteLabelConfigDto {
  id: number;
  organizationId: number;
  version: number;
  status: string;
  brandName: string;
  logoUrl?: string;
  faviconUrl?: string;
  primaryColor: string;
  secondaryColor: string;
  surfaceColor: string;
  textColor: string;
  loginHeadline?: string;
  loginSubheadline?: string;
  candidatePortalTitle?: string;
  emailHeaderText?: string;
  reportFooterText?: string;
  footerText?: string;
  publishedAt?: string;
  createdAt: string;
}

export interface CustomDomainDto {
  id: number;
  organizationId: number;
  domainName: string;
  verificationToken: string;
  verificationMethod: string;
  dnsVerified: boolean;
  tlsStatus: string;
  status: string;
  lastCheckedAt?: string;
  lastCheckDetails?: string;
}

export interface SsoConfigDto {
  id?: number;
  organizationId: number;
  providerType: string;
  displayName: string;
  issuerUri?: string;
  authorizationEndpoint?: string;
  tokenEndpoint?: string;
  jwksUri?: string;
  ssoLoginUrl?: string;
  entityId?: string;
  clientId?: string;
  clientSecretConfigured: boolean;
  certificateConfigured: boolean;
  verifiedDomain?: string;
  domainVerified: boolean;
  enforceSso: boolean;
  allowPasswordFallback: boolean;
  attributeMappingJson?: string;
  roleMappingJson?: string;
  status: string;
  verifiedAt?: string;
  lastError?: string;
}

export const ecosystemApi = {
  // Developer Portal
  getProfile: async (): Promise<DeveloperAccountDto> => (await apiClient.get('/developer/profile')).data.data,
  saveProfile: async (payload: { organizationId?: number; companyName?: string; website?: string; bio?: string }): Promise<DeveloperAccountDto> =>
    (await apiClient.post('/developer/profile', payload)).data.data,
  listApplications: async (organizationId?: number): Promise<DeveloperApplicationDto[]> =>
    (await apiClient.get('/developer/applications', { params: organizationId ? { organizationId } : undefined })).data.data,
  createApplication: async (payload: { organizationId?: number; name: string; description?: string; appType?: string; scopes?: string[]; homepageUrl?: string; webhookUrl?: string }): Promise<DeveloperApplicationDto> =>
    (await apiClient.post('/developer/applications', payload)).data.data,
  submitApplication: async (id: number): Promise<DeveloperApplicationDto> =>
    (await apiClient.post(`/developer/applications/${id}/submit`)).data.data,
  archiveApplication: async (id: number): Promise<DeveloperApplicationDto> =>
    (await apiClient.post(`/developer/applications/${id}/archive`)).data.data,

  // API Keys & Usage
  listApiKeys: async (organizationId?: number): Promise<ApiKeyViewDto[]> =>
    (await apiClient.get('/developer/api-keys', { params: organizationId ? { organizationId } : undefined })).data.data,
  createApiKey: async (payload: { organizationId?: number; developerAppId?: number; name: string; scopes: string[]; sandbox?: boolean; rateLimitPerMinute?: number; expiresInDays?: number }): Promise<ApiKeyViewDto> =>
    (await apiClient.post('/developer/api-keys', payload)).data.data,
  revokeApiKey: async (id: number): Promise<void> => {
    await apiClient.delete(`/developer/api-keys/${id}`);
  },
  getApiUsage: async (organizationId?: number) =>
    (await apiClient.get('/developer/api-usage', { params: organizationId ? { organizationId } : undefined })).data.data,

  // OAuth Clients
  listOAuthClients: async (organizationId?: number): Promise<OAuthClientDto[]> =>
    (await apiClient.get('/developer/oauth-clients', { params: organizationId ? { organizationId } : undefined })).data.data,
  createOAuthClient: async (payload: { organizationId?: number; developerAppId: number; clientName: string; redirectUris: string[]; allowedScopes: string[]; pkceRequired?: boolean }): Promise<OAuthClientDto> =>
    (await apiClient.post('/developer/oauth-clients', payload)).data.data,

  // Webhooks
  listWebhooks: async (organizationId?: number): Promise<WebhookEndpointDto[]> =>
    (await apiClient.get('/developer/webhooks', { params: organizationId ? { organizationId } : undefined })).data.data,
  createWebhook: async (payload: { organizationId?: number; developerAppId?: number; url: string; events: string[]; description?: string }): Promise<WebhookEndpointDto> =>
    (await apiClient.post('/developer/webhooks', payload)).data.data,
  toggleWebhook: async (id: number, enabled: boolean): Promise<WebhookEndpointDto> =>
    (await apiClient.put(`/developer/webhooks/${id}/toggle`, { enabled })).data.data,
  listWebhookDeliveries: async (id: number): Promise<WebhookDeliveryDto[]> =>
    (await apiClient.get(`/developer/webhooks/${id}/deliveries`)).data.data,
  testWebhook: async (id: number, eventType = 'job.updated'): Promise<WebhookDeliveryDto> =>
    (await apiClient.post(`/developer/webhooks/${id}/test`, { eventType })).data.data,
  replayWebhookDelivery: async (deliveryId: number): Promise<WebhookDeliveryDto> =>
    (await apiClient.post(`/developer/webhooks/deliveries/${deliveryId}/replay`)).data.data,

  // Public API OpenAPI Meta
  getPublicOpenApiSpec: async () => {
    const baseRoot = (apiClient.defaults.baseURL || '').replace(/\/api\/v1\/?$/, '');
    const res = await apiClient.get(`${baseRoot}/api/public/v2/meta/openapi`);
    return res.data.data;
  },

  // Integration Marketplace
  listMarketplace: async (category?: string): Promise<MarketplaceCatalogDto[]> =>
    (await apiClient.get('/marketplace/integrations', { params: category ? { category } : undefined })).data.data,
  installIntegration: async (payload: { organizationId?: number; integrationKey: string; endpointUrl?: string; credentialToken?: string; configSummary?: string; verifyNow?: boolean }): Promise<MarketplaceCatalogDto> =>
    (await apiClient.post('/marketplace/installations', payload)).data.data,
  disconnectIntegration: async (integrationKey: string): Promise<MarketplaceCatalogDto> =>
    (await apiClient.delete(`/marketplace/installations/${integrationKey}`)).data.data,
  triggerIntegrationWorkflow: async (payload: { organizationId?: number; integrationKey: string; eventType: string; payloadSummary?: string }) =>
    (await apiClient.post('/marketplace/workflows/trigger', payload)).data.data,

  // White-Label & Domains
  listBrandingVersions: async (): Promise<WhiteLabelConfigDto[]> =>
    (await apiClient.get('/enterprise/branding')).data.data,
  saveBrandingDraft: async (payload: Partial<WhiteLabelConfigDto>): Promise<WhiteLabelConfigDto> =>
    (await apiClient.post('/enterprise/branding', payload)).data.data,
  publishBranding: async (id: number): Promise<WhiteLabelConfigDto> =>
    (await apiClient.post(`/enterprise/branding/${id}/publish`)).data.data,
  rollbackBranding: async (id: number): Promise<WhiteLabelConfigDto> =>
    (await apiClient.post(`/enterprise/branding/${id}/rollback`)).data.data,
  listDomains: async (): Promise<CustomDomainDto[]> =>
    (await apiClient.get('/enterprise/domains')).data.data,
  registerDomain: async (domainName: string): Promise<CustomDomainDto> =>
    (await apiClient.post('/enterprise/domains', { domainName })).data.data,
  verifyDomain: async (id: number): Promise<CustomDomainDto> =>
    (await apiClient.post(`/enterprise/domains/${id}/verify`)).data.data,
  suspendDomain: async (id: number): Promise<CustomDomainDto> =>
    (await apiClient.post(`/enterprise/domains/${id}/suspend`)).data.data,

  // Enterprise SSO
  getSsoConfig: async (): Promise<SsoConfigDto> =>
    (await apiClient.get('/enterprise/sso')).data.data,
  saveSsoConfig: async (payload: Record<string, unknown>): Promise<SsoConfigDto> =>
    (await apiClient.put('/enterprise/sso', payload)).data.data,
  verifySsoConfig: async (activate = false): Promise<SsoConfigDto> =>
    (await apiClient.post('/enterprise/sso/verify', { activate })).data.data,

  // Partner Portal
  listPartners: async () => (await apiClient.get('/partners')).data.data,
  registerPartner: async (payload: { name: string; website?: string; contactEmail?: string; description?: string }) =>
    (await apiClient.post('/partners', payload)).data.data,
  submitPartnerApp: async (payload: { partnerOrgId: number; title: string; category: string; submissionNotes?: string }) =>
    (await apiClient.post('/partners/applications', payload)).data.data,

  // Admin Console
  getMarketplaceAdminDashboard: async () => (await apiClient.get('/admin/marketplace')).data.data,
  reviewDevApp: async (id: number, status: string, notes?: string) =>
    (await apiClient.put(`/admin/developers/applications/${id}/review`, { status, notes })).data.data,
  verifyPartner: async (id: number, verificationStatus: string, partnerTier?: string) =>
    (await apiClient.put(`/admin/partners/${id}/verify`, { verificationStatus, partnerTier })).data.data,
  reviewPartnerApp: async (id: number, status: string, notes?: string) =>
    (await apiClient.put(`/admin/partners/applications/${id}/review`, { status, notes })).data.data,
  toggleCatalogVisibility: async (id: number, published: boolean) =>
    (await apiClient.put(`/admin/integrations/${id}/visibility`, { published })).data.data,
};

// Phase 18: Recruitment Workflow Automation & Intelligent Hiring Operations
export type WorkflowNodeType =
  | 'START'
  | 'APPLICATION_RECEIVED'
  | 'RESUME_REVIEW'
  | 'ELIGIBILITY_CHECK'
  | 'RECRUITER_SCREENING'
  | 'CODING_ASSESSMENT'
  | 'TECHNICAL_INTERVIEW'
  | 'HR_INTERVIEW'
  | 'HIRING_MANAGER_REVIEW'
  | 'APPROVAL'
  | 'OFFER_PREPARATION'
  | 'MANUAL_DECISION'
  | 'NOTIFICATION'
  | 'END';

export interface WorkflowConditionRuleDto {
  field: string;
  operator: string;
  value: string;
}

export interface WorkflowNodeDto {
  id?: number;
  nodeKey: string;
  nodeType: WorkflowNodeType | string;
  label: string;
  description?: string;
  stageOrder: number;
  positionX: number;
  positionY: number;
  allowedRoles: string[];
  entryConditionsJson?: string;
  exitConditionsJson?: string;
  actionConfigJson?: string;
  slaHours: number;
  timeoutHours: number;
  maxRetries: number;
  requiresHumanDecision: boolean;
}

export interface WorkflowConnectionDto {
  id?: number;
  sourceNodeKey: string;
  targetNodeKey: string;
  conditionLabel?: string;
  conditionRuleJson?: string;
  priorityOrder: number;
}

export interface WorkflowVersionDto {
  id: number;
  versionNumber: number;
  status: string;
  changeNotes?: string;
  definitionChecksum?: string;
  valid: boolean;
  validationSummary?: string;
  publishedAt?: string;
  publishedByEmail?: string;
  nodes: WorkflowNodeDto[];
  connections: WorkflowConnectionDto[];
}

export interface WorkflowSummaryDto {
  id: number;
  organizationId: number;
  name: string;
  slug: string;
  description?: string;
  category: string;
  status: string;
  activeVersion: number;
  publishedVersion?: number;
  defaultJobType?: string;
  stageCount: number;
  ruleCount: number;
  executionCount: number;
  createdByEmail: string;
  updatedAt: string;
}

export interface WorkflowValidationDto {
  valid: boolean;
  errors: string[];
  warnings: string[];
  nodeCount: number;
  connectionCount: number;
}

export interface WorkflowDetailDto {
  summary: WorkflowSummaryDto;
  activeDraftOrVersion?: WorkflowVersionDto;
  versions: WorkflowVersionDto[];
  validation: WorkflowValidationDto;
}

export interface WorkflowRuleDto {
  id: number;
  organizationId: number;
  workflowId?: number;
  name: string;
  ruleCategory: string;
  triggerEvent: string;
  conditionField?: string;
  conditionOperator?: string;
  conditionValue?: string;
  actionType: string;
  actionConfigJson: string;
  requiresHumanApproval: boolean;
  priorityOrder: number;
  enabled: boolean;
  updatedAt: string;
}

export interface WorkflowExecutionStepDto {
  id: number;
  nodeKey: string;
  nodeType: string;
  nodeLabel: string;
  stepOrder: number;
  status: string;
  attemptCount: number;
  durationMs: number;
  dueAt?: string;
  startedAt?: string;
  completedAt?: string;
  inputSummary?: string;
  outputSummary?: string;
  errorMessage?: string;
}

export interface WorkflowExecutionDto {
  id: number;
  organizationId: number;
  workflowId: number;
  workflowName: string;
  workflowVersionId: number;
  versionNumber: number;
  applicationId?: number;
  interviewId?: number;
  assessmentId?: number;
  triggerEvent: string;
  idempotencyKey: string;
  currentNodeKey?: string;
  status: string;
  attemptCount: number;
  maxAttempts: number;
  lockOwner?: string;
  timeoutAt?: string;
  startedAt?: string;
  completedAt?: string;
  triggeredByEmail: string;
  errorMessage?: string;
  deadLetterReason?: string;
  deduplicated: boolean;
  steps: WorkflowExecutionStepDto[];
  createdAt: string;
}

export interface ApprovalLevelConfigDto {
  level: number;
  role: string;
  slaHours: number;
}

export interface ApprovalWorkflowDto {
  id: number;
  organizationId: number;
  name: string;
  approvalType: string;
  approvalMode: string;
  levels: ApprovalLevelConfigDto[];
  slaHours: number;
  allowDelegation: boolean;
  enabled: boolean;
  updatedAt: string;
}

export interface ApprovalDecisionDto {
  id: number;
  levelNumber: number;
  decision: string;
  actorEmail: string;
  actorRole: string;
  delegatedFromEmail?: string;
  comments?: string;
  rejectionReason?: string;
  decidedAt: string;
}

export interface ApprovalRequestDto {
  id: number;
  organizationId: number;
  approvalWorkflowId?: number;
  executionId?: number;
  applicationId?: number;
  approvalType: string;
  title: string;
  description?: string;
  requestedByEmail: string;
  targetResourceType: string;
  targetResourceId?: string;
  currentLevel: number;
  totalLevels: number;
  assignedRole: string;
  delegatedToEmail?: string;
  status: string;
  dueAt?: string;
  escalatedAt?: string;
  completedAt?: string;
  decisions: ApprovalDecisionDto[];
  createdAt: string;
}

export interface AssignmentOperationDto {
  id: number;
  organizationId: number;
  executionId?: number;
  applicationId?: number;
  assignmentType: string;
  interviewId?: number;
  assessmentId?: number;
  candidateEmail: string;
  panelEmails?: string;
  evaluatorEmail?: string;
  status: string;
  dueAt?: string;
  feedbackSubmitted: boolean;
  escalated: boolean;
  notes?: string;
  createdAt: string;
}

export interface AvailabilityCheckDto {
  email: string;
  registeredUser: boolean;
  hasAvailabilityWindows: boolean;
  hasConflictAtRequestedTime: boolean;
  detail: string;
}

export interface CommunicationTemplateDto {
  id: number;
  organizationId: number;
  templateKey: string;
  name: string;
  channel: string;
  category: string;
  subjectTemplate: string;
  bodyTemplate: string;
  allowedVariables: string;
  version: number;
  status: string;
  updatedAt: string;
}

export interface CommunicationDeliveryDto {
  id: number;
  organizationId: number;
  templateId?: number;
  executionId?: number;
  channel: string;
  recipientEmail: string;
  subjectRendered: string;
  bodyRendered: string;
  status: string;
  attemptCount: number;
  providerResponse?: string;
  errorMessage?: string;
  deliveredAt?: string;
  createdAt: string;
}

export interface EscalationPolicyDto {
  id: number;
  organizationId: number;
  name: string;
  targetType: string;
  slaHours: number;
  reminderIntervalHours: number;
  escalateToRole: string;
  escalateToEmail?: string;
  notifyChannels: string;
  enabled: boolean;
  updatedAt: string;
}

export interface EscalationHistoryDto {
  id: number;
  organizationId: number;
  policyId?: number;
  executionId?: number;
  targetType: string;
  targetId: string;
  targetLabel: string;
  dueAt?: string;
  overdueMinutes: number;
  escalatedToEmail: string;
  actionTaken: string;
  status: string;
  resolvedAt?: string;
  createdAt: string;
}

export interface WorkflowAnalyticsDto {
  activeWorkflows: number;
  draftWorkflows: number;
  totalExecutions: number;
  successfulExecutions: number;
  failedExecutions: number;
  deadLetterExecutions: number;
  pendingExecutions: number;
  automationFailureRatePercent: number;
  pendingApprovals: number;
  avgApprovalTurnaroundHours: number;
  overdueActionsCount: number;
  openEscalationsCount: number;
  stageMetrics: Array<{
    stageName: string;
    totalSteps: number;
    completedSteps: number;
    pendingOrWaiting: number;
    failedSteps: number;
    avgDurationMs: number;
  }>;
  candidateStageCounts: Record<string, number>;
  bottlenecks: string[];
}

export interface WorkflowAuditEventDto {
  id: number;
  organizationId: number;
  actorEmail: string;
  category: string;
  eventType: string;
  resourceType: string;
  resourceId?: string;
  severity: string;
  details: string;
  createdAt: string;
}

export const workflowOpsApi = {
  // Builder
  listWorkflows: async (status?: string, organizationId?: number): Promise<WorkflowSummaryDto[]> =>
    (await apiClient.get('/workflows', { params: { ...(status ? { status } : {}), ...(organizationId ? { organizationId } : {}) } })).data.data,
  getWorkflow: async (id: number, organizationId?: number): Promise<WorkflowDetailDto> =>
    (await apiClient.get(`/workflows/${id}`, { params: organizationId ? { organizationId } : undefined })).data.data,
  createWorkflow: async (payload: {
    organizationId?: number;
    name: string;
    description?: string;
    category?: string;
    defaultJobType?: string;
    nodes?: Array<Record<string, unknown>>;
    connections?: Array<Record<string, unknown>>;
  }): Promise<WorkflowDetailDto> => (await apiClient.post('/workflows', payload)).data.data,
  saveDraft: async (id: number, payload: {
    organizationId?: number;
    name?: string;
    description?: string;
    changeNotes?: string;
    nodes: Array<Record<string, unknown>>;
    connections: Array<Record<string, unknown>>;
  }): Promise<WorkflowDetailDto> => (await apiClient.put(`/workflows/${id}/draft`, payload)).data.data,
  publishWorkflow: async (id: number, payload?: { organizationId?: number; changeNotes?: string; activate?: boolean }): Promise<WorkflowDetailDto> =>
    (await apiClient.post(`/workflows/${id}/publish`, payload ?? {})).data.data,
  duplicateWorkflow: async (id: number, organizationId?: number): Promise<WorkflowDetailDto> =>
    (await apiClient.post(`/workflows/${id}/duplicate`, null, { params: organizationId ? { organizationId } : undefined })).data.data,
  updateStatus: async (id: number, status: string, organizationId?: number): Promise<WorkflowSummaryDto> =>
    (await apiClient.put(`/workflows/${id}/status`, { status, organizationId })).data.data,
  validatePreview: async (payload: { organizationId?: number; nodes: Array<Record<string, unknown>>; connections: Array<Record<string, unknown>> }): Promise<WorkflowValidationDto> =>
    (await apiClient.post('/workflows/validate-preview', payload)).data.data,

  // Rules
  listRules: async (organizationId?: number): Promise<WorkflowRuleDto[]> =>
    (await apiClient.get('/workflows/rules', { params: organizationId ? { organizationId } : undefined })).data.data,
  createRule: async (payload: {
    organizationId?: number;
    workflowId?: number;
    name: string;
    ruleCategory?: string;
    triggerEvent: string;
    conditionField?: string;
    conditionOperator?: string;
    conditionValue?: string;
    actionType: string;
    requiresHumanApproval?: boolean;
  }): Promise<WorkflowRuleDto> => (await apiClient.post('/workflows/rules', payload)).data.data,
  toggleRule: async (ruleId: number, enabled: boolean, organizationId?: number): Promise<WorkflowRuleDto> =>
    (await apiClient.put(`/workflows/rules/${ruleId}/toggle`, { enabled, organizationId })).data.data,

  // Executions
  listExecutions: async (status?: string, organizationId?: number): Promise<WorkflowExecutionDto[]> =>
    (await apiClient.get('/workflows/executions', { params: { ...(status ? { status } : {}), ...(organizationId ? { organizationId } : {}) } })).data.data,
  getExecution: async (id: number, organizationId?: number): Promise<WorkflowExecutionDto> =>
    (await apiClient.get(`/workflows/executions/${id}`, { params: organizationId ? { organizationId } : undefined })).data.data,
  triggerExecution: async (payload: {
    organizationId?: number;
    workflowId?: number;
    triggerEvent?: string;
    idempotencyKey?: string;
    simulateFailure?: boolean;
    simulateTimeout?: boolean;
  }): Promise<WorkflowExecutionDto> => (await apiClient.post('/workflows/executions/trigger', payload)).data.data,
  retryExecution: async (id: number, organizationId?: number): Promise<WorkflowExecutionDto> =>
    (await apiClient.post(`/workflows/executions/${id}/retry`, null, { params: organizationId ? { organizationId } : undefined })).data.data,
  cancelExecution: async (id: number, organizationId?: number): Promise<WorkflowExecutionDto> =>
    (await apiClient.post(`/workflows/executions/${id}/cancel`, null, { params: organizationId ? { organizationId } : undefined })).data.data,
  submitManualDecision: async (id: number, outcome: 'PROCEED' | 'HOLD' | 'REJECT', notes?: string, organizationId?: number): Promise<WorkflowExecutionDto> =>
    (await apiClient.post(`/workflows/executions/${id}/manual-decision`, { outcome, notes, organizationId })).data.data,

  // Approvals
  listApprovalChains: async (organizationId?: number): Promise<ApprovalWorkflowDto[]> =>
    (await apiClient.get('/workflows/approval-chains', { params: organizationId ? { organizationId } : undefined })).data.data,
  createApprovalChain: async (payload: {
    organizationId?: number;
    name: string;
    approvalType: string;
    approvalMode: string;
    levels: ApprovalLevelConfigDto[];
    slaHours?: number;
    allowDelegation?: boolean;
  }): Promise<ApprovalWorkflowDto> => (await apiClient.post('/workflows/approval-chains', payload)).data.data,
  listApprovalRequests: async (pendingOnly = false, organizationId?: number): Promise<ApprovalRequestDto[]> =>
    (await apiClient.get('/workflows/approval-requests', { params: { pendingOnly, ...(organizationId ? { organizationId } : {}) } })).data.data,
  createApprovalRequest: async (payload: {
    organizationId?: number;
    approvalWorkflowId?: number;
    approvalType: string;
    title: string;
    description?: string;
    targetResourceType?: string;
    targetResourceId?: string;
  }): Promise<ApprovalRequestDto> => (await apiClient.post('/workflows/approval-requests', payload)).data.data,
  decideApproval: async (id: number, payload: {
    organizationId?: number;
    decision: 'APPROVED' | 'REJECTED' | 'DELEGATED';
    comments?: string;
    rejectionReason?: string;
    delegateToEmail?: string;
  }): Promise<ApprovalRequestDto> => (await apiClient.post(`/workflows/approval-requests/${id}/decide`, payload)).data.data,

  // Interview & Assessment Operations
  listAssignments: async (organizationId?: number): Promise<AssignmentOperationDto[]> =>
    (await apiClient.get('/workflows/operations/assignments', { params: organizationId ? { organizationId } : undefined })).data.data,
  checkAvailability: async (emails: string[], requestedAt?: string, organizationId?: number): Promise<AvailabilityCheckDto[]> =>
    (await apiClient.post('/workflows/operations/availability', { emails, requestedAt, organizationId })).data.data,
  scheduleInterview: async (payload: {
    organizationId?: number;
    title: string;
    candidateEmail: string;
    panelEmails: string[];
    scheduledAt: string;
    durationMinutes?: number;
    feedbackSlaHours?: number;
  }): Promise<AssignmentOperationDto> => (await apiClient.post('/workflows/operations/schedule-interview', payload)).data.data,
  assignAssessment: async (payload: {
    organizationId?: number;
    assessmentId: number;
    candidateEmail: string;
    evaluatorEmail?: string;
    evaluationSlaHours?: number;
    notes?: string;
  }): Promise<AssignmentOperationDto> => (await apiClient.post('/workflows/operations/assign-assessment', payload)).data.data,
  refreshAssignment: async (id: number, organizationId?: number): Promise<AssignmentOperationDto> =>
    (await apiClient.post(`/workflows/operations/assignments/${id}/refresh`, null, { params: organizationId ? { organizationId } : undefined })).data.data,

  // Communication Templates & Deliveries
  listTemplates: async (organizationId?: number): Promise<CommunicationTemplateDto[]> =>
    (await apiClient.get('/workflows/templates', { params: organizationId ? { organizationId } : undefined })).data.data,
  saveTemplate: async (payload: {
    organizationId?: number;
    templateKey: string;
    name: string;
    channel: string;
    category: string;
    subjectTemplate: string;
    bodyTemplate: string;
    allowedVariables?: string[];
  }): Promise<CommunicationTemplateDto> => (await apiClient.post('/workflows/templates', payload)).data.data,
  previewTemplate: async (id: number, variables: Record<string, string>, organizationId?: number): Promise<Record<string, string>> =>
    (await apiClient.post(`/workflows/templates/${id}/preview`, variables, { params: organizationId ? { organizationId } : undefined })).data.data,
  dispatchTemplate: async (payload: {
    organizationId?: number;
    templateId?: number;
    templateKey?: string;
    recipientEmail: string;
    variables: Record<string, string>;
  }): Promise<CommunicationDeliveryDto> => (await apiClient.post('/workflows/templates/dispatch', payload)).data.data,
  listDeliveries: async (organizationId?: number): Promise<CommunicationDeliveryDto[]> =>
    (await apiClient.get('/workflows/deliveries', { params: organizationId ? { organizationId } : undefined })).data.data,
  retryDelivery: async (id: number, organizationId?: number): Promise<CommunicationDeliveryDto> =>
    (await apiClient.post(`/workflows/deliveries/${id}/retry`, null, { params: organizationId ? { organizationId } : undefined })).data.data,

  // SLA & Escalation
  listEscalationPolicies: async (organizationId?: number): Promise<EscalationPolicyDto[]> =>
    (await apiClient.get('/workflows/escalations/policies', { params: organizationId ? { organizationId } : undefined })).data.data,
  createEscalationPolicy: async (payload: {
    organizationId?: number;
    name: string;
    targetType: string;
    slaHours: number;
    reminderIntervalHours: number;
    escalateToRole: string;
    escalateToEmail: string;
    notifyChannels?: string;
  }): Promise<EscalationPolicyDto> => (await apiClient.post('/workflows/escalations/policies', payload)).data.data,
  listEscalationHistory: async (organizationId?: number): Promise<EscalationHistoryDto[]> =>
    (await apiClient.get('/workflows/escalations/history', { params: organizationId ? { organizationId } : undefined })).data.data,
  sweepSlas: async (organizationId?: number): Promise<EscalationHistoryDto[]> =>
    (await apiClient.post('/workflows/escalations/sweep', null, { params: organizationId ? { organizationId } : undefined })).data.data,
  resolveEscalation: async (id: number, organizationId?: number): Promise<EscalationHistoryDto> =>
    (await apiClient.post(`/workflows/escalations/${id}/resolve`, null, { params: organizationId ? { organizationId } : undefined })).data.data,

  // Analytics & Audit
  getAnalytics: async (organizationId?: number): Promise<WorkflowAnalyticsDto> =>
    (await apiClient.get('/workflows/analytics', { params: organizationId ? { organizationId } : undefined })).data.data,
  listAuditEvents: async (organizationId?: number): Promise<WorkflowAuditEventDto[]> =>
    (await apiClient.get('/workflows/audit-events', { params: organizationId ? { organizationId } : undefined })).data.data,
};

// Phase 19: Talent Acquisition CRM & Candidate Relationship Management
export interface PagedCrmResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CandidateCrmSummaryDto {
  id: number;
  organizationId: number;
  userId?: number;
  fullName: string;
  email: string;
  phone?: string;
  location?: string;
  headline?: string;
  skills?: string;
  experienceYears: number;
  availabilityStatus: string;
  interestLevel: string;
  primarySource: string;
  assignedRecruiterEmail?: string;
  engagementStatus: string;
  engagementScore: number;
  engagementSummary?: string;
  profileVisibility: string;
  tags: string[];
  duplicateWarning?: string;
  lastEngagedAt?: string;
  archivedAt?: string;
  updatedAt: string;
}

export interface TalentPoolSummaryDto {
  id: number;
  organizationId: number;
  name: string;
  category: string;
  customCategory: boolean;
  description?: string;
  tags?: string;
  visibility: string;
  allowedRoles: string[];
  ownerEmail: string;
  status: string;
  memberCount: number;
  updatedAt: string;
}

export interface TalentPoolMemberDto {
  membershipId: number;
  candidateProfileId: number;
  fullName: string;
  email: string;
  headline?: string;
  skills?: string;
  availabilityNote?: string;
  interestStatus: string;
  lastEngagedAt?: string;
}

export interface TalentPoolDetailDto {
  pool: TalentPoolSummaryDto;
  members: TalentPoolMemberDto[];
}

export interface CandidateSourceDto {
  id: number;
  candidateProfileId: number;
  sourceType: string;
  sourceName: string;
  campaignName?: string;
  referrerEmail?: string;
  conversionStage: string;
  notes?: string;
  createdAt: string;
}

export interface SourcePerformanceDto {
  sourceType: string;
  sourcedCount: number;
  appliedCount: number;
  interviewedCount: number;
  hiredCount: number;
  applicationConversionPercent: number;
  interviewConversionPercent: number;
  hireConversionPercent: number;
}

export interface EngagementEventDto {
  id: number;
  candidateProfileId: number;
  channel: string;
  direction: string;
  subject: string;
  messageExcerpt?: string;
  deliveryStatus: string;
  providerError?: string;
  actorEmail: string;
  occurredAt: string;
}

export interface CommunicationPrefDto {
  candidateProfileId: number;
  emailOptIn: boolean;
  inAppOptIn: boolean;
  campaignOptIn: boolean;
  preferredChannel: string;
  doNotContact: boolean;
  updatedByEmail?: string;
  updatedAt?: string;
}

export interface ConsentRecordDto {
  id: number;
  candidateProfileId: number;
  consentPurpose: string;
  granted: boolean;
  consentSource: string;
  notes?: string;
  recordedByEmail: string;
  recordedAt: string;
  withdrawnAt?: string;
}

export interface PrivacyRequestDto {
  id: number;
  candidateProfileId: number;
  candidateEmail: string;
  requestType: string;
  status: string;
  requestedByEmail: string;
  exportPayloadJson?: string;
  resolutionNotes?: string;
  processedByEmail?: string;
  completedAt?: string;
  createdAt: string;
}

export interface CandidateCrmDetailDto {
  profile: CandidateCrmSummaryDto;
  avatarUrl?: string;
  resumeUrl?: string;
  portfolioUrl?: string;
  linkedinUrl?: string;
  githubUrl?: string;
  currentCompany?: string;
  currentTitle?: string;
  workExperience?: string;
  education?: string;
  notes: Array<{ id: number; authorEmail: string; noteBody: string; visibility: string; createdAt: string }>;
  activities: Array<{ id: number; activityType: string; subject: string; details?: string; outcome?: string; actorEmail: string; occurredAt: string }>;
  relationships: Array<{ id: number; relatedResourceType: string; relatedResourceId: number; relationshipLabel: string; status: string; createdAt: string }>;
  sources: CandidateSourceDto[];
  talentPools: TalentPoolSummaryDto[];
  engagements: EngagementEventDto[];
  communicationPreferences: CommunicationPrefDto;
  consents: ConsentRecordDto[];
  tasks: RecruiterTaskDto[];
}

export interface RediscoveryMatchDto {
  resultId: number;
  candidateProfileId: number;
  candidateName: string;
  headline?: string;
  location?: string;
  experienceYears: number;
  availabilityStatus: string;
  interestLevel: string;
  relevanceScore: number;
  matchedSkills: string[];
  missingSkills: string[];
  missingInfoNote: string;
  evidenceExplanation: string;
  overrideStatus: string;
  overriddenByEmail?: string;
  overrideNotes?: string;
}

export interface SavedSearchDto {
  id: number;
  name: string;
  queryText?: string;
  skillsCsv?: string;
  minExperienceYears?: number;
  location?: string;
  jobId?: number;
  poolId?: number;
  createdByEmail: string;
  lastRunAt?: string;
  lastResultCount: number;
}

export interface RediscoveryResponseDto {
  savedSearchId?: number;
  matches: RediscoveryMatchDto[];
  recommendedPools: TalentPoolSummaryDto[];
}

export interface CampaignDto {
  id: number;
  organizationId: number;
  name: string;
  campaignType: string;
  objective?: string;
  status: string;
  targetPoolIds: number[];
  associatedJobIds: number[];
  assignedRecruiters: string[];
  memberCount: number;
  applicationsGenerated: number;
  interviewConversions: number;
  createdByEmail: string;
  updatedAt: string;
}

export interface ReferralDto {
  id: number;
  organizationId: number;
  candidateProfileId?: number;
  candidateName: string;
  candidateEmail: string;
  jobId?: number;
  jobTitle: string;
  referrerEmail: string;
  assignedRecruiterEmail?: string;
  referralStatus: string;
  comments?: string;
  confidentialFieldsRedacted: boolean;
  createdAt: string;
}

export interface ReferralDashboardDto {
  totalReferrals: number;
  pendingReferrals: number;
  underReviewReferrals: number;
  interviewStageReferrals: number;
  completedReferrals: number;
  referrals: ReferralDto[];
}

export interface RecruiterTaskDto {
  id: number;
  organizationId: number;
  candidateProfileId?: number;
  candidateName?: string;
  campaignId?: number;
  taskKind: string;
  title: string;
  description?: string;
  assignedToEmail: string;
  priority: string;
  status: string;
  dueAt?: string;
  reminderSent: boolean;
  completedAt?: string;
  createdAt: string;
}

export interface CrmAnalyticsDto {
  totalCandidateProfiles: number;
  activeCandidates: number;
  archivedCandidates: number;
  newCandidatesLast30Days: number;
  totalTalentPools: number;
  activeCampaigns: number;
  totalReferrals: number;
  openTasksCount: number;
  completedTasksCount: number;
  consentWithdrawnCount: number;
  candidatesBySource: Record<string, number>;
  candidatesByPool: Record<string, number>;
  topSkillsCount: Record<string, number>;
  deliveryStatusCounts: Record<string, number>;
  referralStatusCounts: Record<string, number>;
  sourceConversionFunnel: SourcePerformanceDto[];
  recruiterWorkload: Array<{ recruiterEmail: string; assignedCandidates: number; openTasks: number; completedTasks: number }>;
  generatedAt: string;
}

export const crmApi = {
  // Candidate CRM
  listCandidates: async (params?: {
    search?: string; status?: string; source?: string; page?: number; size?: number; sortDir?: string; organizationId?: number;
  }): Promise<PagedCrmResult<CandidateCrmSummaryDto>> =>
    (await apiClient.get('/crm/candidates', { params })).data.data,
  createCandidate: async (payload: Record<string, unknown>): Promise<CandidateCrmSummaryDto> =>
    (await apiClient.post('/crm/candidates', payload)).data.data,
  getCandidateDetail: async (id: number, organizationId?: number): Promise<CandidateCrmDetailDto> =>
    (await apiClient.get(`/crm/candidates/${id}`, { params: organizationId ? { organizationId } : undefined })).data.data,
  updateCandidate: async (id: number, payload: Record<string, unknown>): Promise<CandidateCrmSummaryDto> =>
    (await apiClient.put(`/crm/candidates/${id}`, payload)).data.data,
  archiveCandidate: async (id: number, organizationId?: number): Promise<CandidateCrmSummaryDto> =>
    (await apiClient.post(`/crm/candidates/${id}/archive`, null, { params: organizationId ? { organizationId } : undefined })).data.data,
  restoreCandidate: async (id: number, organizationId?: number): Promise<CandidateCrmSummaryDto> =>
    (await apiClient.post(`/crm/candidates/${id}/restore`, null, { params: organizationId ? { organizationId } : undefined })).data.data,
  addTag: async (id: number, tagName: string, organizationId?: number): Promise<string[]> =>
    (await apiClient.post(`/crm/candidates/${id}/tags`, { tagName, organizationId })).data.data,
  addNote: async (id: number, noteBody: string, visibility = 'TEAM', organizationId?: number) =>
    (await apiClient.post(`/crm/candidates/${id}/notes`, { noteBody, visibility, organizationId })).data.data,
  addActivity: async (id: number, payload: { activityType: string; subject: string; details?: string; outcome?: string; organizationId?: number }) =>
    (await apiClient.post(`/crm/candidates/${id}/activities`, payload)).data.data,
  linkJob: async (id: number, jobId: number, notes?: string, organizationId?: number) =>
    (await apiClient.post(`/crm/candidates/${id}/link-job`, { jobId, notes, organizationId })).data.data,

  // Talent Pools & Sourcing
  listPools: async (params?: { search?: string; category?: string; organizationId?: number }): Promise<TalentPoolSummaryDto[]> =>
    (await apiClient.get('/crm/pools', { params })).data.data,
  createPool: async (payload: Record<string, unknown>): Promise<TalentPoolSummaryDto> =>
    (await apiClient.post('/crm/pools', payload)).data.data,
  updatePool: async (poolId: number, payload: Record<string, unknown>): Promise<TalentPoolSummaryDto> =>
    (await apiClient.put(`/crm/pools/${poolId}`, payload)).data.data,
  archivePool: async (poolId: number, organizationId?: number): Promise<TalentPoolSummaryDto> =>
    (await apiClient.post(`/crm/pools/${poolId}/archive`, null, { params: organizationId ? { organizationId } : undefined })).data.data,
  getPoolDetail: async (poolId: number, organizationId?: number): Promise<TalentPoolDetailDto> =>
    (await apiClient.get(`/crm/pools/${poolId}`, { params: organizationId ? { organizationId } : undefined })).data.data,
  assignPoolMembers: async (poolId: number, payload: { candidateProfileIds: number[]; availabilityNote?: string; interestStatus?: string; organizationId?: number }): Promise<TalentPoolDetailDto> =>
    (await apiClient.post(`/crm/pools/${poolId}/members`, payload)).data.data,
  removePoolMember: async (poolId: number, candidateProfileId: number, organizationId?: number) =>
    (await apiClient.delete(`/crm/pools/${poolId}/members/${candidateProfileId}`, { params: organizationId ? { organizationId } : undefined })).data.data,
  listSources: async (organizationId?: number): Promise<CandidateSourceDto[]> =>
    (await apiClient.get('/crm/sources', { params: organizationId ? { organizationId } : undefined })).data.data,
  recordSource: async (payload: Record<string, unknown>): Promise<CandidateSourceDto> =>
    (await apiClient.post('/crm/sources', payload)).data.data,
  getSourcePerformance: async (organizationId?: number): Promise<SourcePerformanceDto[]> =>
    (await apiClient.get('/crm/sources/performance', { params: organizationId ? { organizationId } : undefined })).data.data,

  // Engagement & Privacy
  listEngagement: async (candidateProfileId?: number, organizationId?: number): Promise<EngagementEventDto[]> =>
    (await apiClient.get('/crm/engagement/timeline', { params: { ...(candidateProfileId ? { candidateProfileId } : {}), ...(organizationId ? { organizationId } : {}) } })).data.data,
  sendOutreach: async (payload: { candidateProfileId: number; channel: string; templateKey?: string; subject: string; message: string; campaignMessage?: boolean; organizationId?: number }): Promise<EngagementEventDto> =>
    (await apiClient.post('/crm/engagement/send', payload)).data.data,
  logManualInteraction: async (payload: { candidateProfileId: number; channel: string; direction: string; subject: string; messageExcerpt: string; organizationId?: number }): Promise<EngagementEventDto> =>
    (await apiClient.post('/crm/engagement/manual', payload)).data.data,
  updatePreferences: async (candidateProfileId: number, payload: Record<string, unknown>): Promise<CommunicationPrefDto> =>
    (await apiClient.put(`/crm/privacy/candidates/${candidateProfileId}/preferences`, payload)).data.data,
  recordConsent: async (payload: { candidateProfileId: number; consentPurpose: string; granted: boolean; notes?: string; consentSource?: string; organizationId?: number }): Promise<ConsentRecordDto> =>
    (await apiClient.post('/crm/privacy/consents', payload)).data.data,
  listPrivacyRequests: async (organizationId?: number): Promise<PrivacyRequestDto[]> =>
    (await apiClient.get('/crm/privacy/requests', { params: organizationId ? { organizationId } : undefined })).data.data,
  submitPrivacyRequest: async (payload: { candidateProfileId: number; requestType: string; notes?: string; organizationId?: number }): Promise<PrivacyRequestDto> =>
    (await apiClient.post('/crm/privacy/requests', payload)).data.data,

  // Rediscovery
  searchRediscovery: async (payload: Record<string, unknown>): Promise<RediscoveryResponseDto> =>
    (await apiClient.post('/crm/rediscovery/search', payload)).data.data,
  overrideRediscovery: async (resultId: number, overrideStatus: string, notes?: string, organizationId?: number): Promise<RediscoveryMatchDto> =>
    (await apiClient.post(`/crm/rediscovery/results/${resultId}/override`, { overrideStatus, notes, organizationId })).data.data,
  listSavedSearches: async (organizationId?: number): Promise<SavedSearchDto[]> =>
    (await apiClient.get('/crm/rediscovery/saved-searches', { params: organizationId ? { organizationId } : undefined })).data.data,
  rerunSavedSearch: async (id: number, organizationId?: number): Promise<RediscoveryResponseDto> =>
    (await apiClient.post(`/crm/rediscovery/saved-searches/${id}/rerun`, null, { params: organizationId ? { organizationId } : undefined })).data.data,

  // Campaigns, Referrals, Tasks & Analytics
  listCampaigns: async (organizationId?: number): Promise<CampaignDto[]> =>
    (await apiClient.get('/crm/campaigns', { params: organizationId ? { organizationId } : undefined })).data.data,
  createCampaign: async (payload: Record<string, unknown>): Promise<CampaignDto> =>
    (await apiClient.post('/crm/campaigns', payload)).data.data,
  updateCampaignStatus: async (id: number, status: string, organizationId?: number): Promise<CampaignDto> =>
    (await apiClient.put(`/crm/campaigns/${id}/status`, { status, organizationId })).data.data,
  dispatchCampaignOutreach: async (id: number, payload: { candidateProfileIds: number[]; channel: string; subject: string; message: string; organizationId?: number }) =>
    (await apiClient.post(`/crm/campaigns/${id}/outreach`, payload)).data.data,
  getReferralDashboard: async (organizationId?: number): Promise<ReferralDashboardDto> =>
    (await apiClient.get('/crm/referrals', { params: organizationId ? { organizationId } : undefined })).data.data,
  submitReferral: async (payload: Record<string, unknown>): Promise<ReferralDto> =>
    (await apiClient.post('/crm/referrals', payload)).data.data,
  updateReferralStatus: async (id: number, referralStatus: string, assignedRecruiterEmail?: string, organizationId?: number): Promise<ReferralDto> =>
    (await apiClient.put(`/crm/referrals/${id}/status`, { referralStatus, assignedRecruiterEmail, organizationId })).data.data,
  listTasks: async (params?: { status?: string; assigneeEmail?: string; organizationId?: number }): Promise<RecruiterTaskDto[]> =>
    (await apiClient.get('/crm/tasks', { params })).data.data,
  createTask: async (payload: Record<string, unknown>): Promise<RecruiterTaskDto> =>
    (await apiClient.post('/crm/tasks', payload)).data.data,
  completeTask: async (id: number, organizationId?: number): Promise<RecruiterTaskDto> =>
    (await apiClient.post(`/crm/tasks/${id}/complete`, null, { params: organizationId ? { organizationId } : undefined })).data.data,
  getAnalytics: async (organizationId?: number): Promise<CrmAnalyticsDto> =>
    (await apiClient.get('/crm/analytics', { params: organizationId ? { organizationId } : undefined })).data.data,
  listAuditEvents: async (organizationId?: number) =>
    (await apiClient.get('/crm/audit-events', { params: organizationId ? { organizationId } : undefined })).data.data,
};
