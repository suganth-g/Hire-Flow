import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Workflow, Plus, Copy, Archive, Play, Power, Search, Edit3, ShieldCheck, CheckCircle2, Sparkles,
} from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi, type WorkflowSummaryDto } from '@/services/hireflowApi';

const PAGE_SIZE = 6;

const CONDITION_FIELDS = [
  'application.stage',
  'candidate.skillsCount',
  'candidate.experienceYears',
  'match.score',
  'assessment.passed',
  'assessment.score',
  'interview.rating',
  'job.vacancies',
];

const CONDITION_OPERATORS = ['EQUALS', 'NOT_EQUALS', 'IN', 'GREATER_THAN', 'GREATER_THAN_OR_EQUAL', 'LESS_THAN', 'CONTAINS'];

const SAFE_RULE_ACTIONS = [
  'CREATE_TASK',
  'ASSIGN_REVIEWER',
  'ASSIGN_ASSESSMENT',
  'SCHEDULE_INTERVIEW',
  'NOTIFY_TEAM',
  'NOTIFY_CANDIDATE',
  'CREATE_APPROVAL_REQUEST',
  'ESCALATE',
  'PREPARE_OFFER_PACKET',
];

export const WorkflowManagementPage: React.FC = () => {
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [page, setPage] = useState(1);

  const [createOpen, setCreateOpen] = useState(false);
  const [newName, setNewName] = useState('');
  const [newDesc, setNewDesc] = useState('');
  const [newCategory, setNewCategory] = useState('HIRING_PIPELINE');
  const [confirmTarget, setConfirmTarget] = useState<{ wf: WorkflowSummaryDto; nextStatus: string } | null>(null);

  // Rule creation state
  const [ruleName, setRuleName] = useState('Notify Recruiter on Shortlist');
  const [ruleTrigger, setRuleTrigger] = useState('STAGE_CHANGED');
  const [ruleField, setRuleField] = useState('application.stage');
  const [ruleOperator, setRuleOperator] = useState('EQUALS');
  const [ruleValue, setRuleValue] = useState('SHORTLISTED');
  const [ruleAction, setRuleAction] = useState('CREATE_TASK');
  const [ruleWorkflowId, setRuleWorkflowId] = useState<string>('');
  const [ruleHumanApproval, setRuleHumanApproval] = useState(true);

  const { data: workflows = [], isLoading, error } = useQuery({
    queryKey: ['phase18-workflows', statusFilter],
    queryFn: () => workflowOpsApi.listWorkflows(statusFilter),
  });

  const { data: rules = [] } = useQuery({
    queryKey: ['phase18-rules'],
    queryFn: () => workflowOpsApi.listRules(),
  });

  const createMutation = useMutation({
    mutationFn: () => workflowOpsApi.createWorkflow({
      name: newName,
      description: newDesc,
      category: newCategory,
    }),
    onSuccess: (created) => {
      toast({ title: 'Workflow created', description: `Opened ${created.summary.name} in builder`, type: 'success' });
      setCreateOpen(false);
      setNewName('');
      setNewDesc('');
      queryClient.invalidateQueries({ queryKey: ['phase18-workflows'] });
      navigate(`/workflows/builder/${created.summary.id}`);
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to create workflow';
      toast({ title: msg, type: 'error' });
    },
  });

  const duplicateMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.duplicateWorkflow(id),
    onSuccess: (copy) => {
      toast({ title: `Duplicated as ${copy.summary.name}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-workflows'] });
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => workflowOpsApi.updateStatus(id, status),
    onSuccess: (updated) => {
      toast({ title: `Workflow status set to ${updated.status}`, type: 'success' });
      setConfirmTarget(null);
      queryClient.invalidateQueries({ queryKey: ['phase18-workflows'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Status transition rejected';
      toast({ title: msg, type: 'error' });
    },
  });

  const triggerMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.triggerExecution({
      workflowId: id,
      triggerEvent: 'MANUAL_UI_RUN',
      idempotencyKey: `ui-wf-${id}-${Date.now()}`,
    }),
    onSuccess: (run) => {
      toast({ title: `Started execution #${run.id} (${run.status})`, type: 'success' });
      navigate(`/workflows/executions/${run.id}`);
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Unable to execute workflow';
      toast({ title: msg, type: 'error' });
    },
  });

  const createRuleMutation = useMutation({
    mutationFn: () => workflowOpsApi.createRule({
      workflowId: ruleWorkflowId ? Number(ruleWorkflowId) : undefined,
      name: ruleName,
      triggerEvent: ruleTrigger,
      conditionField: ruleField,
      conditionOperator: ruleOperator,
      conditionValue: ruleValue,
      actionType: ruleAction,
      requiresHumanApproval: ruleHumanApproval,
    }),
    onSuccess: () => {
      toast({ title: 'Recruitment automation rule saved', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-rules'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Rule rejected';
      toast({ title: msg, type: 'error' });
    },
  });

  const toggleRuleMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) => workflowOpsApi.toggleRule(id, enabled),
    onSuccess: () => {
      toast({ title: 'Rule status updated', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-rules'] });
    },
  });

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return workflows.filter((w) =>
      !q || w.name.toLowerCase().includes(q) || (w.description || '').toLowerCase().includes(q) || w.category.toLowerCase().includes(q)
    );
  }, [workflows, search]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const pageItems = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  const statusBadge = (s: string) => {
    if (s === 'ACTIVE') return 'success';
    if (s === 'DRAFT') return 'primary';
    if (s === 'INACTIVE') return 'warning';
    return 'default';
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Workflow Operations & Rules</h1>
          <p className="text-sm text-slate-500 mt-1">
            Configure multi-stage hiring workflows, versioned rules, and safe event triggers with human decision gates.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => navigate('/workflows/executions')}>
            <Play className="h-4 w-4" /> Executions
          </Button>
          <Button onClick={() => setCreateOpen(true)}>
            <Plus className="h-4 w-4" /> New Workflow
          </Button>
        </div>
      </div>

      {/* Human Oversight Policy Notice */}
      <div className="flex items-start gap-3 rounded-2xl border border-blue-200 bg-blue-50/60 p-4">
        <ShieldCheck className="h-5 w-5 text-blue-600 shrink-0 mt-0.5" />
        <div className="text-xs text-slate-700 leading-relaxed">
          <span className="font-semibold text-slate-900">Enterprise Human-in-the-Loop Governance:</span> Automated final hiring or rejection
          actions are blocked by backend validation. Workflows support allowlisted safe conditions and pause cleanly at{' '}
          <code className="font-mono text-blue-700">APPROVAL</code> and <code className="font-mono text-blue-700">MANUAL_DECISION</code> gates.
        </div>
      </div>

      {/* Filter & Search Bar */}
      <Card>
        <CardContent className="p-4 flex flex-col sm:flex-row gap-3 items-center justify-between">
          <div className="relative w-full sm:max-w-sm">
            <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={search}
              onChange={(e) => { setSearch(e.target.value); setPage(1); }}
              placeholder="Search workflows by name or category..."
              className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-9 pr-3 py-2 text-sm text-slate-900 focus:border-blue-500 focus:bg-white focus:outline-none"
            />
          </div>
          <div className="flex flex-wrap gap-1.5">
            {['ALL', 'ACTIVE', 'DRAFT', 'INACTIVE', 'ARCHIVED'].map((st) => (
              <button
                key={st}
                onClick={() => { setStatusFilter(st); setPage(1); }}
                className={`px-3 py-1.5 rounded-xl text-xs font-medium transition-colors cursor-pointer ${
                  statusFilter === st
                    ? 'bg-blue-600 text-white'
                    : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                }`}
              >
                {st}
              </button>
            ))}
          </div>
        </CardContent>
      </Card>

      {/* Workflows Grid */}
      {isLoading ? (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {[1, 2].map((i) => (
            <div key={i} className="h-44 rounded-2xl border border-slate-200 bg-white animate-pulse" />
          ))}
        </div>
      ) : error ? (
        <Card>
          <CardContent className="p-8 text-center text-sm text-red-600">
            Unable to load organization workflows. Verify your organization membership and try again.
          </CardContent>
        </Card>
      ) : pageItems.length === 0 ? (
        <Card>
          <CardContent className="p-10 text-center space-y-3">
            <Workflow className="h-10 w-10 text-slate-300 mx-auto" />
            <p className="text-sm font-semibold text-slate-900">No workflows match this filter</p>
            <p className="text-xs text-slate-500">Create a visual recruitment workflow or clear the status filter.</p>
          </CardContent>
        </Card>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {pageItems.map((wf) => (
            <Card key={wf.id} className="hover:border-blue-300 transition-colors">
              <CardContent className="p-5 flex flex-col justify-between h-full gap-4">
                <div className="space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h3 className="text-base font-semibold text-slate-900">{wf.name}</h3>
                      <p className="text-xs text-slate-500 mt-0.5 line-clamp-2">{wf.description || 'No description provided'}</p>
                    </div>
                    <Badge variant={statusBadge(wf.status)}>{wf.status}</Badge>
                  </div>
                  <div className="flex flex-wrap gap-2 pt-1 text-xs text-slate-600">
                    <span className="rounded-lg bg-slate-100 px-2 py-0.5">v{wf.activeVersion} active</span>
                    {wf.publishedVersion && (
                      <span className="rounded-lg bg-emerald-50 text-emerald-700 px-2 py-0.5">v{wf.publishedVersion} published</span>
                    )}
                    <span className="rounded-lg bg-slate-100 px-2 py-0.5">{wf.stageCount} stages</span>
                    <span className="rounded-lg bg-slate-100 px-2 py-0.5">{wf.executionCount} runs</span>
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 pt-3 border-t border-slate-100">
                  <div className="flex flex-wrap gap-1.5">
                    <Button size="sm" variant="outline" onClick={() => navigate(`/workflows/builder/${wf.id}`)}>
                      <Edit3 className="h-3.5 w-3.5" /> Builder
                    </Button>
                    <Button size="sm" variant="secondary" onClick={() => duplicateMutation.mutate(wf.id)}>
                      <Copy className="h-3.5 w-3.5" /> Duplicate
                    </Button>
                    {wf.status === 'ACTIVE' && (
                      <Button size="sm" onClick={() => triggerMutation.mutate(wf.id)}>
                        <Play className="h-3.5 w-3.5" /> Run
                      </Button>
                    )}
                  </div>
                  <div className="flex gap-1.5">
                    {wf.status === 'ACTIVE' ? (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => setConfirmTarget({ wf, nextStatus: 'INACTIVE' })}
                        title="Deactivate"
                      >
                        <Power className="h-3.5 w-3.5 text-amber-600" />
                      </Button>
                    ) : wf.publishedVersion && wf.status !== 'ARCHIVED' ? (
                      <Button
                        size="sm"
                        variant="success"
                        onClick={() => statusMutation.mutate({ id: wf.id, status: 'ACTIVE' })}
                      >
                        Activate
                      </Button>
                    ) : null}
                    {wf.status !== 'ARCHIVED' && (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => setConfirmTarget({ wf, nextStatus: 'ARCHIVED' })}
                        title="Archive"
                      >
                        <Archive className="h-3.5 w-3.5 text-slate-500" />
                      </Button>
                    )}
                  </div>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-between text-xs text-slate-500">
          <span>Showing page {safePage} of {totalPages} ({filtered.length} workflows)</span>
          <div className="flex gap-2">
            <Button size="sm" variant="outline" disabled={safePage <= 1} onClick={() => setPage((p) => p - 1)}>Previous</Button>
            <Button size="sm" variant="outline" disabled={safePage >= totalPages} onClick={() => setPage((p) => p + 1)}>Next</Button>
          </div>
        </div>
      )}

      {/* Configurable Recruitment Automation Rules */}
      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Event-Driven Recruitment Automation Rules</h2>
          </div>
          <Badge variant="outline">{rules.length} configured</Badge>
        </CardHeader>
        <CardContent className="space-y-5">
          <div className="grid grid-cols-1 md:grid-cols-3 lg:grid-cols-6 gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
            <input
              value={ruleName}
              onChange={(e) => setRuleName(e.target.value)}
              placeholder="Rule name"
              className="rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs text-slate-900 md:col-span-2"
            />
            <select
              value={ruleTrigger}
              onChange={(e) => setRuleTrigger(e.target.value)}
              className="rounded-lg border border-slate-200 bg-white px-2.5 py-2 text-xs text-slate-900"
            >
              <option value="APPLICATION_SUBMITTED">APPLICATION_SUBMITTED</option>
              <option value="STAGE_CHANGED">STAGE_CHANGED</option>
              <option value="INTERVIEW_SCHEDULED">INTERVIEW_SCHEDULED</option>
              <option value="ASSESSMENT_ASSIGNED">ASSESSMENT_ASSIGNED</option>
              <option value="FEEDBACK_OVERDUE">FEEDBACK_OVERDUE</option>
              <option value="APPROVAL_REQUESTED">APPROVAL_REQUESTED</option>
              <option value="OFFER_PREP_STARTED">OFFER_PREP_STARTED</option>
            </select>
            <select
              value={ruleField}
              onChange={(e) => setRuleField(e.target.value)}
              className="rounded-lg border border-slate-200 bg-white px-2.5 py-2 text-xs text-slate-900"
            >
              {CONDITION_FIELDS.map((f) => <option key={f} value={f}>{f}</option>)}
            </select>
            <div className="flex gap-1.5">
              <select
                value={ruleOperator}
                onChange={(e) => setRuleOperator(e.target.value)}
                className="w-24 rounded-lg border border-slate-200 bg-white px-2 py-2 text-xs text-slate-900"
              >
                {CONDITION_OPERATORS.map((op) => <option key={op} value={op}>{op}</option>)}
              </select>
              <input
                value={ruleValue}
                onChange={(e) => setRuleValue(e.target.value)}
                placeholder="Value"
                className="w-full rounded-lg border border-slate-200 bg-white px-2.5 py-2 text-xs text-slate-900"
              />
            </div>
            <select
              value={ruleAction}
              onChange={(e) => setRuleAction(e.target.value)}
              className="rounded-lg border border-slate-200 bg-white px-2.5 py-2 text-xs text-slate-900"
            >
              {SAFE_RULE_ACTIONS.map((a) => <option key={a} value={a}>{a}</option>)}
            </select>

            <select
              value={ruleWorkflowId}
              onChange={(e) => setRuleWorkflowId(e.target.value)}
              className="rounded-lg border border-slate-200 bg-white px-2.5 py-2 text-xs text-slate-900 md:col-span-2"
            >
              <option value="">Standalone action (no linked workflow)</option>
              {workflows.map((w) => (
                <option key={w.id} value={String(w.id)}>Launch: {w.name} ({w.status})</option>
              ))}
            </select>
            <label className="flex items-center gap-2 text-xs text-slate-700 md:col-span-2 cursor-pointer">
              <input
                type="checkbox"
                checked={ruleHumanApproval}
                onChange={(e) => setRuleHumanApproval(e.target.checked)}
                className="rounded border-slate-300 text-blue-600"
              />
              Require human approval gate before sensitive transitions
            </label>
            <div className="md:col-span-2 flex justify-end">
              <Button size="sm" onClick={() => createRuleMutation.mutate()} disabled={createRuleMutation.isPending}>
                <CheckCircle2 className="h-3.5 w-3.5" /> Add Automation Rule
              </Button>
            </div>
          </div>

          <div className="divide-y divide-slate-100 border border-slate-200 rounded-xl bg-white">
            {rules.length === 0 ? (
              <p className="p-4 text-xs text-slate-500">No automation rules configured yet.</p>
            ) : (
              rules.map((r) => (
                <div key={r.id} className="p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-medium text-slate-900">{r.name}</span>
                      <Badge variant={r.enabled ? 'success' : 'default'}>{r.enabled ? 'ENABLED' : 'PAUSED'}</Badge>
                    </div>
                    <p className="text-xs text-slate-500 mt-0.5">
                      Trigger <code className="font-mono text-slate-700">{r.triggerEvent}</code> • Condition{' '}
                      <code className="font-mono text-slate-700">
                        {r.conditionField || 'ALWAYS'} {r.conditionOperator || ''} {r.conditionValue || ''}
                      </code>{' '}
                      → Action <code className="font-mono text-blue-700">{r.actionType}</code>
                    </p>
                  </div>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => toggleRuleMutation.mutate({ id: r.id, enabled: !r.enabled })}
                  >
                    {r.enabled ? 'Pause Rule' : 'Enable Rule'}
                  </Button>
                </div>
              ))
            )}
          </div>
        </CardContent>
      </Card>

      {/* Create Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create Recruitment Workflow"
        description="Starts in DRAFT state with editable stage nodes and connections."
      >
        <div className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Workflow Name</label>
            <input
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              placeholder="e.g., Backend Engineering Enterprise Pipeline"
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Category</label>
            <select
              value={newCategory}
              onChange={(e) => setNewCategory(e.target.value)}
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            >
              <option value="HIRING_PIPELINE">HIRING_PIPELINE</option>
              <option value="CAMPUS_RECRUITMENT">CAMPUS_RECRUITMENT</option>
              <option value="EXECUTIVE_SEARCH">EXECUTIVE_SEARCH</option>
              <option value="INTERNSHIP_ASSESSMENT">INTERNSHIP_ASSESSMENT</option>
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Description</label>
            <textarea
              value={newDesc}
              onChange={(e) => setNewDesc(e.target.value)}
              rows={3}
              placeholder="Describe stages, human approvals, and SLA policies..."
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button variant="outline" onClick={() => setCreateOpen(false)}>Cancel</Button>
            <Button onClick={() => createMutation.mutate()} disabled={!newName.trim() || createMutation.isPending}>
              Create & Open Visual Builder
            </Button>
          </div>
        </div>
      </Modal>

      {/* Confirm Status Modal */}
      <Modal
        open={Boolean(confirmTarget)}
        onClose={() => setConfirmTarget(null)}
        title={`Confirm ${confirmTarget?.nextStatus} Action`}
        maxWidth="sm"
      >
        <div className="space-y-4">
          <p className="text-sm text-slate-600">
            Are you sure you want to change <span className="font-semibold text-slate-900">{confirmTarget?.wf.name}</span> to{' '}
            <span className="font-semibold">{confirmTarget?.nextStatus}</span>? Existing running executions stay pinned to their snapshot version.
          </p>
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setConfirmTarget(null)}>Cancel</Button>
            <Button
              variant={confirmTarget?.nextStatus === 'ARCHIVED' ? 'danger' : 'primary'}
              onClick={() => confirmTarget && statusMutation.mutate({ id: confirmTarget.wf.id, status: confirmTarget.nextStatus })}
            >
              Confirm
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
