import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Mail, Send, RefreshCw, Eye, ShieldAlert } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi } from '@/services/hireflowApi';

export const CommunicationTemplatePage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [templateKey, setTemplateKey] = useState('STAGE_ADVANCE_ALERT');
  const [name, setName] = useState('Candidate Stage Progression Alert');
  const [channel, setChannel] = useState('IN_APP');
  const [category, setCategory] = useState('RECRUITER_NOTIFICATION');
  const [subject, setSubject] = useState('Workflow Update: {{candidateName}} ({{jobTitle}})');
  const [body, setBody] = useState('Hello team, {{candidateName}} moved to stage {{stageName}} at {{organizationName}}.');

  const [dispatchTplId, setDispatchTplId] = useState<string>('');
  const [recipientEmail, setRecipientEmail] = useState('admin@hireflow.local');
  const [varCandidate, setVarCandidate] = useState('Cara Engineer');
  const [varJob, setVarJob] = useState('Senior Java Platform Engineer');
  const [varStage, setVarStage] = useState('TECHNICAL_INTERVIEW');

  const { data: templates = [] } = useQuery({
    queryKey: ['phase18-templates'],
    queryFn: () => workflowOpsApi.listTemplates(),
  });

  const { data: deliveries = [] } = useQuery({
    queryKey: ['phase18-deliveries'],
    queryFn: () => workflowOpsApi.listDeliveries(),
  });

  const saveMutation = useMutation({
    mutationFn: () => workflowOpsApi.saveTemplate({
      templateKey,
      name,
      channel,
      category,
      subjectTemplate: subject,
      bodyTemplate: body,
      allowedVariables: ['candidateName', 'jobTitle', 'stageName', 'dueDate', 'organizationName'],
    }),
    onSuccess: (saved) => {
      toast({ title: `Saved ${saved.templateKey} v${saved.version}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase18-templates'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Template validation failed';
      toast({ title: msg, type: 'error' });
    },
  });

  const previewMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.previewTemplate(id, {
      candidateName: varCandidate,
      jobTitle: varJob,
      stageName: varStage,
      dueDate: new Date().toLocaleDateString(),
    }),
  });

  const dispatchMutation = useMutation({
    mutationFn: () => workflowOpsApi.dispatchTemplate({
      templateId: Number(dispatchTplId || templates[0]?.id),
      recipientEmail,
      variables: {
        candidateName: varCandidate,
        jobTitle: varJob,
        stageName: varStage,
        dueDate: new Date().toLocaleDateString(),
      },
    }),
    onSuccess: (res) => {
      toast({ title: `Dispatch recorded: ${res.status}`, type: res.status.startsWith('DELIVERED') ? 'success' : 'info' });
      queryClient.invalidateQueries({ queryKey: ['phase18-deliveries'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Dispatch failed';
      toast({ title: msg, type: 'error' });
    },
  });

  const retryMutation = useMutation({
    mutationFn: (id: number) => workflowOpsApi.retryDelivery(id),
    onSuccess: (res) => {
      toast({ title: `Retry result: ${res.status}`, type: 'info' });
      queryClient.invalidateQueries({ queryKey: ['phase18-deliveries'] });
    },
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Communication Automation & Templates</h1>
        <p className="text-sm text-slate-500 mt-1">
          Manage versioned in-app and email templates with XSS-safe variable substitution and honest provider delivery verification.
        </p>
      </div>

      <div className="flex items-start gap-3 rounded-2xl border border-slate-200 bg-slate-50 p-4 text-xs text-slate-700">
        <ShieldAlert className="h-4 w-4 text-blue-600 shrink-0 mt-0.5" />
        <span>
          Email deliveries require configured SMTP credentials (<code className="font-mono">APP_MAIL_ENABLED=true</code>). Without an external SMTP server, emails are transparently logged as <code className="font-mono text-amber-700">PROVIDER_NOT_CONFIGURED</code> rather than falsely marked delivered.
        </span>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Mail className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Template Editor (Versioned)</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="grid grid-cols-2 gap-3">
              <input value={templateKey} onChange={(e) => setTemplateKey(e.target.value)} placeholder="TEMPLATE_KEY" className="rounded-xl border border-slate-200 px-3 py-2 text-xs font-mono" />
              <input value={name} onChange={(e) => setName(e.target.value)} placeholder="Template Name" className="rounded-xl border border-slate-200 px-3 py-2 text-xs" />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <select value={channel} onChange={(e) => setChannel(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="IN_APP">IN_APP</option>
                <option value="EMAIL">EMAIL</option>
              </select>
              <select value={category} onChange={(e) => setCategory(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="CANDIDATE_REMINDER">CANDIDATE_REMINDER</option>
                <option value="INTERVIEW_REMINDER">INTERVIEW_REMINDER</option>
                <option value="ASSESSMENT_REMINDER">ASSESSMENT_REMINDER</option>
                <option value="APPROVAL_NOTIFICATION">APPROVAL_NOTIFICATION</option>
                <option value="RECRUITER_NOTIFICATION">RECRUITER_NOTIFICATION</option>
              </select>
            </div>
            <input value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="Subject template" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <textarea value={body} onChange={(e) => setBody(e.target.value)} rows={3} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <p className="text-[11px] text-slate-500">
              Variables: <code className="font-mono">{'{{candidateName}} {{jobTitle}} {{stageName}} {{dueDate}} {{organizationName}}'}</code>
            </p>
            <Button size="sm" onClick={() => saveMutation.mutate()} disabled={saveMutation.isPending}>
              Save New Template Version
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Send className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Live Preview & Safe Dispatch</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <select
              value={dispatchTplId}
              onChange={(e) => setDispatchTplId(e.target.value)}
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
            >
              {templates.map((t) => (
                <option key={t.id} value={String(t.id)}>{t.templateKey} v{t.version} ({t.channel} — {t.status})</option>
              ))}
            </select>
            <input
              value={recipientEmail}
              onChange={(e) => setRecipientEmail(e.target.value)}
              placeholder="Recipient email"
              className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
            />
            <div className="grid grid-cols-3 gap-2">
              <input value={varCandidate} onChange={(e) => setVarCandidate(e.target.value)} placeholder="candidateName" className="rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs" />
              <input value={varJob} onChange={(e) => setVarJob(e.target.value)} placeholder="jobTitle" className="rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs" />
              <input value={varStage} onChange={(e) => setVarStage(e.target.value)} placeholder="stageName" className="rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs" />
            </div>
            <div className="flex gap-2">
              <Button
                size="sm"
                variant="outline"
                disabled={!templates.length}
                onClick={() => previewMutation.mutate(Number(dispatchTplId || templates[0]?.id))}
              >
                <Eye className="h-3.5 w-3.5" /> Preview Rendered
              </Button>
              <Button size="sm" disabled={!templates.length || dispatchMutation.isPending} onClick={() => dispatchMutation.mutate()}>
                <Send className="h-3.5 w-3.5" /> Dispatch Message
              </Button>
            </div>
            {previewMutation.data && (
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs space-y-1">
                <p className="font-semibold text-slate-900">Subject: {previewMutation.data.subject}</p>
                <p className="text-slate-700">{previewMutation.data.body}</p>
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <h2 className="text-base font-semibold text-slate-900">Delivery History & Failure Recovery</h2>
          <Badge variant="outline">{deliveries.length} logs</Badge>
        </CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {deliveries.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">No communication dispatches logged yet.</p>
          ) : (
            deliveries.map((d) => (
              <div key={d.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-semibold text-slate-900">{d.subjectRendered}</span>
                    <Badge variant={d.status.startsWith('DELIVERED') ? 'success' : d.status === 'PROVIDER_NOT_CONFIGURED' ? 'warning' : 'error'}>
                      {d.status}
                    </Badge>
                  </div>
                  <p className="text-xs text-slate-500 mt-0.5">
                    {d.channel} → {d.recipientEmail} • Attempts: {d.attemptCount}
                    {d.errorMessage ? ` • ${d.errorMessage}` : ''}
                  </p>
                </div>
                {!d.status.startsWith('DELIVERED') && (
                  <Button size="sm" variant="outline" onClick={() => retryMutation.mutate(d.id)}>
                    <RefreshCw className="h-3.5 w-3.5" /> Retry Safe Dispatch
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
