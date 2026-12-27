import React, { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, CheckCircle2, Clock, AlertTriangle, RefreshCw, XCircle, ShieldCheck } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi } from '@/services/hireflowApi';

export const WorkflowExecutionDetailsPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const execId = Number(id);
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [decisionNotes, setDecisionNotes] = useState('Reviewed candidate scorecard and assessment results');

  const { data: execution, isLoading } = useQuery({
    queryKey: ['phase18-execution-detail', execId],
    queryFn: () => workflowOpsApi.getExecution(execId),
    enabled: Number.isFinite(execId) && execId > 0,
  });

  const decisionMutation = useMutation({
    mutationFn: (outcome: 'PROCEED' | 'HOLD' | 'REJECT') =>
      workflowOpsApi.submitManualDecision(execId, outcome, decisionNotes),
    onSuccess: (updated) => {
      toast({ title: `Human decision recorded -> ${updated.status}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-execution-detail', execId] });
      queryClient.invalidateQueries({ queryKey: ['phase18-executions'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to submit decision';
      toast({ title: msg, type: 'error' });
    },
  });

  const retryMutation = useMutation({
    mutationFn: () => workflowOpsApi.retryExecution(execId),
    onSuccess: (updated) => {
      toast({ title: `Retried -> ${updated.status}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-execution-detail', execId] });
    },
  });

  const cancelMutation = useMutation({
    mutationFn: () => workflowOpsApi.cancelExecution(execId),
    onSuccess: () => {
      toast({ title: 'Execution cancelled', type: 'info' });
      queryClient.invalidateQueries({ queryKey: ['phase18-execution-detail', execId] });
    },
  });

  if (isLoading || !execution) {
    return <div className="h-48 rounded-2xl border border-slate-200 bg-white animate-pulse" />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Button size="sm" variant="outline" onClick={() => navigate('/workflows/executions')}>
            <ArrowLeft className="h-4 w-4" /> Executions
          </Button>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-xl font-bold text-slate-900">Execution #{execution.id}: {execution.workflowName}</h1>
              <Badge variant={execution.status === 'COMPLETED' ? 'success' : execution.status === 'FAILED' || execution.status === 'DEAD_LETTER' ? 'error' : 'warning'}>
                {execution.status}
              </Badge>
            </div>
            <p className="text-xs text-slate-500 mt-0.5 font-mono">
              Version v{execution.versionNumber} • Key: {execution.idempotencyKey} • Attempts: {execution.attemptCount}/{execution.maxAttempts}
            </p>
          </div>
        </div>
        <div className="flex gap-2">
          {['FAILED', 'DEAD_LETTER', 'TIMED_OUT'].includes(execution.status) && (
            <Button size="sm" variant="secondary" onClick={() => retryMutation.mutate()}>
              <RefreshCw className="h-4 w-4" /> Manual Retry
            </Button>
          )}
          {!['COMPLETED', 'CANCELLED'].includes(execution.status) && (
            <Button size="sm" variant="danger" onClick={() => cancelMutation.mutate()}>
              <XCircle className="h-4 w-4" /> Cancel Run
            </Button>
          )}
        </div>
      </div>

      {/* Human Decision Gate Card */}
      {execution.status === 'WAITING_MANUAL_DECISION' && (
        <Card className="border-amber-300 bg-amber-50/40">
          <CardHeader>
            <div className="flex items-center gap-2">
              <ShieldCheck className="h-5 w-5 text-amber-600" />
              <h2 className="text-base font-semibold text-slate-900">Manual Human Decision Required</h2>
            </div>
            <Badge variant="warning">Paused at {execution.currentNodeKey}</Badge>
          </CardHeader>
          <CardContent className="space-y-4">
            <p className="text-xs text-slate-600">
              HireFlow never makes automated final hiring or rejection decisions. Record an explicit human decision to resume or stop this execution.
            </p>
            <input
              value={decisionNotes}
              onChange={(e) => setDecisionNotes(e.target.value)}
              placeholder="Decision rationale / hiring notes..."
              className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-900"
            />
            <div className="flex flex-wrap gap-2">
              <Button size="sm" variant="success" onClick={() => decisionMutation.mutate('PROCEED')}>
                Proceed to Completion
              </Button>
              <Button size="sm" variant="outline" onClick={() => decisionMutation.mutate('HOLD')}>
                Place on Hold
              </Button>
              <Button size="sm" variant="danger" onClick={() => decisionMutation.mutate('REJECT')}>
                Reject Progression
              </Button>
            </div>
          </CardContent>
        </Card>
      )}

      {execution.status === 'WAITING_APPROVAL' && (
        <div className="rounded-2xl border border-blue-200 bg-blue-50/70 p-4 flex items-center justify-between">
          <div className="text-xs text-slate-700">
            <span className="font-semibold text-slate-900">Awaiting Sequential Approval:</span> Once authorized approvers approve in Pending Approvals, this execution resumes automatically.
          </div>
          <Button size="sm" onClick={() => navigate('/workflows/pending-approvals')}>
            Open Pending Approvals
          </Button>
        </div>
      )}

      {(execution.errorMessage || execution.deadLetterReason) && (
        <div className="rounded-2xl border border-red-200 bg-red-50 p-4 text-xs text-red-700 space-y-1">
          {execution.errorMessage && <p><span className="font-semibold">Error:</span> {execution.errorMessage}</p>}
          {execution.deadLetterReason && <p><span className="font-semibold">Dead-Letter Queue Reason:</span> {execution.deadLetterReason}</p>}
        </div>
      )}

      {/* Execution Timeline */}
      <Card>
        <CardHeader>
          <h2 className="text-base font-semibold text-slate-900">Execution Step Timeline</h2>
          <Badge variant="outline">{execution.steps.length} steps</Badge>
        </CardHeader>
        <CardContent className="space-y-4">
          {execution.steps.map((step) => (
            <div key={step.id} className="flex gap-4 items-start border border-slate-200 rounded-xl p-4 bg-white">
              <div className="mt-0.5">
                {step.status === 'COMPLETED' ? (
                  <CheckCircle2 className="h-5 w-5 text-emerald-600" />
                ) : step.status === 'FAILED' || step.status === 'TIMED_OUT' ? (
                  <AlertTriangle className="h-5 w-5 text-red-600" />
                ) : (
                  <Clock className="h-5 w-5 text-amber-600" />
                )}
              </div>
              <div className="flex-1 space-y-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="text-sm font-semibold text-slate-900">{step.nodeLabel}</span>
                    <span className="ml-2 text-xs font-mono text-slate-500">({step.nodeType})</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="text-xs text-slate-500">{step.durationMs} ms</span>
                    <Badge variant={step.status === 'COMPLETED' ? 'success' : step.status === 'FAILED' ? 'error' : 'warning'}>
                      {step.status}
                    </Badge>
                  </div>
                </div>
                {step.outputSummary && <p className="text-xs text-slate-600">{step.outputSummary}</p>}
                {step.errorMessage && <p className="text-xs text-red-600">{step.errorMessage}</p>}
                <p className="text-[11px] text-slate-400">
                  Attempt #{step.attemptCount} {step.dueAt ? `• SLA Due: ${new Date(step.dueAt).toLocaleString()}` : ''}
                </p>
              </div>
            </div>
          ))}
        </CardContent>
      </Card>
    </div>
  );
};
