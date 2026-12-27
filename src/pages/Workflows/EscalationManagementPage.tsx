import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, BellRing, CheckCircle2, Plus } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi } from '@/services/hireflowApi';

export const EscalationManagementPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [name, setName] = useState('Hiring Manager Stage 24h SLA');
  const [targetType, setTargetType] = useState('STAGE_SLA');
  const [slaHours, setSlaHours] = useState(24);
  const [reminderHours, setReminderHours] = useState(6);
  const [escalateRole, setEscalateRole] = useState('ORG_ADMIN');
  const [escalateEmail, setEscalateEmail] = useState('');

  const { data: policies = [] } = useQuery({
    queryKey: ['phase18-sla-policies'],
    queryFn: () => workflowOpsApi.listEscalationPolicies(),
  });

  const { data: history = [] } = useQuery({
    queryKey: ['phase18-sla-history'],
    queryFn: () => workflowOpsApi.listEscalationHistory(),
  });

  const createPolicyMutation = useMutation({
    mutationFn: () => workflowOpsApi.createEscalationPolicy({
      name,
      targetType,
      slaHours,
      reminderIntervalHours: reminderHours,
      escalateToRole: escalateRole,
      escalateToEmail: escalateEmail,
      notifyChannels: 'IN_APP',
    }),
    onSuccess: () => {
      toast({ title: 'SLA escalation policy created', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-sla-policies'] });
    },
  });

  const sweepMutation = useMutation({
    mutationFn: () => workflowOpsApi.sweepSlas(),
    onSuccess: (created) => {
      toast({
        title: created.length > 0 ? `Escalated ${created.length} overdue SLA item(s)` : 'Overdue scan completed: 0 new breaches',
        type: created.length > 0 ? 'info' : 'success',
      });
      queryClient.invalidateQueries({ queryKey: ['phase18-sla-history'] });
    },
  });

  const resolveMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.resolveEscalation(id),
    onSuccess: () => {
      toast({ title: 'Escalation resolved', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-sla-history'] });
    },
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">SLA & Escalation Engine</h1>
          <p className="text-sm text-slate-500 mt-1">
            Configure organization-level stage, interview feedback, approval, and evaluation deadlines with automated escalation.
          </p>
        </div>
        <Button onClick={() => sweepMutation.mutate()} disabled={sweepMutation.isPending}>
          <BellRing className="h-4 w-4" /> Run Overdue SLA Sweep
        </Button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Add Organization SLA Policy</h2>
          </CardHeader>
          <CardContent className="space-y-3">
            <input
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Policy name"
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            />
            <div className="grid grid-cols-2 gap-3">
              <select value={targetType} onChange={(e) => setTargetType(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900">
                <option value="STAGE_SLA">STAGE_SLA</option>
                <option value="INTERVIEW_FEEDBACK">INTERVIEW_FEEDBACK</option>
                <option value="APPROVAL_SLA">APPROVAL_SLA</option>
                <option value="ASSESSMENT_EVALUATION">ASSESSMENT_EVALUATION</option>
              </select>
              <select value={escalateRole} onChange={(e) => setEscalateRole(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900">
                <option value="ORG_ADMIN">Escalate Role: ORG_ADMIN</option>
                <option value="HIRING_MANAGER">Escalate Role: HIRING_MANAGER</option>
                <option value="RECRUITER">Escalate Role: RECRUITER</option>
              </select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[11px] font-medium text-slate-600 mb-1">SLA Deadline (hours)</label>
                <input
                  type="number"
                  min={1}
                  value={slaHours}
                  onChange={(e) => setSlaHours(Number(e.target.value) || 24)}
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                />
              </div>
              <div>
                <label className="block text-[11px] font-medium text-slate-600 mb-1">Reminder Interval (hours)</label>
                <input
                  type="number"
                  min={1}
                  value={reminderHours}
                  onChange={(e) => setReminderHours(Number(e.target.value) || 6)}
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                />
              </div>
            </div>
            <input
              value={escalateEmail}
              onChange={(e) => setEscalateEmail(e.target.value)}
              placeholder="Escalation recipient email (optional, defaults to current admin)"
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            />
            <Button size="sm" onClick={() => createPolicyMutation.mutate()} disabled={createPolicyMutation.isPending}>
              <Plus className="h-4 w-4" /> Save SLA Policy
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Configured SLA Policies</h2>
            <Badge variant="outline">{policies.length}</Badge>
          </CardHeader>
          <CardContent className="divide-y divide-slate-100 p-0">
            {policies.map((p) => (
              <div key={p.id} className="p-4 flex items-center justify-between">
                <div>
                  <p className="text-sm font-semibold text-slate-900">{p.name}</p>
                  <p className="text-xs text-slate-500">
                    {p.targetType} • SLA: {p.slaHours}h • Escalates to {p.escalateToRole} ({p.escalateToEmail})
                  </p>
                </div>
                <Badge variant={p.enabled ? 'success' : 'default'}>{p.enabled ? 'ACTIVE' : 'OFF'}</Badge>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <AlertTriangle className="h-4 w-4 text-amber-600" />
            <h2 className="text-base font-semibold text-slate-900">Escalation History</h2>
          </div>
          <Badge variant="outline">{history.length} events</Badge>
        </CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {history.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">No SLA escalations triggered yet.</p>
          ) : (
            history.map((h) => (
              <div key={h.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-semibold text-slate-900">{h.targetLabel}</span>
                    <Badge variant={h.status === 'RESOLVED' ? 'success' : 'warning'}>{h.status}</Badge>
                  </div>
                  <p className="text-xs text-slate-500 mt-0.5">
                    {h.targetType} • Overdue by {h.overdueMinutes} min • Notified {h.escalatedToEmail}
                  </p>
                </div>
                {h.status !== 'RESOLVED' && (
                  <Button size="sm" variant="outline" onClick={() => resolveMutation.mutate(h.id)}>
                    <CheckCircle2 className="h-3.5 w-3.5" /> Mark Resolved
                  </Button>
                )}
              </div>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
};
