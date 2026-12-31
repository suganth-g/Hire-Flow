import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { BarChart3, Users, Layers, Megaphone, UserCheck, Download } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { crmApi } from '@/services/hireflowApi';

export const CRMAnalyticsDashboard: React.FC = () => {
  const { data: analytics, isLoading } = useQuery({
    queryKey: ['phase19-crm-analytics'],
    queryFn: () => crmApi.getAnalytics(),
  });

  if (isLoading || !analytics) {
    return <div className="h-64 rounded-2xl border border-slate-200 bg-white animate-pulse" />;
  }

  const sourceChartData = Object.entries(analytics.candidatesBySource || {}).map(([source, count]) => ({ source, count }));
  const poolChartData = Object.entries(analytics.candidatesByPool || {}).map(([pool, members]) => ({ pool, members }));

  const exportAnalytics = () => {
    const blob = new Blob([JSON.stringify(analytics, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'hireflow-crm-analytics.json';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">CRM Analytics & Intelligence</h1>
          <p className="text-sm text-slate-500 mt-1">
            Database-backed candidate acquisition, pool distribution, campaign activity, referrals, and recruiter workload metrics.
          </p>
        </div>
        <Button size="sm" variant="outline" onClick={exportAnalytics}>
          <Download className="h-4 w-4" /> Export Metrics JSON
        </Button>
      </div>

      {/* KPI Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <Card><CardContent className="p-5 flex items-center justify-between"><div><p className="text-xs text-slate-500">CRM Profiles</p><p className="text-2xl font-bold text-slate-900 mt-1">{analytics.totalCandidateProfiles}</p><p className="text-xs text-emerald-700 mt-0.5">{analytics.activeCandidates} active • {analytics.newCandidatesLast30Days} new (30d)</p></div><Users className="h-8 w-8 text-blue-600" /></CardContent></Card>
        <Card><CardContent className="p-5 flex items-center justify-between"><div><p className="text-xs text-slate-500">Talent Pools</p><p className="text-2xl font-bold text-slate-900 mt-1">{analytics.totalTalentPools}</p><p className="text-xs text-slate-500 mt-0.5">{analytics.consentWithdrawnCount} consent withdrawal(s)</p></div><Layers className="h-8 w-8 text-blue-600" /></CardContent></Card>
        <Card><CardContent className="p-5 flex items-center justify-between"><div><p className="text-xs text-slate-500">Campaigns & Referrals</p><p className="text-2xl font-bold text-slate-900 mt-1">{analytics.activeCampaigns} active</p><p className="text-xs text-slate-500 mt-0.5">{analytics.totalReferrals} employee referral(s)</p></div><Megaphone className="h-8 w-8 text-blue-600" /></CardContent></Card>
        <Card><CardContent className="p-5 flex items-center justify-between"><div><p className="text-xs text-slate-500">Follow-up Tasks</p><p className="text-2xl font-bold text-slate-900 mt-1">{analytics.completedTasksCount} done</p><p className="text-xs text-slate-500 mt-0.5">{analytics.openTasksCount} pending reminder(s)</p></div><UserCheck className="h-8 w-8 text-emerald-600" /></CardContent></Card>
      </div>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader><div className="flex items-center gap-2"><BarChart3 className="h-4 w-4 text-blue-600" /><h2 className="text-base font-semibold text-slate-900">Candidates by Source</h2></div></CardHeader>
          <CardContent className="h-72">
            {sourceChartData.length === 0 ? (
              <div className="h-full flex items-center justify-center text-sm text-slate-500">Add CRM profiles to visualize source distribution.</div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={sourceChartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
                  <XAxis dataKey="source" tick={{ fontSize: 11, fill: '#64748B' }} />
                  <YAxis tick={{ fontSize: 11, fill: '#64748B' }} />
                  <Tooltip />
                  <Bar dataKey="count" fill="#2563EB" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader><h2 className="text-base font-semibold text-slate-900">Talent Pool Membership Distribution</h2></CardHeader>
          <CardContent className="h-72">
            {poolChartData.length === 0 ? (
              <div className="h-full flex items-center justify-center text-sm text-slate-500">No pools populated yet.</div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={poolChartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
                  <XAxis dataKey="pool" tick={{ fontSize: 11, fill: '#64748B' }} />
                  <YAxis tick={{ fontSize: 11, fill: '#64748B' }} />
                  <Tooltip />
                  <Bar dataKey="members" fill="#0EA5E9" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </CardContent>
        </Card>
      </div>

      {/* Delivery Metrics & Recruiter Workload */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader><h2 className="text-base font-semibold text-slate-900">Communication Delivery Breakdown</h2></CardHeader>
          <CardContent className="space-y-2 text-xs">
            {Object.keys(analytics.deliveryStatusCounts || {}).length === 0 ? (
              <p className="text-slate-500">No outreach dispatched yet.</p>
            ) : (
              Object.entries(analytics.deliveryStatusCounts).map(([status, count]) => (
                <div key={status} className="flex items-center justify-between border border-slate-200 rounded-xl px-3 py-2">
                  <span className="font-medium text-slate-800">{status}</span>
                  <Badge variant={status.startsWith('DELIVERED') ? 'success' : 'warning'}>{count}</Badge>
                </div>
              ))
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader><h2 className="text-base font-semibold text-slate-900">Recruiter Workload Summary</h2></CardHeader>
          <CardContent className="space-y-2 text-xs">
            {analytics.recruiterWorkload.map((w) => (
              <div key={w.recruiterEmail} className="flex items-center justify-between border border-slate-200 rounded-xl px-3 py-2">
                <span className="font-medium text-slate-900">{w.recruiterEmail}</span>
                <span className="text-slate-600">{w.assignedCandidates} candidates • {w.openTasks} open / {w.completedTasks} done tasks</span>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
