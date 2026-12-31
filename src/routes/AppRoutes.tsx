import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { AppLayout } from '@/components/layout/AppLayout';
import { ProtectedRoute } from '@/routes/ProtectedRoute';
import { LoginPage } from '@/pages/Auth/LoginPage';
import { RegisterPage } from '@/pages/Auth/RegisterPage';
import { WelcomePage } from '@/pages/Welcome/WelcomePage';
import { DashboardPage } from '@/pages/Dashboard/DashboardPage';
import { useAuth } from '@/context/AuthContext';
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
import { DeveloperPortalPage } from '@/pages/Ecosystem/DeveloperPortalPage';
import { IntegrationMarketplacePage } from '@/pages/Ecosystem/IntegrationMarketplacePage';
import { WhiteLabelAndSsoPage } from '@/pages/Ecosystem/WhiteLabelAndSsoPage';
import { PartnerPortalPage } from '@/pages/Ecosystem/PartnerPortalPage';
import { MarketplaceAdminPage } from '@/pages/Ecosystem/MarketplaceAdminPage';
import { WorkflowManagementPage } from '@/pages/Workflows/WorkflowManagementPage';
import { WorkflowBuilderPage } from '@/pages/Workflows/WorkflowBuilderPage';
import { WorkflowExecutionPage } from '@/pages/Workflows/WorkflowExecutionPage';
import { WorkflowExecutionDetailsPage } from '@/pages/Workflows/WorkflowExecutionDetailsPage';
import { ApprovalManagementPage } from '@/pages/Workflows/ApprovalManagementPage';
import { PendingApprovalsPage } from '@/pages/Workflows/PendingApprovalsPage';
import { EscalationManagementPage } from '@/pages/Workflows/EscalationManagementPage';
import { CommunicationTemplatePage } from '@/pages/Workflows/CommunicationTemplatePage';
import { RecruitmentAutomationAnalyticsPage } from '@/pages/Workflows/RecruitmentAutomationAnalyticsPage';
import { TalentAcquisitionCRMPage } from '@/pages/CRM/TalentAcquisitionCRMPage';
import { CandidateCRMProfilePage } from '@/pages/CRM/CandidateCRMProfilePage';
import { TalentPoolManagementPage } from '@/pages/CRM/TalentPoolManagementPage';
import { TalentPoolDetailsPage } from '@/pages/CRM/TalentPoolDetailsPage';
import { CandidateSourcingPage } from '@/pages/CRM/CandidateSourcingPage';
import { CandidateEngagementCenterPage } from '@/pages/CRM/CandidateEngagementCenterPage';
import { TalentRediscoveryPage } from '@/pages/CRM/TalentRediscoveryPage';
import { RecruitmentCampaignPage } from '@/pages/CRM/RecruitmentCampaignPage';
import { ReferralManagementPage } from '@/pages/CRM/ReferralManagementPage';
import { RecruiterActivityDashboard } from '@/pages/CRM/RecruiterActivityDashboard';
import { CandidatePrivacyCenter } from '@/pages/CRM/CandidatePrivacyCenter';
import { CRMAnalyticsDashboard } from '@/pages/CRM/CRMAnalyticsDashboard';

const RootLanding: React.FC = () => {
  const { isAuthenticated } = useAuth();
  if (!isAuthenticated) {
    return <WelcomePage />;
  }
  return <Navigate to="/dashboard" replace />;
};

export const AppRoutes: React.FC = () => {
  return (
    <Routes>
      <Route path="/welcome" element={<WelcomePage />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/" element={<RootLanding />} />
      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route path="/dashboard" element={<DashboardPage />} />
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
          <Route path="/developer" element={<DeveloperPortalPage />} />
          <Route path="/marketplace" element={<IntegrationMarketplacePage />} />
          <Route path="/enterprise/whitelabel-sso" element={<WhiteLabelAndSsoPage />} />
          <Route path="/partners" element={<PartnerPortalPage />} />
          <Route path="/admin/marketplace" element={<MarketplaceAdminPage />} />
          <Route path="/workflows" element={<WorkflowManagementPage />} />
          <Route path="/workflows/builder" element={<WorkflowBuilderPage />} />
          <Route path="/workflows/builder/:id" element={<WorkflowBuilderPage />} />
          <Route path="/workflows/executions" element={<WorkflowExecutionPage />} />
          <Route path="/workflows/executions/:id" element={<WorkflowExecutionDetailsPage />} />
          <Route path="/workflows/approvals" element={<ApprovalManagementPage />} />
          <Route path="/workflows/pending-approvals" element={<PendingApprovalsPage />} />
          <Route path="/workflows/escalations" element={<EscalationManagementPage />} />
          <Route path="/workflows/templates" element={<CommunicationTemplatePage />} />
          <Route path="/workflows/analytics" element={<RecruitmentAutomationAnalyticsPage />} />
          <Route path="/crm" element={<TalentAcquisitionCRMPage />} />
          <Route path="/crm/candidates/:id" element={<CandidateCRMProfilePage />} />
          <Route path="/crm/pools" element={<TalentPoolManagementPage />} />
          <Route path="/crm/pools/:id" element={<TalentPoolDetailsPage />} />
          <Route path="/crm/sources" element={<CandidateSourcingPage />} />
          <Route path="/crm/engagement" element={<CandidateEngagementCenterPage />} />
          <Route path="/crm/rediscovery" element={<TalentRediscoveryPage />} />
          <Route path="/crm/campaigns" element={<RecruitmentCampaignPage />} />
          <Route path="/crm/referrals" element={<ReferralManagementPage />} />
          <Route path="/crm/recruiter-activity" element={<RecruiterActivityDashboard />} />
          <Route path="/crm/privacy" element={<CandidatePrivacyCenter />} />
          <Route path="/crm/analytics" element={<CRMAnalyticsDashboard />} />
          <Route path="/notifications" element={<NotificationsPage />} />
          <Route path="/settings" element={<SettingsPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Route>
    </Routes>
  );
};
