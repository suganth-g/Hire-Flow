import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { BarChart3, CheckCircle2, AlertTriangle, Clock, ShieldCheck } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { workflowOpsApi } from '@/services/hireflowApi';

export const RecruitmentAutomationAnalyticsPage: React.FC = () => {
  const { data: analytics, isLoading } = useQuery({
    queryKey: ['phase18-analytics'],
    queryFn: () => workflowOpsApi.getAnalytics(),
  });

  const { data: auditEvents = [] } = useQuery({
    queryKey: ['phase18-audit'],
    queryFn: () => workflowOpsApi.listAuditEvents(),
  });

  if (isLoading || !analytics) {
    return <div className="h-64 rounded-2xl border border-slate-200 bg-white animate-pulse" />;
  }

  const pipelineChartData = Object.entries(analytics.candidateStageCounts || {}).map(([stage, count]) => ({
    stage,
    count,
  }));

  const stagePerfData = analytics.stageMetrics.map((m) => ({
    stage: m.stageName,
    completed: m.completedSteps,
    waiting: m.pendingOrWaiting,
    avgMs: m.avgDurationMs,
  }));

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Recruitment Automation Analytics</h1>
        <p className="text-sm text-slate-500 mt-1">
          Real database-backed workflow throughput, stage duration bottlenecks, approval turnaround, and SLA compliance metrics.
        </p>
      </div>

      {/* KPI Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <Card>
          <CardContent className="p-5 flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-slate-500">Active Workflows</p>
              <p className="text-2xl font-bold text-slate-900 mt-1">{analytics.activeWorkflows}</p>
              <p className="text-xs text-slate-500 mt-0.5">{analytics.draftWorkflows} drafts in progress</p>
            </div>
            <BarChart3 className="h-8 w-8 text-blue-600" />
          </CardContent>
        </Card>

        <Card>
          <CardContent className="p-5 flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-slate-500">Workflow Executions</p>
              <p className="text-2xl font-bold text-slate-900 mt-1">{analytics.totalExecutions}</p>
              <p className="text-xs text-emerald-700 mt-0.5">
                {analytics.successfulExecutions} completed • {analytics.pendingExecutions} active/paused
              </p>
            </div>
            <CheckCircle2 className="h-8 w-8 text-emerald-600" />
          </CardContent>
        </Card>

        <Card>
          <CardContent className="p-5 flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-slate-500">Failure & Dead-Letter Rate</p>
              <p className="text-2xl font-bold text-slate-900 mt-1">{analytics.automationFailureRatePercent}%</p>
              <p className="text-xs text-slate-500 mt-0.5">
                {analytics.failedExecutions} failed • {analytics.deadLetterExecutions} DLQ
              </p>
            </div>
            <AlertTriangle className="h-8 w-8 text-amber-600" />
          </CardContent>
        </Card>

        <Card>
          <CardContent className="p-5 flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-slate-500">Approvals & Overdue SLA</p>
              <p className="text-2xl font-bold text-slate-900 mt-1">{analytics.pendingApprovals} pending</p>
              <p className="text-xs text-slate-500 mt-0.5">
                Avg {analytics.avgApprovalTurnaroundHours}h • {analytics.overdueActionsCount} overdue
              </p>
            </div>
            <Clock className="h-8 w-8 text-blue-600" />
          </CardContent>
        </Card>
      </div>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Stage Step Completions vs Waiting</h2>
          </CardHeader>
          <CardContent className="h-72">
            {stagePerfData.length === 0 ? (
              <div className="h-full flex items-center justify-center text-sm text-slate-500">Execute workflows to populate stage metrics.</div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={stagePerfData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
                  <XAxis dataKey="stage" tick={{ fontSize: 11, fill: '#64748B' }} />
                  <YAxis tick={{ fontSize: 11, fill: '#64748B' }} />
                  <Tooltip />
                  <Bar dataKey="completed" name="Completed" fill="#2563EB" radius={[6, 6, 0, 0]} />
                  <Bar dataKey="waiting" name="Waiting" fill="#F59E0B" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Candidate Pipeline Stage Distribution</h2>
          </CardHeader>
          <CardContent className="h-72">
            {pipelineChartData.length === 0 ? (
              <div className="h-full flex items-center justify-center text-sm text-slate-500">Submit candidate applications to visualize conversion stages.</div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={pipelineChartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" />
                  <XAxis dataKey="stage" tick={{ fontSize: 11, fill: '#64748B' }} />
                  <YAxis tick={{ fontSize: 11, fill: '#64748B' }} />
                  <Tooltip />
                  <Bar dataKey="count" name="Applications" fill="#0EA5E9" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </CardContent>
        </Card>
      </div>

      {/* Bottlenecks & Audit Trail */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Detected Bottlenecks</h2>
            <Badge variant="outline">{analytics.bottlenecks.length}</Badge>
          </CardHeader>
          <CardContent className="space-y-2">
            {analytics.bottlenecks.length === 0 ? (
              <p className="text-sm text-slate-500">No active workflow bottlenecks detected.</p>
            ) : (
              analytics.bottlenecks.map((b) => (
                <div key={b} className="rounded-xl border border-amber-200 bg-amber-50/70 px-3 py-2 text-xs font-medium text-amber-800">
                  {b}
                </div>
              ))
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <ShieldCheck className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Workflow Security & Operations Audit Log</h2>
            </div>
            <Badge variant="outline">{auditEvents.length}</Badge>
          </CardHeader>
          <CardContent className="max-h-64 overflow-y-auto divide-y divide-slate-100 p-0">
            {auditEvents.slice(0, 15).map((ev) => (
              <div key={ev.id} className="px-4 py-2.5 text-xs">
                <div className="flex items-center justify-between">
                  <span className="font-semibold text-slate-900">{ev.eventType}</span>
                  <Badge variant={ev.severity === 'WARN' || ev.severity === 'CRITICAL' ? 'warning' : 'outline'}>{ev.category}</Badge>
                </div>
                <p className="text-slate-600 mt-0.5">{ev.details}</p>
                <p className="text-[11px] text-slate-400 mt-0.5">{ev.actorEmail} • {new Date(ev.createdAt).toLocaleString()}</p>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
