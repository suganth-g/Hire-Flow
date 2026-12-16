import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import {
  enterpriseApi,
  platformOpsApi,
  subscriptionApi,
  type SubscriptionPlanData,
} from '@/services/hireflowApi';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/components/common/Toast';
import {
  Activity,
  ShieldAlert,
  Server,
  Users,
  Building2,
  Rocket,
  BarChart3,
  FileText,
  CreditCard,
  RefreshCw,
} from 'lucide-react';

type AdminTab =
  | 'overview'
  | 'organizations'
  | 'users'
  | 'plans'
  | 'incidents'
  | 'analytics'
  | 'releases'
  | 'audit';

export const PlatformAdminConsolePage: React.FC = () => {
  const { user } = useAuth();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const isAdmin = user?.roles?.includes('ADMIN') ?? false;

  const [tab, setTab] = useState<AdminTab>('overview');

  // Incident form state
  const [incTitle, setIncTitle] = useState('');
  const [incDesc, setIncDesc] = useState('');
  const [incSeverity, setIncSeverity] = useState('HIGH');

  // Release form state
  const [relVersion, setRelVersion] = useState('1.11.1');
  const [relEnv, setRelEnv] = useState('staging');
  const [relSha, setRelSha] = useState('');
  const [relNotes, setRelNotes] = useState('');

  // Analytics filter
  const [analyticsOrgId, setAnalyticsOrgId] = useState<string>('');

  // Editable Plan limit state
  const [editingPlan, setEditingPlan] = useState<SubscriptionPlanData | null>(null);

  const { data: overview } = useQuery({
    queryKey: ['admin-overview'],
    queryFn: platformOpsApi.getAdminOverview,
    enabled: isAdmin,
  });

  const { data: health, refetch: refetchHealth } = useQuery({
    queryKey: ['platform-health'],
    queryFn: () => platformOpsApi.getHealth(false),
    enabled: isAdmin,
  });

  const { data: metrics } = useQuery({
    queryKey: ['platform-metrics'],
    queryFn: platformOpsApi.getMetrics,
    enabled: isAdmin,
  });

  const { data: adminOrgs = [] } = useQuery({
    queryKey: ['admin-orgs'],
    queryFn: platformOpsApi.listAdminOrganizations,
    enabled: isAdmin && (tab === 'organizations' || tab === 'analytics'),
  });

  const { data: adminUsers = [] } = useQuery({
    queryKey: ['admin-users'],
    queryFn: platformOpsApi.listAdminUsers,
    enabled: isAdmin && tab === 'users',
  });

  const { data: plans = [] } = useQuery({
    queryKey: ['subscription-plans'],
    queryFn: subscriptionApi.listPlans,
    enabled: isAdmin && tab === 'plans',
  });

  const { data: incidents = [] } = useQuery({
    queryKey: ['platform-incidents'],
    queryFn: platformOpsApi.listIncidents,
    enabled: isAdmin && tab === 'incidents',
  });

  const { data: analytics } = useQuery({
    queryKey: ['customer-success-analytics', analyticsOrgId],
    queryFn: () =>
      platformOpsApi.getAnalytics(
        analyticsOrgId ? { organizationId: Number(analyticsOrgId) } : undefined
      ),
    enabled: isAdmin && tab === 'analytics',
  });

  const { data: releases = [] } = useQuery({
    queryKey: ['platform-releases'],
    queryFn: platformOpsApi.listReleases,
    enabled: isAdmin && tab === 'releases',
  });

  const { data: auditLogs = [] } = useQuery({
    queryKey: ['admin-audit-logs'],
    queryFn: enterpriseApi.listAuditLogs,
    enabled: isAdmin && tab === 'audit',
  });

  const recordProbeMutation = useMutation({
    mutationFn: () => platformOpsApi.getHealth(true),
    onSuccess: () => {
      toast({ title: 'Live health probes recorded', type: 'success' });
      refetchHealth();
      queryClient.invalidateQueries({ queryKey: ['platform-metrics'] });
    },
  });

  const createIncidentMutation = useMutation({
    mutationFn: () =>
      platformOpsApi.createIncident({
        title: incTitle,
        description: incDesc,
        severity: incSeverity,
      }),
    onSuccess: () => {
      toast({ title: 'Incident created', type: 'success' });
      setIncTitle('');
      setIncDesc('');
      queryClient.invalidateQueries({ queryKey: ['platform-incidents'] });
      queryClient.invalidateQueries({ queryKey: ['admin-overview'] });
    },
  });

  const resolveIncidentMutation = useMutation({
    mutationFn: (id: number) =>
      platformOpsApi.updateIncident(id, {
        status: 'RESOLVED',
        recoveryActions: 'Mitigated and verified by platform administrator.',
      }),
    onSuccess: () => {
      toast({ title: 'Incident marked resolved', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['platform-incidents'] });
      queryClient.invalidateQueries({ queryKey: ['admin-overview'] });
    },
  });

  const recordReleaseMutation = useMutation({
    mutationFn: () =>
      platformOpsApi.recordRelease({
        version: relVersion,
        environment: relEnv,
        gitSha: relSha,
        notes: relNotes,
      }),
    onSuccess: () => {
      toast({ title: 'Release registered', type: 'success' });
      setRelNotes('');
      queryClient.invalidateQueries({ queryKey: ['platform-releases'] });
    },
  });

  const smokeTestMutation = useMutation({
    mutationFn: (id: number) => platformOpsApi.runSmokeTest(id),
    onSuccess: (res) => {
      toast({
        title: res.smokeTestPassed ? 'Smoke tests passed' : 'Smoke tests failed',
        type: res.smokeTestPassed ? 'success' : 'error',
      });
      queryClient.invalidateQueries({ queryKey: ['platform-releases'] });
    },
  });

  const rollbackMutation = useMutation({
    mutationFn: (id: number) => platformOpsApi.rollbackRelease(id, 'Manual operator rollback'),
    onSuccess: () => {
      toast({ title: 'Rollback recorded', type: 'info' });
      queryClient.invalidateQueries({ queryKey: ['platform-releases'] });
    },
  });

  const savePlanMutation = useMutation({
    mutationFn: (plan: SubscriptionPlanData) =>
      subscriptionApi.updatePlan(plan.code, {
        maxUsers: plan.maxUsers,
        maxJobs: plan.maxJobs,
        maxInterviewsPerMonth: plan.maxInterviewsPerMonth,
        maxAiCalls: plan.maxAiCalls,
        features: plan.features,
      }),
    onSuccess: () => {
      toast({ title: 'Plan limits updated', type: 'success' });
      setEditingPlan(null);
      queryClient.invalidateQueries({ queryKey: ['subscription-plans'] });
    },
  });

  if (!isAdmin) {
    return (
      <div className="p-8 rounded-2xl bg-white border border-slate-200 max-w-xl space-y-2">
        <h1 className="text-xl font-bold text-slate-900">Platform Operations Console</h1>
        <p className="text-sm text-red-600">
          Restricted Access: Platform Administrator (ADMIN) role is required to inspect infrastructure telemetry and operations controls.
        </p>
      </div>
    );
  }

  const tabs: Array<{ id: AdminTab; label: string; icon: React.ComponentType<{ className?: string }> }> = [
    { id: 'overview', label: 'Overview & Health', icon: Activity },
    { id: 'organizations', label: 'Organizations', icon: Building2 },
    { id: 'users', label: 'Users', icon: Users },
    { id: 'plans', label: 'Plan Limits', icon: CreditCard },
    { id: 'incidents', label: 'Incidents', icon: ShieldAlert },
    { id: 'analytics', label: 'Customer Success', icon: BarChart3 },
    { id: 'releases', label: 'Releases', icon: Rocket },
    { id: 'audit', label: 'Audit Logs', icon: FileText },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Platform Operations Console</h1>
          <p className="text-sm text-slate-500 mt-1">
            Real-time service health, release verification, incidents, subscriptions, and tenant operations
          </p>
        </div>
        <button
          onClick={() => recordProbeMutation.mutate()}
          disabled={recordProbeMutation.isPending}
          className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold flex items-center gap-1.5 self-start cursor-pointer"
        >
          <RefreshCw className="w-3.5 h-3.5" /> Run Live Health Probes
        </button>
      </div>

      {/* Sub-navigation Tabs */}
      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        {tabs.map((t) => {
          const Icon = t.icon;
          return (
            <button
              key={t.id}
              onClick={() => setTab(t.id)}
              className={`px-3.5 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 cursor-pointer transition-colors ${
                tab === t.id
                  ? 'bg-blue-600 text-white'
                  : 'bg-white border border-slate-200 text-slate-700 hover:bg-slate-50'
              }`}
            >
              <Icon className="w-3.5 h-3.5" /> {t.label}
            </button>
          );
        })}
      </div>

      {tab === 'overview' && (
        <div className="space-y-6">
          <div className="grid grid-cols-2 lg:grid-cols-5 gap-4">
            <div className="p-4 rounded-2xl bg-white border border-slate-200">
              <p className="text-xs text-slate-500">Overall Status</p>
              <p className="text-xl font-bold text-slate-900 mt-1">{health?.overallStatus ?? '...'}</p>
            </div>
            <div className="p-4 rounded-2xl bg-white border border-slate-200">
              <p className="text-xs text-slate-500">Organizations</p>
              <p className="text-xl font-bold text-slate-900 mt-1">{overview?.totalOrganizations ?? 0}</p>
            </div>
            <div className="p-4 rounded-2xl bg-white border border-slate-200">
              <p className="text-xs text-slate-500">Registered Users</p>
              <p className="text-xl font-bold text-slate-900 mt-1">{overview?.totalUsers ?? 0}</p>
            </div>
            <div className="p-4 rounded-2xl bg-white border border-slate-200">
              <p className="text-xs text-slate-500">Open Tickets</p>
              <p className="text-xl font-bold text-slate-900 mt-1">{overview?.openTickets ?? 0}</p>
            </div>
            <div className="p-4 rounded-2xl bg-white border border-slate-200">
              <p className="text-xs text-slate-500">Open Incidents</p>
              <p className="text-xl font-bold text-slate-900 mt-1">{overview?.openIncidents ?? 0}</p>
            </div>
          </div>

          {/* Real API & JVM Telemetry */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="p-6 rounded-2xl bg-white border border-slate-200 space-y-3">
              <h2 className="font-semibold text-slate-900 flex items-center gap-2">
                <Server className="w-4 h-4 text-blue-600" /> Live JVM &amp; HTTP Telemetry
              </h2>
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-slate-50">
                  <span className="text-slate-500">HTTP Requests</span>
                  <p className="font-bold text-slate-900 text-base">{metrics?.totalRequests ?? 0}</p>
                </div>
                <div className="p-3 rounded-xl bg-slate-50">
                  <span className="text-slate-500">Avg / P95 Latency</span>
                  <p className="font-bold text-slate-900 text-base">
                    {metrics?.averageLatencyMs ?? 0}ms / {metrics?.p95LatencyMs ?? 0}ms
                  </p>
                </div>
                <div className="p-3 rounded-xl bg-slate-50">
                  <span className="text-slate-500">5xx Error Rate</span>
                  <p className="font-bold text-slate-900 text-base">{metrics?.errorRatePercent ?? 0}%</p>
                </div>
                <div className="p-3 rounded-xl bg-slate-50">
                  <span className="text-slate-500">JVM Memory</span>
                  <p className="font-bold text-slate-900 text-base">
                    {health?.jvm.usedMemoryMb ?? 0} / {health?.jvm.maxMemoryMb ?? 0} MB
                  </p>
                </div>
              </div>
              <p className="text-xs text-slate-500">
                Active WebSockets: {health?.activeWebSocketConnections ?? 0} • Active Rooms: {health?.activeInterviewRooms ?? 0} • Uptime: {health?.jvm.uptimeSeconds ?? 0}s
              </p>
            </div>

            <div className="p-6 rounded-2xl bg-white border border-slate-200 space-y-3">
              <h2 className="font-semibold text-slate-900">External &amp; Infrastructure Probes</h2>
              <div className="space-y-2">
                {(health?.services ?? []).map((svc) => (
                  <div key={svc.serviceName} className="flex items-center justify-between p-2.5 rounded-xl bg-slate-50 text-xs">
                    <div>
                      <span className="font-semibold text-slate-900">{svc.serviceName}</span>
                      <p className="text-slate-500">{svc.details}</p>
                    </div>
                    <span
                      className={`px-2 py-0.5 rounded-full font-semibold shrink-0 ${
                        svc.status === 'UP'
                          ? 'bg-emerald-50 text-emerald-700'
                          : svc.status === 'DOWN' || svc.status === 'DEGRADED'
                          ? 'bg-red-50 text-red-700'
                          : 'bg-amber-50 text-amber-700'
                      }`}
                    >
                      {svc.status} ({svc.latencyMs}ms)
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}

      {tab === 'organizations' && (
        <div className="p-6 rounded-2xl bg-white border border-slate-200 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase">
                <th className="py-2.5 pr-4">Name</th>
                <th className="py-2.5 pr-4">Slug</th>
                <th className="py-2.5 pr-4">Plan</th>
                <th className="py-2.5 pr-4">Sub Status</th>
                <th className="py-2.5 pr-4">Org Status</th>
                <th className="py-2.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {adminOrgs.map((org: { id: number; name: string; slug: string; subscriptionPlan: string; subscriptionStatus: string; status: string }) => (
                <tr key={org.id}>
                  <td className="py-2.5 pr-4 font-semibold text-slate-900">{org.name}</td>
                  <td className="py-2.5 pr-4 text-slate-500">{org.slug}</td>
                  <td className="py-2.5 pr-4">{org.subscriptionPlan}</td>
                  <td className="py-2.5 pr-4">{org.subscriptionStatus}</td>
                  <td className="py-2.5 pr-4 font-semibold">{org.status}</td>
                  <td className="py-2.5 text-right">
                    <button
                      onClick={() =>
                        platformOpsApi
                          .updateOrgStatus(org.id, org.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE')
                          .then(() => queryClient.invalidateQueries({ queryKey: ['admin-orgs'] }))
                      }
                      className="px-3 py-1 rounded-lg border border-slate-200 hover:bg-slate-50 text-slate-700 font-medium cursor-pointer"
                    >
                      {org.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'users' && (
        <div className="p-6 rounded-2xl bg-white border border-slate-200 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase">
                <th className="py-2.5 pr-4">Name</th>
                <th className="py-2.5 pr-4">Email</th>
                <th className="py-2.5 pr-4">Roles</th>
                <th className="py-2.5 pr-4">Status</th>
                <th className="py-2.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {adminUsers.map((u: { id: number; fullName: string; email: string; roles: string[]; status: string }) => (
                <tr key={u.id}>
                  <td className="py-2.5 pr-4 font-semibold text-slate-900">{u.fullName}</td>
                  <td className="py-2.5 pr-4 text-slate-600">{u.email}</td>
                  <td className="py-2.5 pr-4">{u.roles.join(', ')}</td>
                  <td className="py-2.5 pr-4 font-semibold">{u.status}</td>
                  <td className="py-2.5 text-right">
                    <button
                      onClick={() =>
                        platformOpsApi
                          .updateUserStatus(u.id, u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE')
                          .then(() => queryClient.invalidateQueries({ queryKey: ['admin-users'] }))
                      }
                      className="px-3 py-1 rounded-lg border border-slate-200 hover:bg-slate-50 text-slate-700 font-medium cursor-pointer"
                    >
                      {u.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'plans' && (
        <div className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
            {plans.map((p) => (
              <div key={p.id} className="p-5 rounded-2xl bg-white border border-slate-200 space-y-2 text-xs">
                <div className="flex items-center justify-between">
                  <span className="font-bold text-slate-900 text-sm">{p.name}</span>
                  <button
                    onClick={() => setEditingPlan(p)}
                    className="text-blue-600 hover:underline font-semibold cursor-pointer"
                  >
                    Configure
                  </button>
                </div>
                <p className="text-slate-500">Seats: {p.maxUsers} • Jobs: {p.maxJobs}</p>
                <p className="text-slate-500">Interviews/mo: {p.maxInterviewsPerMonth} • AI calls: {p.maxAiCalls}</p>
              </div>
            ))}
          </div>
          {editingPlan && (
            <div className="p-6 rounded-2xl bg-white border border-blue-300 space-y-3 text-xs">
              <h3 className="font-bold text-slate-900 text-sm">Edit Plan Quotas: {editingPlan.name}</h3>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                <div>
                  <label className="block text-slate-600 mb-1">Max Users</label>
                  <input
                    type="number"
                    value={editingPlan.maxUsers}
                    onChange={(e) => setEditingPlan({ ...editingPlan, maxUsers: Number(e.target.value) })}
                    className="w-full px-3 py-1.5 rounded-lg border border-slate-300"
                  />
                </div>
                <div>
                  <label className="block text-slate-600 mb-1">Max Jobs</label>
                  <input
                    type="number"
                    value={editingPlan.maxJobs}
                    onChange={(e) => setEditingPlan({ ...editingPlan, maxJobs: Number(e.target.value) })}
                    className="w-full px-3 py-1.5 rounded-lg border border-slate-300"
                  />
                </div>
                <div>
                  <label className="block text-slate-600 mb-1">Interviews / Mo</label>
                  <input
                    type="number"
                    value={editingPlan.maxInterviewsPerMonth}
                    onChange={(e) => setEditingPlan({ ...editingPlan, maxInterviewsPerMonth: Number(e.target.value) })}
                    className="w-full px-3 py-1.5 rounded-lg border border-slate-300"
                  />
                </div>
                <div>
                  <label className="block text-slate-600 mb-1">Max AI Calls</label>
                  <input
                    type="number"
                    value={editingPlan.maxAiCalls}
                    onChange={(e) => setEditingPlan({ ...editingPlan, maxAiCalls: Number(e.target.value) })}
                    className="w-full px-3 py-1.5 rounded-lg border border-slate-300"
                  />
                </div>
              </div>
              <div className="flex gap-2">
                <button
                  onClick={() => savePlanMutation.mutate(editingPlan)}
                  className="px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold cursor-pointer"
                >
                  Save Limits
                </button>
                <button
                  onClick={() => setEditingPlan(null)}
                  className="px-4 py-2 rounded-xl bg-slate-100 text-slate-700 font-semibold cursor-pointer"
                >
                  Cancel
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      {tab === 'incidents' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-5 p-6 rounded-2xl bg-white border border-slate-200 space-y-3">
            <h2 className="font-semibold text-slate-900">Declare Platform Incident</h2>
            <input
              type="text"
              placeholder="Incident Title"
              value={incTitle}
              onChange={(e) => setIncTitle(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <select
              value={incSeverity}
              onChange={(e) => setIncSeverity(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            >
              {['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'].map((s) => (
                <option key={s} value={s}>{s}</option>
              ))}
            </select>
            <textarea
              rows={3}
              placeholder="Describe root cause symptoms & impact..."
              value={incDesc}
              onChange={(e) => setIncDesc(e.target.value)}
              className="w-full p-3 rounded-xl border border-slate-300 text-sm"
            />
            <button
              onClick={() => createIncidentMutation.mutate()}
              disabled={!incTitle.trim() || !incDesc.trim()}
              className="px-4 py-2 rounded-xl bg-red-600 hover:bg-red-700 disabled:opacity-50 text-white text-xs font-semibold cursor-pointer"
            >
              Open Incident
            </button>
          </div>
          <div className="lg:col-span-7 space-y-3">
            {incidents.length === 0 ? (
              <div className="p-8 rounded-2xl bg-white border border-slate-200 text-center text-sm text-slate-500">
                No operational incidents recorded.
              </div>
            ) : (
              incidents.map((inc) => (
                <div key={inc.id} className="p-5 rounded-2xl bg-white border border-slate-200 space-y-2 text-xs">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-slate-900 text-sm">
                      {inc.incidentKey}: {inc.title}
                    </span>
                    <div className="flex items-center gap-2">
                      <span className="px-2 py-0.5 rounded-full bg-red-50 text-red-700 font-semibold">{inc.severity}</span>
                      <span className="px-2 py-0.5 rounded-full bg-slate-100 text-slate-700 font-semibold">{inc.status}</span>
                    </div>
                  </div>
                  <p className="text-slate-600">{inc.description}</p>
                  {inc.status !== 'RESOLVED' && inc.status !== 'CLOSED' && (
                    <button
                      onClick={() => resolveIncidentMutation.mutate(inc.id)}
                      className="px-3 py-1 rounded-lg bg-emerald-600 text-white font-semibold cursor-pointer"
                    >
                      Mark Resolved
                    </button>
                  )}
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {tab === 'analytics' && (
        <div className="space-y-4">
          <div className="flex items-center gap-3">
            <select
              value={analyticsOrgId}
              onChange={(e) => setAnalyticsOrgId(e.target.value)}
              className="px-3.5 py-2 rounded-xl border border-slate-300 bg-white text-sm"
            >
              <option value="">All Organizations (Platform Global)</option>
              {adminOrgs.map((o: { id: number; name: string }) => (
                <option key={o.id} value={o.id}>{o.name}</option>
              ))}
            </select>
          </div>
          {analytics && (
            <div className="space-y-4">
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                <div className="p-4 rounded-2xl bg-white border border-slate-200">
                  <p className="text-xs text-slate-500">Active / Total Orgs</p>
                  <p className="text-xl font-bold text-slate-900 mt-1">
                    {analytics.activeOrganizations} / {analytics.totalOrganizations}
                  </p>
                </div>
                <div className="p-4 rounded-2xl bg-white border border-slate-200">
                  <p className="text-xs text-slate-500">Verified MRR</p>
                  <p className="text-xl font-bold text-slate-900 mt-1">
                    ${((analytics.verifiedMrrCents ?? 0) / 100).toFixed(2)}
                  </p>
                </div>
                <div className="p-4 rounded-2xl bg-white border border-slate-200">
                  <p className="text-xs text-slate-500">Active Recruiters / Candidates</p>
                  <p className="text-xl font-bold text-slate-900 mt-1">
                    {analytics.activeRecruiters} / {analytics.activeCandidates}
                  </p>
                </div>
                <div className="p-4 rounded-2xl bg-white border border-slate-200">
                  <p className="text-xs text-slate-500">AI Calls (Tokens)</p>
                  <p className="text-xl font-bold text-slate-900 mt-1">
                    {analytics.aiUsageCalls} ({analytics.aiTokensUsed})
                  </p>
                </div>
              </div>
              <p className="text-xs text-slate-500">{analytics.mrrVerificationNote}</p>
            </div>
          )}
        </div>
      )}

      {tab === 'releases' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-4 p-6 rounded-2xl bg-white border border-slate-200 space-y-3">
            <h2 className="font-semibold text-slate-900">Register Deployment Release</h2>
            <input
              type="text"
              placeholder="Version (e.g. 1.11.1)"
              value={relVersion}
              onChange={(e) => setRelVersion(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <select
              value={relEnv}
              onChange={(e) => setRelEnv(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            >
              <option value="staging">staging</option>
              <option value="production">production</option>
            </select>
            <input
              type="text"
              placeholder="Git SHA"
              value={relSha}
              onChange={(e) => setRelSha(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <input
              type="text"
              placeholder="Release Notes"
              value={relNotes}
              onChange={(e) => setRelNotes(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-300 text-sm"
            />
            <button
              onClick={() => recordReleaseMutation.mutate()}
              className="px-4 py-2 rounded-xl bg-blue-600 text-white text-xs font-semibold cursor-pointer"
            >
              Record Release
            </button>
          </div>
          <div className="lg:col-span-8 space-y-3">
            {releases.map((r) => (
              <div key={r.id} className="p-4 rounded-2xl bg-white border border-slate-200 flex flex-wrap items-center justify-between gap-3 text-xs">
                <div>
                  <p className="font-bold text-slate-900 text-sm">
                    v{r.version} ({r.environment}) • {r.status}
                  </p>
                  <p className="text-slate-500">
                    SHA: {r.gitSha || 'N/A'} • Smoke Test: {r.smokeTestPassed ? 'PASSED' : 'FAILED'} • By {r.deployedBy}
                  </p>
                  {r.notes && <p className="text-slate-600 mt-1">{r.notes}</p>}
                </div>
                <div className="flex gap-2">
                  <button
                    onClick={() => smokeTestMutation.mutate(r.id)}
                    className="px-3 py-1.5 rounded-lg bg-blue-50 text-blue-700 font-semibold cursor-pointer"
                  >
                    Run Smoke Test
                  </button>
                  {r.status !== 'ROLLED_BACK' && (
                    <button
                      onClick={() => rollbackMutation.mutate(r.id)}
                      className="px-3 py-1.5 rounded-lg border border-red-200 text-red-600 font-semibold cursor-pointer"
                    >
                      Mark Rollback
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {tab === 'audit' && (
        <div className="p-6 rounded-2xl bg-white border border-slate-200 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase">
                <th className="py-2 pr-4">Actor</th>
                <th className="py-2 pr-4">Action</th>
                <th className="py-2 pr-4">Resource</th>
                <th className="py-2">Timestamp</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {auditLogs.map((l: { id: number; actorEmail: string; action: string; resourceType: string; resourceId: string; createdAt: string }) => (
                <tr key={l.id}>
                  <td className="py-2 pr-4 font-semibold text-slate-900">{l.actorEmail}</td>
                  <td className="py-2 pr-4">{l.action}</td>
                  <td className="py-2 pr-4">{l.resourceType} ({l.resourceId})</td>
                  <td className="py-2 text-slate-500">{new Date(l.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
