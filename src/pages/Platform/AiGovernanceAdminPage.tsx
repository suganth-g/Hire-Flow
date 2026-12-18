import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ShieldCheck, Cpu, Sliders, FileCode2, Activity } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { aiAdminApi } from '@/services/hireflowApi';

export const AiGovernanceAdminPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [evalModel, setEvalModel] = useState('gpt-4o-mini');
  const [evalTask, setEvalTask] = useState('CANDIDATE_MATCH');
  const [evalNotes, setEvalNotes] = useState('Verified zero protected attribute usage and accurate skill overlap reasoning.');

  const { data: overview } = useQuery({ queryKey: ['ai-admin-overview'], queryFn: aiAdminApi.overview, retry: false });
  const { data: providers = [] } = useQuery({ queryKey: ['ai-admin-providers'], queryFn: aiAdminApi.providers, retry: false });
  const { data: models = [] } = useQuery({ queryKey: ['ai-admin-models'], queryFn: aiAdminApi.models, retry: false });
  const { data: prompts = [] } = useQuery({ queryKey: ['ai-admin-prompts'], queryFn: aiAdminApi.prompts, retry: false });
  const { data: executions = [] } = useQuery({ queryKey: ['ai-admin-executions'], queryFn: aiAdminApi.executions, retry: false });
  const { data: governanceEvents = [] } = useQuery({ queryKey: ['ai-admin-events'], queryFn: aiAdminApi.governanceEvents, retry: false });
  const { data: orgLimits } = useQuery({ queryKey: ['ai-admin-limits-1'], queryFn: () => aiAdminApi.getLimits(1), retry: false });

  const evalMutation = useMutation({
    mutationFn: () => aiAdminApi.recordEvaluation({
      organizationId: 1, modelName: evalModel, taskType: evalTask,
      accuracyRating: 5, fairnessCheckPassed: true, notes: evalNotes,
    }),
    onSuccess: () => {
      toast({ title: 'AI quality & fairness evaluation logged', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['ai-admin-overview'] });
    },
  });

  const toggleQuotaMutation = useMutation({
    mutationFn: () => aiAdminApi.updateLimits(1, {
      aiEnabled: !(orgLimits?.aiEnabled ?? true),
      monthlyCallLimit: orgLimits?.monthlyCallLimit ?? 10000,
      monthlyTokenLimit: orgLimits?.monthlyTokenLimit ?? 10000000,
      allowExternalProvider: orgLimits?.allowExternalProvider ?? true,
      dataMinimizationEnabled: orgLimits?.dataMinimizationEnabled ?? true,
    }),
    onSuccess: () => {
      toast({ title: 'Organization AI policy updated', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['ai-admin-limits-1'] });
    },
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">AI Governance &amp; Administration Console</h1>
          <p className="text-sm text-slate-500 mt-1">
            Monitor provider health, model registries, prompt versions, organization usage quotas, fairness audits, and security events.
          </p>
        </div>
        <Badge variant={overview?.externalProviderConfigured ? 'success' : 'warning'}>
          {overview?.externalProviderConfigured ? 'External Provider Configured' : 'Local Deterministic Mode'}
        </Badge>
      </div>

      {overview && (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Total Executions</p><p className="text-xl font-bold text-slate-900 mt-1">{overview.totalExecutions}</p></CardContent></Card>
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Tokens Consumed</p><p className="text-xl font-bold text-slate-900 mt-1">{overview.totalTokensUsed}</p></CardContent></Card>
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Human Approvals</p><p className="text-xl font-bold text-slate-900 mt-1">{overview.humanApprovalsCount}</p></CardContent></Card>
          <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Injection Blocks</p><p className="text-xl font-bold text-red-600 mt-1">{overview.promptInjectionBlocks}</p></CardContent></Card>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader><span className="text-sm font-semibold text-slate-900 flex items-center gap-1.5"><Cpu className="h-4 w-4 text-blue-600" /> Providers &amp; Models</span></CardHeader>
          <CardContent className="space-y-3">
            {providers.map((p: { id: number; providerName: string; modelName: string; apiKeyEnvVar: string; keyConfigured: boolean; enabled: boolean }) => (
              <div key={p.id} className="rounded-xl border border-slate-200 p-3 flex items-center justify-between text-xs">
                <div>
                  <p className="font-semibold text-slate-900">{p.providerName} — {p.modelName}</p>
                  <p className="text-slate-500">Env Var: {p.apiKeyEnvVar} (Secret never exposed)</p>
                </div>
                <Badge variant={p.keyConfigured ? 'success' : 'warning'}>{p.keyConfigured ? 'Key Present' : 'Fallback'}</Badge>
              </div>
            ))}
            <div className="pt-2 space-y-2">
              {models.map((m: { id: number; displayName: string; modelKey: string; enabled: boolean; isDefault: boolean }) => (
                <div key={m.id} className="flex justify-between text-xs border-b border-slate-100 pb-1.5">
                  <span className="text-slate-800">{m.displayName} ({m.modelKey})</span>
                  <Badge variant={m.isDefault ? 'primary' : 'default'}>{m.isDefault ? 'Default' : m.enabled ? 'Active' : 'Disabled'}</Badge>
                </div>
              ))}
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><span className="text-sm font-semibold text-slate-900 flex items-center gap-1.5"><FileCode2 className="h-4 w-4 text-blue-600" /> Prompt Registry &amp; Organization Quotas</span></CardHeader>
          <CardContent className="space-y-3">
            {orgLimits && (
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 flex items-center justify-between text-xs">
                <div>
                  <p className="font-semibold text-slate-900">Org #1 Quota: {orgLimits.currentPeriodCalls} / {orgLimits.monthlyCallLimit} calls</p>
                  <p className="text-slate-500">Data Minimization: {orgLimits.dataMinimizationEnabled ? 'Active' : 'Off'}</p>
                </div>
                <Button size="sm" variant="secondary" onClick={() => toggleQuotaMutation.mutate()}>
                  {orgLimits.aiEnabled ? 'Disable Org AI' : 'Enable Org AI'}
                </Button>
              </div>
            )}
            {prompts.map((pt: { id: number; templateKey: string; name: string; activeVersion: number }) => (
              <div key={pt.id} className="flex justify-between text-xs border-b border-slate-100 pb-1.5">
                <span className="font-medium text-slate-800">{pt.name} ({pt.templateKey})</span>
                <Badge variant="primary">v{pt.activeVersion}</Badge>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader><span className="text-sm font-semibold text-slate-900 flex items-center gap-1.5"><Activity className="h-4 w-4 text-blue-600" /> Recent AI Executions</span></CardHeader>
          <CardContent className="space-y-2 max-h-80 overflow-y-auto">
            {executions.slice(0, 15).map((ex: { id: number; taskType: string; providerName: string; status: string; tokensUsed: number; durationMs: number }) => (
              <div key={ex.id} className="rounded-lg border border-slate-200 p-2.5 flex justify-between text-xs">
                <div>
                  <p className="font-semibold text-slate-900">{ex.taskType}</p>
                  <p className="text-slate-500">{ex.providerName} • {ex.tokensUsed} tokens • {ex.durationMs}ms</p>
                </div>
                <Badge variant={ex.status === 'COMPLETED' ? 'success' : 'warning'}>{ex.status}</Badge>
              </div>
            ))}
          </CardContent>
        </Card>

        <Card>
          <CardHeader><span className="text-sm font-semibold text-slate-900 flex items-center gap-1.5"><ShieldCheck className="h-4 w-4 text-blue-600" /> Governance Events &amp; Fairness Audit</span></CardHeader>
          <CardContent className="space-y-3">
            <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-2">
              <p className="text-xs font-semibold text-slate-900 flex items-center gap-1"><Sliders className="h-3.5 w-3.5 text-blue-600" /> Log Quality / Fairness Audit</p>
              <div className="grid grid-cols-2 gap-2">
                <input value={evalModel} onChange={(e) => setEvalModel(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900" />
                <input value={evalTask} onChange={(e) => setEvalTask(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900" />
              </div>
              <input value={evalNotes} onChange={(e) => setEvalNotes(e.target.value)} className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900" />
              <Button size="sm" onClick={() => evalMutation.mutate()}>Record Fairness Evaluation</Button>
            </div>
            <div className="space-y-2 max-h-56 overflow-y-auto">
              {governanceEvents.slice(0, 12).map((ev: { id: number; eventType: string; severity: string; details: string }) => (
                <div key={ev.id} className="rounded-lg border border-slate-200 p-2.5 text-xs">
                  <div className="flex justify-between">
                    <span className="font-semibold text-slate-900">{ev.eventType}</span>
                    <Badge variant={ev.severity === 'HIGH' ? 'error' : 'default'}>{ev.severity}</Badge>
                  </div>
                  <p className="text-slate-600 mt-0.5">{ev.details}</p>
                </div>
              ))}
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
