import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Megaphone, Plus, Play, Pause, CheckCircle2, Send } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { crmApi } from '@/services/hireflowApi';

export const RecruitmentCampaignPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [name, setName] = useState('Q2 Enterprise Systems Engineering Drive');
  const [campaignType, setCampaignType] = useState('TECHNICAL_HIRING');
  const [objective, setObjective] = useState('Engage consented passive candidates for backend architecture interviews.');
  const [selectedPoolId, setSelectedPoolId] = useState('');

  const [dispatchCampaignId, setDispatchCampaignId] = useState('');
  const [selectedCandIds, setSelectedCandIds] = useState<number[]>([]);
  const [outreachSubject, setOutreachSubject] = useState('Exciting Platform Engineering Roles');
  const [outreachMsg, setOutreachMsg] = useState('We would love to connect regarding upcoming engineering opportunities.');

  const { data: campaigns = [] } = useQuery({
    queryKey: ['phase19-campaigns'],
    queryFn: () => crmApi.listCampaigns(),
  });

  const { data: pools = [] } = useQuery({
    queryKey: ['phase19-pools-campaign'],
    queryFn: () => crmApi.listPools(),
  });

  const { data: candidatesPage } = useQuery({
    queryKey: ['phase19-cands-campaign'],
    queryFn: () => crmApi.listCandidates({ size: 50 }),
  });

  const createMutation = useMutation({
    mutationFn: () => crmApi.createCampaign({
      name,
      campaignType,
      objective,
      targetPoolIds: selectedPoolId ? [Number(selectedPoolId)] : [],
    }),
    onSuccess: () => {
      toast({ title: 'Recruitment campaign created in DRAFT', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase19-campaigns'] });
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => crmApi.updateCampaignStatus(id, status),
    onSuccess: (c) => {
      toast({ title: `Campaign status -> ${c.status}`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase19-campaigns'] });
    },
  });

  const outreachMutation = useMutation({
    mutationFn: () => crmApi.dispatchCampaignOutreach(Number(dispatchCampaignId || campaigns[0]?.id), {
      candidateProfileIds: selectedCandIds,
      channel: 'IN_APP',
      subject: outreachSubject,
      message: outreachMsg,
    }),
    onSuccess: (res) => {
      toast({
        title: `Campaign outreach: ${res.attemptedOrSent} sent, ${res.suppressedByConsent} suppressed by consent`,
        type: 'info',
      });
      setSelectedCandIds([]);
      queryClient.invalidateQueries({ queryKey: ['phase19-campaigns'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Dispatch blocked';
      toast({ title: msg, type: 'error' });
    },
  });

  const cands = candidatesPage?.content || [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Recruitment Campaign Management</h1>
        <p className="text-sm text-slate-500 mt-1">
          Coordinate multi-channel hiring initiatives with mandatory candidate consent enforcement (never unsolicited bulk spam).
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Megaphone className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Create Campaign</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <input value={name} onChange={(e) => setName(e.target.value)} placeholder="Campaign name" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <div className="grid grid-cols-2 gap-3">
              <select value={campaignType} onChange={(e) => setCampaignType(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="GENERAL_TALENT">GENERAL_TALENT</option>
                <option value="CAMPUS_RECRUITMENT">CAMPUS_RECRUITMENT</option>
                <option value="INTERNSHIP_RECRUITMENT">INTERNSHIP_RECRUITMENT</option>
                <option value="EXPERIENCED_HIRING">EXPERIENCED_HIRING</option>
                <option value="TECHNICAL_HIRING">TECHNICAL_HIRING</option>
                <option value="LEADERSHIP_HIRING">LEADERSHIP_HIRING</option>
                <option value="EMPLOYEE_REFERRAL">EMPLOYEE_REFERRAL</option>
              </select>
              <select value={selectedPoolId} onChange={(e) => setSelectedPoolId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
                <option value="">Target Talent Pool (optional)</option>
                {pools.map((p) => <option key={p.id} value={String(p.id)}>{p.name}</option>)}
              </select>
            </div>
            <textarea value={objective} onChange={(e) => setObjective(e.target.value)} rows={2} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <Button size="sm" onClick={() => createMutation.mutate()} disabled={!name.trim() || createMutation.isPending}>
              <Plus className="h-4 w-4" /> Create Campaign
            </Button>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Send className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Consented Campaign Outreach</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-3">
            <select value={dispatchCampaignId} onChange={(e) => setDispatchCampaignId(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs">
              {campaigns.map((c) => <option key={c.id} value={String(c.id)}>{c.name} ({c.status})</option>)}
            </select>
            <input value={outreachSubject} onChange={(e) => setOutreachSubject(e.target.value)} placeholder="Subject" className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs" />
            <textarea value={outreachMsg} onChange={(e) => setOutreachMsg(e.target.value)} rows={2} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs" />
            <div className="flex flex-wrap gap-1.5 max-h-24 overflow-y-auto">
              {cands.map((c) => {
                const active = selectedCandIds.includes(c.id);
                return (
                  <button
                    key={c.id}
                    type="button"
                    onClick={() => setSelectedCandIds((p) => active ? p.filter((x) => x !== c.id) : [...p, c.id])}
                    className={`px-2.5 py-1 rounded-lg text-xs border cursor-pointer ${
                      active ? 'bg-blue-600 text-white border-blue-600' : 'bg-white text-slate-700 border-slate-200'
                    }`}
                  >
                    {c.fullName}
                  </button>
                );
              })}
            </div>
            <Button size="sm" disabled={selectedCandIds.length === 0 || !campaigns.length} onClick={() => outreachMutation.mutate()}>
              Dispatch Consented Campaign ({selectedCandIds.length})
            </Button>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader><h2 className="text-base font-semibold text-slate-900">Campaign Portfolio ({campaigns.length})</h2></CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {campaigns.map((c) => (
            <div key={c.id} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-sm font-semibold text-slate-900">{c.name}</span>
                  <Badge variant={c.status === 'ACTIVE' ? 'success' : c.status === 'PAUSED' ? 'warning' : 'outline'}>{c.status}</Badge>
                </div>
                <p className="text-xs text-slate-500 mt-0.5">
                  {c.campaignType} • {c.memberCount} contacted/targeted • Apps: {c.applicationsGenerated} • Interviews: {c.interviewConversions}
                </p>
              </div>
              <div className="flex gap-1.5">
                {c.status !== 'ACTIVE' && (
                  <Button size="sm" variant="success" onClick={() => statusMutation.mutate({ id: c.id, status: 'ACTIVE' })}>
                    <Play className="h-3.5 w-3.5" /> Activate
                  </Button>
                )}
                {c.status === 'ACTIVE' && (
                  <Button size="sm" variant="outline" onClick={() => statusMutation.mutate({ id: c.id, status: 'PAUSED' })}>
                    <Pause className="h-3.5 w-3.5" /> Pause
                  </Button>
                )}
                {c.status !== 'COMPLETED' && (
                  <Button size="sm" variant="secondary" onClick={() => statusMutation.mutate({ id: c.id, status: 'COMPLETED' })}>
                    <CheckCircle2 className="h-3.5 w-3.5" /> Complete
                  </Button>
                )}
              </div>
            </div>
          ))}
        </CardContent>
      </Card>
    </div>
  );
};
