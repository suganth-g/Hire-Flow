import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Play, RefreshCw, XCircle, Eye, Search, Activity } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi } from '@/services/hireflowApi';

const PAGE_SIZE = 8;

export const WorkflowExecutionPage: React.FC = () => {
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(1);

  const [triggerOpen, setTriggerOpen] = useState(false);
  const [selectedWfId, setSelectedWfId] = useState<string>('');
  const [idempKey, setIdempKey] = useState(() => `exec-${Date.now()}`);
  const [simulateFailure, setSimulateFailure] = useState(false);
  const [simulateTimeout, setSimulateTimeout] = useState(false);

  const { data: executions = [], isLoading } = useQuery({
    queryKey: ['phase18-executions', statusFilter],
    queryFn: () => workflowOpsApi.listExecutions(statusFilter),
  });

  const { data: workflows = [] } = useQuery({
    queryKey: ['phase18-workflows-active'],
    queryFn: () => workflowOpsApi.listWorkflows('ACTIVE'),
  });

  const triggerMutation = useMutation({
    mutationFn: () => workflowOpsApi.triggerExecution({
      workflowId: selectedWfId ? Number(selectedWfId) : workflows[0]?.id,
      triggerEvent: 'MANUAL_TRIGGER',
      idempotencyKey: idempKey,
      simulateFailure,
      simulateTimeout,
    }),
    onSuccess: (run) => {
      toast({
        title: run.deduplicated ? `Deduplicated idempotent hit (#${run.id})` : `Execution #${run.id}: ${run.status}`,
        type: 'success',
      });
      setTriggerOpen(false);
      setIdempKey(`exec-${Date.now()}`);
      queryClient.invalidateQueries({ queryKey: ['phase18-executions'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Execution trigger failed';
      toast({ title: msg, type: 'error' });
    },
  });

  const retryMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.retryExecution(id),
    onSuccess: (run) => {
      toast({ title: `Retried execution #${run.id} -> ${run.status}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-executions'] });
    },
  });

  const cancelMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.cancelExecution(id),
    onSuccess: (run) => {
      toast({ title: `Execution #${run.id} cancelled`, type: 'info' });
      queryClient.invalidateQueries({ queryKey: ['phase18-executions'] });
    },
  });

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return executions.filter((e) =>
      !q || e.workflowName.toLowerCase().includes(q) || e.idempotencyKey.toLowerCase().includes(q) || e.triggerEvent.toLowerCase().includes(q)
    );
  }, [executions, search]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const pageItems = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  const badgeForStatus = (st: string) => {
    if (st === 'COMPLETED') return 'success';
    if (st === 'FAILED' || st === 'DEAD_LETTER' || st === 'TIMED_OUT') return 'error';
    if (st === 'WAITING_APPROVAL' || st === 'WAITING_MANUAL_DECISION') return 'warning';
    if (st === 'RUNNING') return 'primary';
    return 'default';
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Workflow Execution Engine</h1>
          <p className="text-sm text-slate-500 mt-1">
            Monitor pinned-version executions, idempotent event deduplication, retries, timeouts, and dead-letter recovery.
          </p>
        </div>
        <Button onClick={() => setTriggerOpen(true)}>
          <Play className="h-4 w-4" /> Trigger Workflow Run
        </Button>
      </div>

      <Card>
        <CardContent className="p-4 flex flex-col md:flex-row gap-3 items-center justify-between">
          <div className="relative w-full md:max-w-sm">
            <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              value={search}
              onChange={(e) => { setSearch(e.target.value); setPage(1); }}
              placeholder="Search workflow, event, or idempotency key..."
              className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-9 pr-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div className="flex flex-wrap gap-1.5">
            {['ALL', 'COMPLETED', 'WAITING_APPROVAL', 'WAITING_MANUAL_DECISION', 'FAILED', 'DEAD_LETTER', 'TIMED_OUT', 'CANCELLED'].map((st) => (
              <button
                key={st}
                onClick={() => { setStatusFilter(st); setPage(1); }}
                className={`px-2.5 py-1.5 rounded-xl text-xs font-medium cursor-pointer ${
                  statusFilter === st ? 'bg-blue-600 text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                }`}
              >
                {st}
              </button>
            ))}
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <Activity className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Execution Runs</h2>
          </div>
          <Badge variant="outline">{filtered.length} total</Badge>
        </CardHeader>
        <CardContent className="p-0 overflow-x-auto">
          {isLoading ? (
            <div className="p-6 text-sm text-slate-500">Loading execution history...</div>
          ) : pageItems.length === 0 ? (
            <div className="p-8 text-center text-sm text-slate-500">No workflow executions recorded for this filter.</div>
          ) : (
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500 uppercase">
                  <th className="py-3 px-4">Run</th>
                  <th className="py-3 px-4">Workflow & Version</th>
                  <th className="py-3 px-4">Trigger & Key</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">Attempts</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {pageItems.map((run) => (
                  <tr key={run.id} className="hover:bg-slate-50/70">
                    <td className="py-3 px-4 font-mono text-xs text-slate-700">#{run.id}</td>
                    <td className="py-3 px-4">
                      <p className="font-medium text-slate-900">{run.workflowName}</p>
                      <p className="text-xs text-slate-500">Pinned v{run.versionNumber} • Node: {run.currentNodeKey || '-'}</p>
                    </td>
                    <td className="py-3 px-4">
                      <p className="text-xs font-medium text-slate-800">{run.triggerEvent}</p>
                      <p className="text-[11px] font-mono text-slate-500 truncate max-w-[200px]">{run.idempotencyKey}</p>
                    </td>
                    <td className="py-3 px-4">
                      <Badge variant={badgeForStatus(run.status)}>{run.status}</Badge>
                    </td>
                    <td className="py-3 px-4 text-xs text-slate-600">{run.attemptCount} / {run.maxAttempts}</td>
                    <td className="py-3 px-4 text-right space-x-1.5 whitespace-nowrap">
                      <Button size="sm" variant="outline" onClick={() => navigate(`/workflows/executions/${run.id}`)}>
                        <Eye className="h-3.5 w-3.5" /> Details
                      </Button>
                      {['FAILED', 'DEAD_LETTER', 'TIMED_OUT'].includes(run.status) && (
                        <Button size="sm" variant="secondary" onClick={() => retryMutation.mutate(run.id)}>
                          <RefreshCw className="h-3.5 w-3.5" /> Retry
                        </Button>
                      )}
                      {!['COMPLETED', 'CANCELLED'].includes(run.status) && (
                        <Button size="sm" variant="danger" onClick={() => cancelMutation.mutate(run.id)}>
                          <XCircle className="h-3.5 w-3.5" /> Cancel
                        </Button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </CardContent>
      </Card>

      {totalPages > 1 && (
        <div className="flex items-center justify-between text-xs text-slate-500">
          <span>Page {safePage} of {totalPages}</span>
          <div className="flex gap-2">
            <Button size="sm" variant="outline" disabled={safePage <= 1} onClick={() => setPage((p) => p - 1)}>Previous</Button>
            <Button size="sm" variant="outline" disabled={safePage >= totalPages} onClick={() => setPage((p) => p + 1)}>Next</Button>
          </div>
        </div>
      )}

      <Modal
        open={triggerOpen}
        onClose={() => setTriggerOpen(false)}
        title="Trigger Workflow Execution"
        description="Reuses pinned active published workflow snapshot with idempotency protection."
      >
        <div className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Active Workflow</label>
            <select
              value={selectedWfId}
              onChange={(e) => setSelectedWfId(e.target.value)}
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            >
              {workflows.map((w) => (
                <option key={w.id} value={String(w.id)}>{w.name} (v{w.publishedVersion || w.activeVersion})</option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Idempotency Key</label>
            <input
              value={idempKey}
              onChange={(e) => setIdempKey(e.target.value)}
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm font-mono text-slate-900"
            />
          </div>
          <div className="space-y-2 pt-1">
            <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
              <input type="checkbox" checked={simulateFailure} onChange={(e) => setSimulateFailure(e.target.checked)} />
              Simulate stage failure (for retry & dead-letter recovery testing)
            </label>
            <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
              <input type="checkbox" checked={simulateTimeout} onChange={(e) => setSimulateTimeout(e.target.checked)} />
              Simulate stage SLA timeout
            </label>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button variant="outline" onClick={() => setTriggerOpen(false)}>Cancel</Button>
            <Button onClick={() => triggerMutation.mutate()} disabled={triggerMutation.isPending}>
              Start Execution
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
