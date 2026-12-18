import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Workflow, Bot, Code2, ShieldAlert, CheckCircle2, Play, BookOpen } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { interviewsApi, phase12AiApi } from '@/services/hireflowApi';

type TabKey = 'workflows' | 'copilot' | 'assistants';

export const WorkflowCopilotPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [tab, setTab] = useState<TabKey>('workflows');

  // Workflow inputs
  const [wfName, setWfName] = useState('Shortlist Notification & Task Rule');
  const [wfTrigger, setWfTrigger] = useState('STAGE_SHORTLISTED');
  const [wfAction, setWfAction] = useState('CREATE_TASK');
  const [requireApproval, setRequireApproval] = useState(true);

  // Copilot inputs
  const [docTitle, setDocTitle] = useState('Backend Hiring Rubric');
  const [docContent, setDocContent] = useState('All backend candidates are evaluated on SQL optimization, transaction boundaries, and automated testing.');
  const [copilotQuery, setCopilotQuery] = useState('What are the evaluation criteria in our Backend Hiring Rubric?');

  // Assistant inputs
  const [interviewId, setInterviewId] = useState(1);
  const [prepRole, setPrepRole] = useState('Senior Java Engineer');
  const [notesInput, setNotesInput] = useState('Candidate designed idempotent REST endpoints using database constraints and indexed PostgreSQL queries.');
  const [codeSnippet, setCodeSnippet] = useState('for (int i = 0; i < n; i++) { map.put(nums[i], i); }');

  const { data: workflows = [] } = useQuery({
    queryKey: ['phase12-workflows'],
    queryFn: () => phase12AiApi.listWorkflows(),
    retry: false,
  });

  const { data: executions = [] } = useQuery({
    queryKey: ['phase12-wf-executions'],
    queryFn: () => phase12AiApi.listWorkflowExecutions(),
    retry: false,
  });

  const { data: docs = [] } = useQuery({
    queryKey: ['phase12-knowledge'],
    queryFn: () => phase12AiApi.listKnowledge(),
    retry: false,
  });

  const { data: copilotHistory = [] } = useQuery({
    queryKey: ['phase12-copilot-history'],
    queryFn: () => phase12AiApi.copilotHistory(),
    retry: false,
  });

  const { data: interviews = [] } = useQuery({
    queryKey: ['interviews-for-ai'],
    queryFn: () => interviewsApi.list(),
    retry: false,
  });

  const createWfMutation = useMutation({
    mutationFn: () => phase12AiApi.createWorkflow({
      name: wfName, triggerEvent: wfTrigger, actionType: wfAction,
      requireHumanApproval: requireApproval, enabled: true,
    }),
    onSuccess: () => {
      toast({ title: 'Workflow automation rule created', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-workflows'] });
    },
  });

  const triggerWfMutation = useMutation({
    mutationFn: (id: number) => phase12AiApi.triggerWorkflow({
      workflowId: id, idempotencyKey: `ui-${id}-${Date.now()}`, loopDepth: 0, payloadSummary: 'Triggered from HireFlow UI',
    }),
    onSuccess: () => {
      toast({ title: 'Workflow executed', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-wf-executions'] });
    },
  });

  const approveExecMutation = useMutation({
    mutationFn: (execId: number) => phase12AiApi.approveWorkflowExecution(execId),
    onSuccess: () => {
      toast({ title: 'Workflow approved and completed', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-wf-executions'] });
    },
  });

  const addKnowledgeMutation = useMutation({
    mutationFn: () => phase12AiApi.addKnowledge({
      title: docTitle, category: 'HIRING_RUBRIC', content: docContent, approved: true,
    }),
    onSuccess: () => {
      toast({ title: 'Knowledge document indexed', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-knowledge'] });
    },
  });

  const askCopilotMutation = useMutation({
    mutationFn: () => phase12AiApi.askCopilot({ message: copilotQuery }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['phase12-copilot-history'] });
    },
  });

  const confirmCopilotMutation = useMutation({
    mutationFn: (convId: number) => phase12AiApi.confirmCopilotAction(convId),
    onSuccess: () => {
      toast({ title: 'Copilot action confirmed', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-copilot-history'] });
    },
  });

  const prepMutation = useMutation({
    mutationFn: () => phase12AiApi.generateInterviewPrep({ interviewId, jobRole: prepRole, difficulty: 'MEDIUM' }),
    onSuccess: () => toast({ title: 'Interview preparation generated', type: 'success' }),
  });

  const analyzeRespMutation = useMutation({
    mutationFn: () => phase12AiApi.analyzeInterviewResponses({ interviewId, candidateResponsesText: notesInput }),
    onSuccess: () => toast({ title: 'Evidence-grounded analysis saved for review', type: 'success' }),
  });

  const codingAssistMutation = useMutation({
    mutationFn: () => phase12AiApi.assistOnCode({ language: 'Java', sourceCode: codeSnippet, mode: 'HINTS_AND_COMPLEXITY' }),
    onSuccess: () => toast({ title: 'Complexity & debugging guidance ready', type: 'success' }),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Autonomous Workflows, RAG Copilot &amp; Assistants</h1>
        <p className="text-sm text-slate-500 mt-1">
          Configure event-driven recruitment rules, query tenant-scoped RAG documentation, and generate interview/coding assistance.
        </p>
      </div>

      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        {[
          { key: 'workflows', label: 'Workflow Automation', icon: Workflow },
          { key: 'copilot', label: 'RAG Recruitment Copilot', icon: Bot },
          { key: 'assistants', label: 'Interview & Coding AI', icon: Code2 },
        ].map(({ key, label, icon: Icon }) => (
          <button
            key={key}
            onClick={() => setTab(key as TabKey)}
            className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold transition ${
              tab === key
                ? 'bg-blue-600 text-white shadow-sm'
                : 'bg-white border border-slate-200 text-slate-600 hover:bg-slate-50'
            }`}
          >
            <Icon className="h-3.5 w-3.5" /> {label}
          </button>
        ))}
      </div>

      {tab === 'workflows' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <Card>
            <CardHeader><span className="text-sm font-semibold text-slate-900">Create Workflow Rule</span></CardHeader>
            <CardContent className="space-y-3">
              <input value={wfName} onChange={(e) => setWfName(e.target.value)} className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" placeholder="Rule Name" />
              <div className="grid grid-cols-2 gap-3">
                <select value={wfTrigger} onChange={(e) => setWfTrigger(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900">
                  <option value="STAGE_SHORTLISTED">STAGE_SHORTLISTED</option>
                  <option value="ASSESSMENT_PASSED">ASSESSMENT_PASSED</option>
                  <option value="INTERVIEW_SCHEDULED">INTERVIEW_SCHEDULED</option>
                </select>
                <select value={wfAction} onChange={(e) => setWfAction(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900">
                  <option value="CREATE_TASK">CREATE_TASK</option>
                  <option value="NOTIFY_TEAM">NOTIFY_TEAM</option>
                  <option value="SEND_REMINDER">SEND_REMINDER</option>
                </select>
              </div>
              <label className="flex items-center gap-2 text-xs text-slate-700">
                <input type="checkbox" checked={requireApproval} onChange={(e) => setRequireApproval(e.target.checked)} />
                Require human approval before final execution
              </label>
              <Button onClick={() => createWfMutation.mutate()}>Save Workflow Rule</Button>

              <div className="pt-3 space-y-2">
                {workflows.map((w: { id: number; name: string; triggerEvent: string; actionType: string; enabled: boolean }) => (
                  <div key={w.id} className="rounded-xl border border-slate-200 p-3 flex items-center justify-between">
                    <div>
                      <p className="text-xs font-semibold text-slate-900">{w.name}</p>
                      <p className="text-[11px] text-slate-500">{w.triggerEvent} → {w.actionType}</p>
                    </div>
                    <Button size="sm" variant="secondary" onClick={() => triggerWfMutation.mutate(w.id)}>
                      <Play className="h-3 w-3" /> Run
                    </Button>
                  </div>
                ))}
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader><span className="text-sm font-semibold text-slate-900">Execution History &amp; Human Approvals</span></CardHeader>
            <CardContent className="space-y-3">
              {executions.map((ex: { id: number; triggerEvent: string; status: string; resultMessage: string }) => (
                <div key={ex.id} className="rounded-xl border border-slate-200 p-3 space-y-1.5">
                  <div className="flex justify-between">
                    <span className="text-xs font-semibold text-slate-900">{ex.triggerEvent} (#{ex.id})</span>
                    <Badge variant={ex.status === 'COMPLETED' ? 'success' : 'warning'}>{ex.status}</Badge>
                  </div>
                  <p className="text-xs text-slate-600">{ex.resultMessage}</p>
                  {ex.status === 'AWAITING_HUMAN_APPROVAL' && (
                    <Button size="sm" onClick={() => approveExecMutation.mutate(ex.id)}>Approve Execution</Button>
                  )}
                </div>
              ))}
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'copilot' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <Card>
            <CardHeader><span className="text-sm font-semibold text-slate-900 flex items-center gap-1.5"><BookOpen className="h-4 w-4 text-blue-600" /> Organization Knowledge Base ({docs.length})</span></CardHeader>
            <CardContent className="space-y-3">
              <input value={docTitle} onChange={(e) => setDocTitle(e.target.value)} className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" placeholder="Document Title" />
              <textarea rows={3} value={docContent} onChange={(e) => setDocContent(e.target.value)} className="w-full rounded-lg border border-slate-300 bg-white p-3 text-sm text-slate-900" />
              <Button onClick={() => addKnowledgeMutation.mutate()}>Add Approved Document</Button>
              <div className="space-y-2 pt-2">
                {docs.map((d: { id: number; title: string; category: string }) => (
                  <div key={d.id} className="rounded-lg border border-slate-200 p-2.5 text-xs flex justify-between">
                    <span className="font-medium text-slate-900">{d.title}</span>
                    <Badge variant="primary">{d.category}</Badge>
                  </div>
                ))}
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader><span className="text-sm font-semibold text-slate-900">Ask Tenant-Isolated Copilot</span></CardHeader>
            <CardContent className="space-y-3">
              <div className="flex gap-2">
                <input value={copilotQuery} onChange={(e) => setCopilotQuery(e.target.value)} className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
                <Button onClick={() => askCopilotMutation.mutate()}>Ask</Button>
              </div>
              <div className="space-y-3 max-h-96 overflow-y-auto">
                {copilotHistory.map((c: { conversationId: number; userMessage: string; assistantReply: string; promptInjectionBlocked: boolean; requiresConfirmation: boolean; confirmed: boolean }) => (
                  <div key={c.conversationId} className="rounded-xl border border-slate-200 p-3 space-y-2">
                    <p className="text-xs font-semibold text-slate-900">You: {c.userMessage}</p>
                    {c.promptInjectionBlocked && (
                      <Badge variant="error"><ShieldAlert className="h-3 w-3" /> Prompt Injection Blocked</Badge>
                    )}
                    <p className="text-xs text-slate-700 whitespace-pre-line">{c.assistantReply}</p>
                    {c.requiresConfirmation && !c.confirmed && (
                      <Button size="sm" onClick={() => confirmCopilotMutation.mutate(c.conversationId)}>Confirm Action</Button>
                    )}
                  </div>
                ))}
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'assistants' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <Card>
            <CardHeader><span className="text-sm font-semibold text-slate-900">Interview Prep &amp; Answer Evidence Analysis</span></CardHeader>
            <CardContent className="space-y-3">
              <select value={interviewId} onChange={(e) => setInterviewId(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900">
                {interviews.map((i) => <option key={i.id} value={i.id}>{i.title} (#{i.id})</option>)}
                {interviews.length === 0 && <option value={1}>Interview #1</option>}
              </select>
              <input value={prepRole} onChange={(e) => setPrepRole(e.target.value)} className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" placeholder="Target Role" />
              <textarea rows={3} value={notesInput} onChange={(e) => setNotesInput(e.target.value)} className="w-full rounded-lg border border-slate-300 bg-white p-3 text-sm text-slate-900" />
              <div className="flex flex-wrap gap-2">
                <Button onClick={() => prepMutation.mutate()}>Generate Interview Prep</Button>
                <Button variant="secondary" onClick={() => analyzeRespMutation.mutate()}>Analyze Evidence</Button>
              </div>
              {analyzeRespMutation.data && (
                <div className="rounded-xl border border-blue-200 bg-blue-50 p-3 text-xs text-slate-800 space-y-1">
                  <p className="font-semibold flex items-center gap-1"><CheckCircle2 className="h-3.5 w-3.5 text-blue-600" /> {analyzeRespMutation.data.confidenceLevel}</p>
                  <p>{analyzeRespMutation.data.summaryText}</p>
                  <p className="text-slate-500">{analyzeRespMutation.data.limitationsNote}</p>
                </div>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader><span className="text-sm font-semibold text-slate-900">Coding AI Assistant (Hidden Tests Protected)</span></CardHeader>
            <CardContent className="space-y-3">
              <textarea rows={5} value={codeSnippet} onChange={(e) => setCodeSnippet(e.target.value)} className="w-full rounded-lg border border-slate-300 bg-white p-3 font-mono text-xs text-slate-900" />
              <Button onClick={() => codingAssistMutation.mutate()}>Analyze Complexity &amp; Hints</Button>
              {codingAssistMutation.data && (
                <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-800 space-y-1">
                  <p><strong>Time:</strong> {codingAssistMutation.data.timeComplexity}</p>
                  <p><strong>Space:</strong> {codingAssistMutation.data.spaceComplexity}</p>
                  <p>{codingAssistMutation.data.explanation}</p>
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
};
