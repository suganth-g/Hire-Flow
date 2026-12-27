import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { GitPullRequest, CalendarCheck, Code2, Plus, RefreshCw, ShieldCheck } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi, assessmentsApi } from '@/services/hireflowApi';

export const ApprovalManagementPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  // Approval chain builder
  const [chainName, setChainName] = useState('Executive & Engineering Multi-Level Approval');
  const [approvalType, setApprovalType] = useState('OFFER_APPROVAL');
  const [approvalMode, setApprovalMode] = useState('SEQUENTIAL');
  const [level1Role, setLevel1Role] = useState('RECRUITER');
  const [level2Role, setLevel2Role] = useState('HIRING_MANAGER');
  const [level3Role, setLevel3Role] = useState('ORG_ADMIN');

  // Manual request creation
  const [reqTitle, setReqTitle] = useState('Offer Sign-off for Senior Backend Role');
  const [reqType, setReqType] = useState('OFFER_APPROVAL');

  // Interview & assessment operations
  const [candEmail, setCandEmail] = useState('candidate@example.com');
  const [panelEmailsRaw, setPanelEmailsRaw] = useState('recruiter@hireflow.local');
  const [interviewTitle, setInterviewTitle] = useState('Automated System Design Panel');
  const [assessmentId, setAssessmentId] = useState<string>('');

  const { data: chains = [], isLoading } = useQuery({
    queryKey: ['phase18-approval-chains'],
    queryFn: () => workflowOpsApi.listApprovalChains(),
  });

  const { data: assignments = [] } = useQuery({
    queryKey: ['phase18-assignments'],
    queryFn: () => workflowOpsApi.listAssignments(),
  });

  const { data: assessments = [] } = useQuery({
    queryKey: ['phase18-assessments-list'],
    queryFn: () => assessmentsApi.list(),
  });

  const createChainMutation = useMutation({
    mutationFn: () => {
      const levels = approvalMode === 'SINGLE_LEVEL'
        ? [{ level: 1, role: level1Role, slaHours: 48 }]
        : [
            { level: 1, role: level1Role, slaHours: 24 },
            { level: 2, role: level2Role, slaHours: 24 },
            { level: 3, role: level3Role, slaHours: 48 },
          ];
      return workflowOpsApi.createApprovalChain({
        name: chainName,
        approvalType,
        approvalMode,
        levels,
        allowDelegation: true,
      });
    },
    onSuccess: () => {
      toast({ title: 'Approval workflow chain created', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-approval-chains'] });
    },
  });

  const createRequestMutation = useMutation({
    mutationFn: () => workflowOpsApi.createApprovalRequest({
      approvalType: reqType,
      title: reqTitle,
      description: 'Submitted from Approval Management Console',
      targetResourceType: 'CANDIDATE_APPLICATION',
    }),
    onSuccess: (ar) => {
      toast({ title: `Created approval request #${ar.id} (${ar.assignedRole})`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-approval-requests'] });
    },
  });

  const availMutation = useMutation({
    mutationFn: () => workflowOpsApi.checkAvailability(
      panelEmailsRaw.split(',').map((s) => s.trim()).filter(Boolean)
    ),
    onSuccess: () => toast({ title: 'Interviewer availability checked', type: 'success' }),
  });

  const scheduleInterviewMutation = useMutation({
    mutationFn: () => workflowOpsApi.scheduleInterview({
      title: interviewTitle,
      candidateEmail: candEmail,
      panelEmails: panelEmailsRaw.split(',').map((s) => s.trim()).filter(Boolean),
      scheduledAt: new Date(Date.now() + 86400000).toISOString(),
      durationMinutes: 45,
      feedbackSlaHours: 24,
    }),
    onSuccess: () => {
      toast({ title: 'Panel interview scheduled & notifications sent', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-assignments'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to schedule interview';
      toast({ title: msg, type: 'error' });
    },
  });

  const assignAssessmentMutation = useMutation({
    mutationFn: () => workflowOpsApi.assignAssessment({
      assessmentId: Number(assessmentId || assessments[0]?.id || 1),
      candidateEmail: candEmail,
      evaluatorEmail: panelEmailsRaw.split(',')[0]?.trim(),
      evaluationSlaHours: 48,
    }),
    onSuccess: () => {
      toast({ title: 'Coding assessment assigned & SLA timer started', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-assignments'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to assign assessment';
      toast({ title: msg, type: 'error' });
    },
  });

  const refreshAssignmentMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.refreshAssignment(id),
    onSuccess: (updated) => {
      toast({ title: `Assignment status: ${updated.status}`, type: 'info' });
      queryClient.invalidateQueries({ queryKey: ['phase18-assignments'] });
    },
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Approval Chains & Operations</h1>
        <p className="text-sm text-slate-500 mt-1">
          Configure sequential multi-level approval chains and orchestrate panel interviews and coding assessments.
        </p>
      </div>

      {/* Approval Chain Configurator */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <GitPullRequest className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Configure Approval Chain</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <input
              value={chainName}
              onChange={(e) => setChainName(e.target.value)}
              placeholder="Approval chain name"
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            />
            <div className="grid grid-cols-2 gap-3">
              <select value={approvalType} onChange={(e) => setApprovalType(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900">
                <option value="CANDIDATE_SHORTLISTING">CANDIDATE_SHORTLISTING</option>
                <option value="INTERVIEW_PROGRESSION">INTERVIEW_PROGRESSION</option>
                <option value="HIRING_MANAGER_APPROVAL">HIRING_MANAGER_APPROVAL</option>
                <option value="OFFER_APPROVAL">OFFER_APPROVAL</option>
                <option value="EXCEPTIONAL_DECISION">EXCEPTIONAL_DECISION</option>
              </select>
              <select value={approvalMode} onChange={(e) => setApprovalMode(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900">
                <option value="SINGLE_LEVEL">SINGLE_LEVEL</option>
                <option value="MULTI_LEVEL">MULTI_LEVEL</option>
                <option value="SEQUENTIAL">SEQUENTIAL</option>
              </select>
            </div>
            <div className="grid grid-cols-3 gap-2">
              <select value={level1Role} onChange={(e) => setLevel1Role(e.target.value)} className="rounded-lg border border-slate-200 px-2 py-1.5 text-xs">
                <option value="RECRUITER">L1: RECRUITER</option>
                <option value="HIRING_MANAGER">L1: HIRING_MANAGER</option>
                <option value="ORG_ADMIN">L1: ORG_ADMIN</option>
              </select>
              {approvalMode !== 'SINGLE_LEVEL' && (
                <>
                  <select value={level2Role} onChange={(e) => setLevel2Role(e.target.value)} className="rounded-lg border border-slate-200 px-2 py-1.5 text-xs">
                    <option value="HIRING_MANAGER">L2: HIRING_MANAGER</option>
                    <option value="ORG_ADMIN">L2: ORG_ADMIN</option>
                  </select>
                  <select value={level3Role} onChange={(e) => setLevel3Role(e.target.value)} className="rounded-lg border border-slate-200 px-2 py-1.5 text-xs">
                    <option value="ORG_ADMIN">L3: ORG_ADMIN</option>
                    <option value="HIRING_MANAGER">L3: HIRING_MANAGER</option>
                  </select>
                </>
              )}
            </div>
            <Button size="sm" onClick={() => createChainMutation.mutate()} disabled={createChainMutation.isPending}>
              <Plus className="h-4 w-4" /> Save Approval Workflow
            </Button>

            <div className="pt-3 border-t border-slate-100 space-y-2">
              <p className="text-xs font-semibold text-slate-700">Active Approval Chains ({chains.length})</p>
              {isLoading ? (
                <div className="h-16 rounded-xl bg-slate-100 animate-pulse" />
              ) : (
                chains.map((c) => (
                  <div key={c.id} className="rounded-xl border border-slate-200 p-3 bg-slate-50/70">
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-semibold text-slate-900">{c.name}</span>
                      <Badge variant="primary">{c.approvalMode}</Badge>
                    </div>
                    <p className="text-xs text-slate-500 mt-1">
                      {c.approvalType} • {c.levels.map((l) => `L${l.level}:${l.role}`).join(' → ')}
                    </p>
                  </div>
                ))
              )}
            </div>
          </CardContent>
        </Card>

        {/* Submit Standalone Approval Request */}
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <ShieldCheck className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Submit Approval Request</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <input
              value={reqTitle}
              onChange={(e) => setReqTitle(e.target.value)}
              placeholder="Approval request title"
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            />
            <select value={reqType} onChange={(e) => setReqType(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900">
              <option value="CANDIDATE_SHORTLISTING">CANDIDATE_SHORTLISTING</option>
              <option value="INTERVIEW_PROGRESSION">INTERVIEW_PROGRESSION</option>
              <option value="HIRING_MANAGER_APPROVAL">HIRING_MANAGER_APPROVAL</option>
              <option value="OFFER_APPROVAL">OFFER_APPROVAL</option>
              <option value="EXCEPTIONAL_DECISION">EXCEPTIONAL_DECISION</option>
            </select>
            <Button size="sm" onClick={() => createRequestMutation.mutate()} disabled={createRequestMutation.isPending}>
              Submit for Authorized Approval
            </Button>

            {/* Interview & Assessment Automation Panel */}
            <div className="pt-4 mt-4 border-t border-slate-200 space-y-3">
              <div className="flex items-center gap-2">
                <CalendarCheck className="h-4 w-4 text-blue-600" />
                <h3 className="text-sm font-semibold text-slate-900">Interview & Assessment Operations</h3>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                <input
                  value={candEmail}
                  onChange={(e) => setCandEmail(e.target.value)}
                  placeholder="Candidate email"
                  className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900"
                />
                <input
                  value={panelEmailsRaw}
                  onChange={(e) => setPanelEmailsRaw(e.target.value)}
                  placeholder="Panel / Evaluator emails (comma-separated)"
                  className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900"
                />
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                <input
                  value={interviewTitle}
                  onChange={(e) => setInterviewTitle(e.target.value)}
                  placeholder="Panel interview title"
                  className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900"
                />
                <select
                  value={assessmentId}
                  onChange={(e) => setAssessmentId(e.target.value)}
                  className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-900"
                >
                  {assessments.map((a) => (
                    <option key={a.id} value={String(a.id)}>Assessment: {a.title}</option>
                  ))}
                </select>
              </div>
              <div className="flex flex-wrap gap-2">
                <Button size="sm" variant="outline" onClick={() => availMutation.mutate()}>
                  Check Panel Availability
                </Button>
                <Button size="sm" onClick={() => scheduleInterviewMutation.mutate()}>
                  Schedule Panel Interview
                </Button>
                <Button size="sm" variant="secondary" onClick={() => assignAssessmentMutation.mutate()}>
                  <Code2 className="h-3.5 w-3.5" /> Assign Assessment
                </Button>
              </div>
              {availMutation.data && (
                <div className="rounded-xl bg-slate-50 border border-slate-200 p-2.5 text-xs space-y-1">
                  {availMutation.data.map((a) => (
                    <p key={a.email} className="text-slate-700">
                      <span className="font-semibold">{a.email}:</span> {a.detail}
                    </p>
                  ))}
                </div>
              )}
            </div>
          </CardContent>
        </Card>
      </div>

      {/* Tracked Interview & Assessment Assignments */}
      <Card>
        <CardHeader>
          <h2 className="text-base font-semibold text-slate-900">Tracked Interview Panels & Coding Assessments</h2>
          <Badge variant="outline">{assignments.length} tracked</Badge>
        </CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {assignments.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">No automated panel interviews or coding assessments scheduled yet.</p>
          ) : (
            assignments.map((op) => (
              <div key={op.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-semibold text-slate-900">{op.assignmentType}</span>
                    <Badge variant={op.status === 'COMPLETED' ? 'success' : op.status === 'OVERDUE' ? 'error' : 'primary'}>
                      {op.status}
                    </Badge>
                    {op.escalated && <Badge variant="warning">ESCALATED</Badge>}
                  </div>
                  <p className="text-xs text-slate-500 mt-0.5">
                    Candidate: {op.candidateEmail} • Evaluator: {op.evaluatorEmail || op.panelEmails || 'Unassigned'}
                    {op.dueAt ? ` • SLA Due: ${new Date(op.dueAt).toLocaleString()}` : ''}
                  </p>
                </div>
                <Button size="sm" variant="outline" onClick={() => refreshAssignmentMutation.mutate(op.id)}>
                  <RefreshCw className="h-3.5 w-3.5" /> Sync Status
                </Button>
              </div>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
};
