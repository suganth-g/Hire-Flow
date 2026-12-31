import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Send, PhoneCall, MessageCircle, ShieldAlert } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { crmApi } from '@/services/hireflowApi';

export const CandidateEngagementCenterPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [candId, setCandId] = useState('');
  const [channel, setChannel] = useState('IN_APP');
  const [subject, setSubject] = useState('Role Alignment & Next Steps');
  const [message, setMessage] = useState('Hello! We noticed your systems engineering experience matches an upcoming opening.');

  const [manualDir, setManualDir] = useState('INBOUND');
  const [manualChannel, setManualChannel] = useState('CALL');
  const [manualSubject, setManualSubject] = useState('Phone Screen Notes');

  const { data: candidatesPage } = useQuery({
    queryKey: ['phase19-cands-engagement'],
    queryFn: () => crmApi.listCandidates({ size: 50 }),
  });

  const { data: timeline = [] } = useQuery({
    queryKey: ['phase19-engagement-timeline'],
    queryFn: () => crmApi.listEngagement(),
  });

  const sendMutation = useMutation({
    mutationFn: () => crmApi.sendOutreach({
      candidateProfileId: Number(candId || candidatesPage?.content[0]?.id),
      channel,
      subject,
      message,
    }),
    onSuccess: (ev) => {
      toast({
        title: `Engagement recorded: ${ev.deliveryStatus}`,
        description: ev.providerError,
        type: ev.deliveryStatus.startsWith('DELIVERED') ? 'success' : 'info',
      });
      queryClient.invalidateQueries({ queryKey: ['phase19-engagement-timeline'] });
    },
  });

  const manualMutation = useMutation({
    mutationFn: () => crmApi.logManualInteraction({
      candidateProfileId: Number(candId || candidatesPage?.content[0]?.id),
      channel: manualChannel,
      direction: manualDir,
      subject: manualSubject,
      messageExcerpt: message,
    }),
    onSuccess: () => {
      toast({ title: 'Manual interaction recorded', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase19-engagement-timeline'] });
    },
  });

  const cands = candidatesPage?.content || [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Candidate Engagement Center</h1>
        <p className="text-sm text-slate-500 mt-1">
          Consent-enforced candidate communications, manual call/meeting logging, and honest delivery verification.
        </p>
      </div>

      <div className="flex items-start gap-3 rounded-2xl border border-blue-200 bg-blue-50/50 p-4 text-xs text-slate-700">
        <ShieldAlert className="h-4 w-4 text-blue-600 shrink-0 mt-0.5" />
        <span>
          Outreach respects candidate consent and opt-in settings. If communication consent is withdrawn or Do-Not-Contact is active,
          dispatches are automatically blocked as <code className="font-mono">SUPPRESSED_BY_CONSENT</code>. Unconfigured SMTP email reports{' '}
          <code className="font-mono">PROVIDER_NOT_CONFIGURED</code>.
        </span>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Send className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Recruiter-to-Candidate Correspondence</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="grid grid-cols-2 gap-3">
              <select value={candId} onChange={(e) => setCandId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                {cands.map((c) => <option key={c.id} value={String(c.id)}>{c.fullName}</option>)}
              </select>
              <select value={channel} onChange={(e) => setChannel(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="IN_APP">IN_APP</option>
                <option value="EMAIL">EMAIL</option>
              </select>
            </div>
            <input value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="Subject" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <textarea value={message} onChange={(e) => setMessage(e.target.value)} rows={3} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <Button size="sm" disabled={!cands.length || sendMutation.isPending} onClick={() => sendMutation.mutate()}>
              <Send className="h-3.5 w-3.5" /> Send Consent-Checked Message
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <PhoneCall className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Log Manual Call / Meeting / Candidate Response</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="grid grid-cols-2 gap-3">
              <select value={manualChannel} onChange={(e) => setManualChannel(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="CALL">CALL</option>
                <option value="MEETING">MEETING</option>
                <option value="CANDIDATE_RESPONSE">CANDIDATE_RESPONSE</option>
                <option value="FOLLOW_UP">FOLLOW_UP</option>
              </select>
              <select value={manualDir} onChange={(e) => setManualDir(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="INBOUND">INBOUND</option>
                <option value="OUTBOUND">OUTBOUND</option>
              </select>
            </div>
            <input value={manualSubject} onChange={(e) => setManualSubject(e.target.value)} placeholder="Interaction summary" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <Button size="sm" variant="secondary" disabled={!cands.length || manualMutation.isPending} onClick={() => manualMutation.mutate()}>
              <MessageCircle className="h-3.5 w-3.5" /> Log Manual Activity
            </Button>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <h2 className="text-base font-semibold text-slate-900">Omnichannel Communication Timeline</h2>
          <Badge variant="outline">{timeline.length} events</Badge>
        </CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {timeline.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">No candidate engagement events logged yet.</p>
          ) : (
            timeline.map((ev) => (
              <div key={ev.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-semibold text-slate-900">{ev.subject}</span>
                    <Badge variant="outline">{ev.channel} • {ev.direction}</Badge>
                    <Badge variant={ev.deliveryStatus.startsWith('DELIVERED') || ev.deliveryStatus === 'RECORDED_MANUAL' ? 'success' : 'warning'}>
                      {ev.deliveryStatus}
                    </Badge>
                  </div>
                  <p className="text-xs text-slate-600 mt-0.5">{ev.messageExcerpt}</p>
                  {ev.providerError && <p className="text-xs text-amber-700 mt-0.5">{ev.providerError}</p>}
                </div>
                <span className="text-xs text-slate-400">{new Date(ev.occurredAt).toLocaleString()}</span>
              </div>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  );
};
