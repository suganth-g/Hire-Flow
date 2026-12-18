import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { AppLayout } from '@/components/layout/AppLayout';
import { ProtectedRoute } from '@/routes/ProtectedRoute';
import { LoginPage } from '@/pages/Auth/LoginPage';
import { RegisterPage } from '@/pages/Auth/RegisterPage';
import { DashboardPage } from '@/pages/Dashboard/DashboardPage';
import { CandidatesPage } from '@/pages/Candidates/CandidatesPage';
import { JobsPage } from '@/pages/Jobs/JobsPage';
import { ApplicationsPage } from '@/pages/Recruitment/ApplicationsPage';
import { PipelinePage } from '@/pages/Recruitment/PipelinePage';
import { CodingAssessmentsPage } from '@/pages/Assessments/CodingAssessmentsPage';
import { QuestionBankPage } from '@/pages/Assessments/QuestionBankPage';
import { PassedProgramsPage } from '@/pages/PassedPrograms/PassedProgramsPage';
import { LeaderboardPage } from '@/pages/Assessments/LeaderboardPage';
import { InterviewsPage } from '@/pages/Interviews/InterviewsPage';
import { LiveInterviewsPage } from '@/pages/Interviews/LiveInterviewsPage';
import { FeedbackPage } from '@/pages/Feedback/FeedbackPage';
import { AIResumeAnalyzerPage } from '@/pages/AI/AIResumeAnalyzerPage';
import { AIInterviewAssistantPage } from '@/pages/AI/AIInterviewAssistantPage';
import { SkillGapAnalysisPage } from '@/pages/AI/SkillGapAnalysisPage';
import { RecruitmentIntelligencePage } from '@/pages/AI/RecruitmentIntelligencePage';
import { WorkflowCopilotPage } from '@/pages/AI/WorkflowCopilotPage';
import { AnalyticsPage } from '@/pages/Analytics/AnalyticsPage';
import { ReportsPage } from '@/pages/Analytics/ReportsPage';
import { NotificationsPage } from '@/pages/Settings/NotificationsPage';
import { SettingsPage } from '@/pages/Settings/SettingsPage';
import { OrganizationOnboardingPage } from '@/pages/Enterprise/OrganizationOnboardingPage';
import { BillingSubscriptionsPage } from '@/pages/Enterprise/BillingSubscriptionsPage';
import { SupportCenterPage } from '@/pages/Enterprise/SupportCenterPage';
import { PrivacyGovernancePage } from '@/pages/Enterprise/PrivacyGovernancePage';
import { PlatformAdminConsolePage } from '@/pages/Platform/PlatformAdminConsolePage';
import { AiGovernanceAdminPage } from '@/pages/Platform/AiGovernanceAdminPage';

export const AppRoutes: React.FC = () => {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route path="/" element={<DashboardPage />} />
          <Route path="/jobs" element={<JobsPage />} />
          <Route path="/candidates" element={<CandidatesPage />} />
          <Route path="/applications" element={<ApplicationsPage />} />
          <Route path="/pipeline" element={<PipelinePage />} />
          <Route path="/assessments" element={<CodingAssessmentsPage />} />
          <Route path="/question-bank" element={<QuestionBankPage />} />
          <Route path="/passed-programs" element={<PassedProgramsPage />} />
          <Route path="/leaderboard" element={<LeaderboardPage />} />
          <Route path="/interviews" element={<InterviewsPage />} />
          <Route path="/live-interviews" element={<LiveInterviewsPage />} />
          <Route path="/feedback" element={<FeedbackPage />} />
          <Route path="/ai/resume-analyzer" element={<AIResumeAnalyzerPage />} />
          <Route path="/ai/interview-assistant" element={<AIInterviewAssistantPage />} />
          <Route path="/ai/skill-gap" element={<SkillGapAnalysisPage />} />
          <Route path="/ai/recruitment-hub" element={<RecruitmentIntelligencePage />} />
          <Route path="/ai/workflows-copilot" element={<WorkflowCopilotPage />} />
          <Route path="/analytics" element={<AnalyticsPage />} />
          <Route path="/reports" element={<ReportsPage />} />
          <Route path="/onboarding" element={<OrganizationOnboardingPage />} />
          <Route path="/billing" element={<BillingSubscriptionsPage />} />
          <Route path="/support" element={<SupportCenterPage />} />
          <Route path="/privacy" element={<PrivacyGovernancePage />} />
          <Route path="/admin" element={<PlatformAdminConsolePage />} />
          <Route path="/admin/ai" element={<AiGovernanceAdminPage />} />
          <Route path="/notifications" element={<NotificationsPage />} />
          <Route path="/settings" element={<SettingsPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Route>
    </Routes>
  );
};
