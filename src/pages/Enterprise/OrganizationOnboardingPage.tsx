import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { onboardingApi } from '@/services/hireflowApi';
import { useToast } from '@/components/common/Toast';
import {
  Building2,
  CheckCircle2,
  Circle,
  UserPlus,
  Users,
  Settings,
  ArrowRight,
  KeyRound,
  XCircle,
} from 'lucide-react';

export const OrganizationOnboardingPage: React.FC = () => {
  const { toast } = useToast();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const { data: status, isLoading, isError } = useQuery({
    queryKey: ['onboarding-status'],
    queryFn: () => onboardingApi.getStatus(),
  });

  const { data: members = [] } = useQuery({
    queryKey: ['onboarding-members', status?.organizationId],
    queryFn: () => onboardingApi.listMembers(status?.organizationId),
    enabled: !!status?.hasOrganization,
  });

  const { data: invitations = [] } = useQuery({
    queryKey: ['onboarding-invitations', status?.organizationId],
    queryFn: () => onboardingApi.listInvitations(status?.organizationId),
    enabled: !!status?.hasOrganization,
  });

  // Register organization form
  const [orgName, setOrgName] = useState('');
  const [industry, setIndustry] = useState('Technology');
  const [website, setWebsite] = useState('');
  const [companySize, setCompanySize] = useState('11-50');
  const [timezone, setTimezone] = useState('UTC');
  const [initialPlanCode, setInitialPlanCode] = useState('PROFESSIONAL');

  // Accept invitation token form
  const [acceptToken, setAcceptToken] = useState('');

  // Invite team member form
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState('RECRUITER');

  // Stages/settings form
  const [stagesInput, setStagesInput] = useState('APPLIED,SCREENING,ASSESSMENT,INTERVIEW,OFFER,HIRED');

  const invalidateAll = () => {
    queryClient.invalidateQueries({ queryKey: ['onboarding-status'] });
    queryClient.invalidateQueries({ queryKey: ['onboarding-members'] });
    queryClient.invalidateQueries({ queryKey: ['onboarding-invitations'] });
  };

  const registerOrgMutation = useMutation({
    mutationFn: () =>
      onboardingApi.registerOrganization({
        name: orgName,
        industry,
        website,
        companySize,
        timezone,
        initialPlanCode,
      }),
    onSuccess: () => {
      toast({ title: 'Organization workspace created', type: 'success' });
      setOrgName('');
      invalidateAll();
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to register organization';
      toast({ title: msg, type: 'error' });
    },
  });

  const acceptInviteMutation = useMutation({
    mutationFn: () => onboardingApi.acceptInvitation(acceptToken.trim()),
    onSuccess: () => {
      toast({ title: 'Joined organization workspace', type: 'success' });
      setAcceptToken('');
      invalidateAll();
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to accept invitation';
      toast({ title: msg, type: 'error' });
    },
  });

  const saveSettingsMutation = useMutation({
    mutationFn: () =>
      onboardingApi.updateSettings({
        organizationId: status?.organizationId,
        industry,
        website,
        companySize,
        timezone,
        stagesConfig: stagesInput,
      }),
    onSuccess: () => {
      toast({ title: 'Organization settings updated', type: 'success' });
      invalidateAll();
    },
    onError: () => toast({ title: 'Failed to update settings', type: 'error' }),
  });

  const inviteMutation = useMutation({
    mutationFn: () =>
      onboardingApi.createInvitation({
        organizationId: status?.organizationId,
        email: inviteEmail,
        role: inviteRole,
      }),
    onSuccess: () => {
      toast({ title: 'Team invitation created', type: 'success' });
      setInviteEmail('');
      invalidateAll();
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Failed to create invitation';
      toast({ title: msg, type: 'error' });
    },
  });

  const revokeMutation = useMutation({
    mutationFn: (id: number) => onboardingApi.revokeInvitation(id),
    onSuccess: () => {
      toast({ title: 'Invitation revoked', type: 'info' });
      invalidateAll();
    },
  });

  const completeMutation = useMutation({
    mutationFn: () => onboardingApi.complete(status?.organizationId),
    onSuccess: () => {
      toast({ title: 'Onboarding marked completed', type: 'success' });
      invalidateAll();
    },
  });

  if (isLoading) {
    return <div className="h-48 rounded-2xl bg-white border border-slate-200 animate-pulse" />;
  }

  if (isError) {
    return (
      <div className="p-6 rounded-2xl bg-red-50 border border-red-200 text-red-700 text-sm">
        Unable to load organization onboarding state.
      </div>
    );
  }

  if (!status?.hasOrganization) {
    return (
      <div className="space-y-6 max-w-4xl">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Organization Onboarding</h1>
          <p className="text-sm text-slate-500 mt-1">
            Create your enterprise recruitment workspace or accept an existing team invitation.
          </p>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
            <div className="flex items-center gap-2 font-semibold text-slate-900">
              <Building2 className="w-5 h-5 text-blue-600" />
              <h2>Register Organization Workspace</h2>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div className="sm:col-span-2">
                <label className="block text-xs font-medium text-slate-600 mb-1">Organization Name</label>
                <input
                  type="text"
                  value={orgName}
                  onChange={(e) => setOrgName(e.target.value)}
                  placeholder="Acme Talent Corp"
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-300 text-sm text-slate-900"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Industry</label>
                <input
                  type="text"
                  value={industry}
                  onChange={(e) => setIndustry(e.target.value)}
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-300 text-sm text-slate-900"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Website</label>
                <input
                  type="url"
                  value={website}
                  onChange={(e) => setWebsite(e.target.value)}
                  placeholder="https://company.example.com"
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-300 text-sm text-slate-900"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Company Size</label>
                <select
                  value={companySize}
                  onChange={(e) => setCompanySize(e.target.value)}
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-300 text-sm text-slate-900"
                >
                  <option value="1-10">1–10 employees</option>
                  <option value="11-50">11–50 employees</option>
                  <option value="51-200">51–200 employees</option>
                  <option value="201-1000">201–1000 employees</option>
                  <option value="1000+">1000+ employees</option>
                </select>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Initial Plan</label>
                <select
                  value={initialPlanCode}
                  onChange={(e) => setInitialPlanCode(e.target.value)}
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-300 text-sm text-slate-900"
                >
                  <option value="FREE">Free Plan</option>
                  <option value="STARTER">Starter (14-Day Trial)</option>
                  <option value="PROFESSIONAL">Professional (14-Day Trial)</option>
                  <option value="ENTERPRISE">Enterprise (30-Day Trial)</option>
                </select>
              </div>
            </div>
            <button
              onClick={() => registerOrgMutation.mutate()}
              disabled={!orgName.trim() || registerOrgMutation.isPending}
              className="px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-semibold cursor-pointer"
            >
              {registerOrgMutation.isPending ? 'Creating workspace...' : 'Create Organization Workspace'}
            </button>
          </div>

          <div className="lg:col-span-5 p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
            <div className="flex items-center gap-2 font-semibold text-slate-900">
              <KeyRound className="w-5 h-5 text-blue-600" />
              <h2>Accept Team Invitation</h2>
            </div>
            <p className="text-xs text-slate-500">
              Paste the invitation token shared by your organization administrator to join their workspace.
            </p>
            <input
              type="text"
              value={acceptToken}
              onChange={(e) => setAcceptToken(e.target.value)}
              placeholder="inv-xxxxxxxx-xxxx-..."
              className="w-full px-3.5 py-2 rounded-xl border border-slate-300 text-sm text-slate-900"
            />
            <button
              onClick={() => acceptInviteMutation.mutate()}
              disabled={!acceptToken.trim() || acceptInviteMutation.isPending}
              className="w-full py-2.5 rounded-xl bg-slate-900 hover:bg-slate-800 disabled:opacity-50 text-white text-sm font-semibold cursor-pointer"
            >
              {acceptInviteMutation.isPending ? 'Joining...' : 'Join Organization'}
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">{status.organizationName} — Onboarding</h1>
          <p className="text-sm text-slate-500 mt-1">
            Slug: <code className="text-blue-600">{status.organizationSlug}</code> • Progress {status.progressPercent}%
          </p>
        </div>
        {!status.completed && (
          <button
            onClick={() => completeMutation.mutate()}
            disabled={completeMutation.isPending}
            className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold self-start cursor-pointer"
          >
            Complete Setup
          </button>
        )}
      </div>

      {/* Setup Progress Bar & Checklist */}
      <div className="p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
        <div className="flex items-center justify-between">
          <span className="text-sm font-semibold text-slate-900">Launch Readiness Checklist</span>
          <span className="text-xs font-bold text-blue-600">{status.progressPercent}% Complete</span>
        </div>
        <div className="h-2.5 w-full rounded-full bg-slate-100 overflow-hidden">
          <div
            className="h-full bg-blue-600 transition-all duration-300"
            style={{ width: `${status.progressPercent}%` }}
          />
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 pt-2">
          {status.checklist.map((step) => (
            <button
              key={step.key}
              onClick={() => navigate(step.actionPath)}
              className="flex items-center justify-between p-3 rounded-xl bg-slate-50 border border-slate-200 hover:border-blue-300 text-left cursor-pointer"
            >
              <div className="flex items-center gap-2.5">
                {step.done ? (
                  <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                ) : (
                  <Circle className="w-4 h-4 text-slate-400 shrink-0" />
                )}
                <span className={`text-xs font-medium ${step.done ? 'text-slate-900' : 'text-slate-600'}`}>
                  {step.label}
                </span>
              </div>
              <ArrowRight className="w-3.5 h-3.5 text-slate-400" />
            </button>
          ))}
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Workspace & Stage Settings */}
        <div className="lg:col-span-5 p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-4">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <Settings className="w-5 h-5 text-blue-600" />
            <h2>Company &amp; Pipeline Settings</h2>
          </div>
          <div className="space-y-3">
            <div>
              <label className="block text-xs font-medium text-slate-600 mb-1">Industry</label>
              <input
                value={industry}
                onChange={(e) => setIndustry(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-600 mb-1">Website</label>
              <input
                value={website}
                onChange={(e) => setWebsite(e.target.value)}
                placeholder="https://company.example.com"
                className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-600 mb-1">Timezone</label>
              <input
                value={timezone}
                onChange={(e) => setTimezone(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-600 mb-1">Interview Stages (comma-separated)</label>
              <input
                value={stagesInput}
                onChange={(e) => setStagesInput(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
              />
            </div>
            <button
              onClick={() => saveSettingsMutation.mutate()}
              disabled={saveSettingsMutation.isPending}
              className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium cursor-pointer"
            >
              Save Workspace Settings
            </button>
          </div>
        </div>

        {/* Team Invitations & Members */}
        <div className="lg:col-span-7 p-6 rounded-2xl bg-white border border-slate-200 shadow-xs space-y-5">
          <div className="flex items-center gap-2 font-semibold text-slate-900">
            <UserPlus className="w-5 h-5 text-blue-600" />
            <h2>Invite Recruiters &amp; Interviewers</h2>
          </div>

          <div className="flex flex-col sm:flex-row gap-2.5">
            <input
              type="email"
              value={inviteEmail}
              onChange={(e) => setInviteEmail(e.target.value)}
              placeholder="teammate@company.com"
              className="flex-1 px-3.5 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <select
              value={inviteRole}
              onChange={(e) => setInviteRole(e.target.value)}
              className="px-3 py-2 rounded-xl border border-slate-300 text-sm"
            >
              <option value="RECRUITER">Recruiter</option>
              <option value="HIRING_MANAGER">Hiring Manager</option>
              <option value="INTERVIEWER">Interviewer</option>
              <option value="ORG_ADMIN">Org Admin</option>
            </select>
            <button
              onClick={() => inviteMutation.mutate()}
              disabled={!inviteEmail.trim() || inviteMutation.isPending}
              className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium cursor-pointer"
            >
              Send Invite
            </button>
          </div>

          <div className="space-y-2">
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500 flex items-center gap-1.5">
              <Users className="w-3.5 h-3.5" /> Active Team Members ({members.length})
            </h3>
            <div className="divide-y divide-slate-100 border border-slate-200 rounded-xl">
              {members.map((m) => (
                <div key={m.id} className="px-3.5 py-2.5 flex items-center justify-between text-xs">
                  <div>
                    <p className="font-semibold text-slate-900">{m.fullName}</p>
                    <p className="text-slate-500">{m.email}</p>
                  </div>
                  <span className="px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 font-semibold">{m.role}</span>
                </div>
              ))}
            </div>
          </div>

          {invitations.length > 0 && (
            <div className="space-y-2">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Team Invitations ({invitations.length})
              </h3>
              <div className="divide-y divide-slate-100 border border-slate-200 rounded-xl">
                {invitations.map((inv) => (
                  <div key={inv.id} className="px-3.5 py-2.5 flex items-center justify-between gap-2 text-xs">
                    <div className="min-w-0">
                      <p className="font-semibold text-slate-900 truncate">{inv.email}</p>
                      <p className="text-slate-500">
                        Role: {inv.role} • Status: {inv.status} • Token: <code className="text-blue-600">{inv.token}</code>
                      </p>
                    </div>
                    {inv.status === 'PENDING' && (
                      <button
                        onClick={() => revokeMutation.mutate(inv.id)}
                        className="text-red-600 hover:bg-red-50 px-2 py-1 rounded-lg flex items-center gap-1 shrink-0 cursor-pointer"
                      >
                        <XCircle className="w-3.5 h-3.5" /> Revoke
                      </button>
                    )}
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
