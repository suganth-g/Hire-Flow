import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ShieldCheck, Download, Ban, CheckCircle2 } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { crmApi } from '@/services/hireflowApi';

export const CandidatePrivacyCenter: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [candId, setCandId] = useState('');
  const [purpose, setPurpose] = useState('CAMPAIGN_OUTREACH');
  const [consentNotes, setConsentNotes] = useState('');
  const [reqType, setReqType] = useState('DATA_EXPORT');
  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);

  const { data: candidatesPage } = useQuery({
    queryKey: ['phase19-cands-privacy'],
    queryFn: () => crmApi.listCandidates({ size: 50 }),
  });

  const cands = candidatesPage?.content || [];
  const activeCandId = candId ? Number(candId) : cands[0]?.id;

  const { data: detail } = useQuery({
    queryKey: ['phase19-cand-priv-detail', activeCandId],
    queryFn: () => crmApi.getCandidateDetail(activeCandId as number),
    enabled: Boolean(activeCandId),
  });

  const { data: requests = [] } = useQuery({
    queryKey: ['phase19-privacy-requests'],
    queryFn: () => crmApi.listPrivacyRequests(),
  });

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['phase19-cand-priv-detail', activeCandId] });
    queryClient.invalidateQueries({ queryKey: ['phase19-privacy-requests'] });
  };

  const consentMutation = useMutation({
    mutationFn: (granted: boolean) => crmApi.recordConsent({
      candidateProfileId: activeCandId as number,
      consentPurpose: purpose,
      granted,
      notes: consentNotes,
    }),
    onSuccess: (res) => {
      toast({
        title: res.granted ? `Granted ${res.consentPurpose}` : `Withdrew ${res.consentPurpose} — outreach suppressed automatically`,
        type: res.granted ? 'success' : 'info',
      });
      refresh();
    },
  });

  const prefMutation = useMutation({
    mutationFn: (patch: { doNotContact: boolean; campaignOptIn: boolean }) => crmApi.updatePreferences(activeCandId as number, {
      emailOptIn: !patch.doNotContact,
      inAppOptIn: !patch.doNotContact,
      campaignOptIn: patch.campaignOptIn,
      preferredChannel: 'EMAIL',
      doNotContact: patch.doNotContact,
    }),
    onSuccess: () => { toast({ title: 'Communication preferences saved', type: 'success' }); refresh(); },
  });

  const requestMutation = useMutation({
    mutationFn: (type: string) => crmApi.submitPrivacyRequest({
      candidateProfileId: activeCandId as number,
      requestType: type,
      notes: `Initiated from CRM Privacy Center`,
    }),
    onSuccess: (res) => {
      toast({ title: `${res.requestType} request status: ${res.status}`, type: 'success' });
      setDeleteConfirmOpen(false);
      refresh();
    },
  });

  const downloadExport = (jsonStr: string | undefined, filename: string) => {
    if (!jsonStr) return;
    const blob = new Blob([jsonStr], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Candidate Consent & Privacy Center</h1>
        <p className="text-sm text-slate-500 mt-1">
          Enforce granular consent withdrawal, communication suppression, data exports, and retention-aware deletion requests.
        </p>
      </div>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Select Candidate Profile</h2>
          </div>
          <select value={candId} onChange={(e) => setCandId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
            {cands.map((c) => <option key={c.id} value={String(c.id)}>{c.fullName} ({c.email})</option>)}
          </select>
        </CardHeader>
        {detail && (
          <CardContent className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="space-y-3">
              <p className="text-xs font-semibold text-slate-700">Consent Grant / Withdrawal</p>
              <select value={purpose} onChange={(e) => setPurpose(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="RECRUITMENT_COMMUNICATION">RECRUITMENT_COMMUNICATION</option>
                <option value="TALENT_POOL_RETENTION">TALENT_POOL_RETENTION</option>
                <option value="CAMPAIGN_OUTREACH">CAMPAIGN_OUTREACH</option>
                <option value="AI_MATCHING_ASSISTANCE">AI_MATCHING_ASSISTANCE</option>
              </select>
              <input value={consentNotes} onChange={(e) => setConsentNotes(e.target.value)} placeholder="Consent source / candidate note" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs" />
              <div className="flex flex-wrap gap-2">
                <Button size="sm" variant="success" onClick={() => consentMutation.mutate(true)}>
                  <CheckCircle2 className="h-3.5 w-3.5" /> Record Consent
                </Button>
                <Button size="sm" variant="danger" onClick={() => consentMutation.mutate(false)}>
                  <Ban className="h-3.5 w-3.5" /> Withdraw Consent
                </Button>
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => prefMutation.mutate({
                    doNotContact: !detail.communicationPreferences.doNotContact,
                    campaignOptIn: detail.communicationPreferences.doNotContact,
                  })}
                >
                  {detail.communicationPreferences.doNotContact ? 'Resume Contact' : 'Enable Do-Not-Contact'}
                </Button>
              </div>
              <p className="text-[11px] text-slate-500">
                Active Preferences: EmailOptIn={String(detail.communicationPreferences.emailOptIn)} • CampaignOptIn={String(detail.communicationPreferences.campaignOptIn)} • DoNotContact={String(detail.communicationPreferences.doNotContact)}
              </p>
            </div>

            <div className="space-y-3">
              <p className="text-xs font-semibold text-slate-700">Data Subject Requests (DSAR)</p>
              <div className="flex gap-2">
                <select value={reqType} onChange={(e) => setReqType(e.target.value)} className="flex-1 rounded-xl border border-slate-200 px-3 py-2 text-xs">
                  <option value="DATA_EXPORT">DATA_EXPORT (JSON Snapshot)</option>
                  <option value="DATA_ACCESS">DATA_ACCESS</option>
                  <option value="DELETION">DELETION (Respects Legal Hold)</option>
                </select>
                <Button
                  size="sm"
                  onClick={() => reqType === 'DELETION' ? setDeleteConfirmOpen(true) : requestMutation.mutate(reqType)}
                >
                  Execute Request
                </Button>
              </div>
              <div className="max-h-36 overflow-y-auto divide-y divide-slate-100 border border-slate-200 rounded-xl">
                {detail.consents.map((c) => (
                  <div key={c.id} className="px-3 py-2 flex items-center justify-between text-xs">
                    <span>{c.consentPurpose}</span>
                    <Badge variant={c.granted ? 'success' : 'error'}>{c.granted ? 'GRANTED' : 'WITHDRAWN'}</Badge>
                  </div>
                ))}
              </div>
            </div>
          </CardContent>
        )}
      </Card>

      <Card>
        <CardHeader><h2 className="text-base font-semibold text-slate-900">Privacy & Export Requests ({requests.length})</h2></CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {requests.map((r) => (
            <div key={r.id} className="p-4 flex items-center justify-between gap-3 text-xs">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-semibold text-slate-900">{r.requestType}</span>
                  <Badge variant={r.status === 'COMPLETED' ? 'success' : 'warning'}>{r.status}</Badge>
                </div>
                <p className="text-slate-500 mt-0.5">{r.candidateEmail} • Requested by {r.requestedByEmail} {r.resolutionNotes ? `• ${r.resolutionNotes}` : ''}</p>
              </div>
              {r.exportPayloadJson && (
                <Button size="sm" variant="outline" onClick={() => downloadExport(r.exportPayloadJson, `candidate-${r.candidateProfileId}-export.json`)}>
                  <Download className="h-3.5 w-3.5" /> Export JSON
                </Button>
              )}
            </div>
          ))}
        </CardContent>
      </Card>

      <Modal open={deleteConfirmOpen} onClose={() => setDeleteConfirmOpen(false)} title="Confirm Candidate Deletion Request" maxWidth="sm">
        <div className="space-y-4">
          <p className="text-sm text-slate-600">
            Proceed with executing a privacy deletion request? If an organization legal hold is enabled, the request will remain OPEN cleanly without violating compliance holds.
          </p>
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={() => setDeleteConfirmOpen(false)}>Cancel</Button>
            <Button variant="danger" onClick={() => requestMutation.mutate('DELETION')}>Confirm Deletion</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
