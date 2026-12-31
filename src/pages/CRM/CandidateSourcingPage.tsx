import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Compass, Plus } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { crmApi } from '@/services/hireflowApi';

export const CandidateSourcingPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [candId, setCandId] = useState('');
  const [sourceType, setSourceType] = useState('CAREER_WEBSITE');
  const [sourceName, setSourceName] = useState('HireFlow Careers Portal');
  const [campaignName, setCampaignName] = useState('');
  const [stage, setStage] = useState('APPLIED');

  const { data: sources = [] } = useQuery({
    queryKey: ['phase19-sources'],
    queryFn: () => crmApi.listSources(),
  });

  const { data: performance = [] } = useQuery({
    queryKey: ['phase19-source-perf'],
    queryFn: () => crmApi.getSourcePerformance(),
  });

  const { data: candidatesPage } = useQuery({
    queryKey: ['phase19-cands-for-sourcing'],
    queryFn: () => crmApi.listCandidates({ size: 50 }),
  });

  const recordMutation = useMutation({
    mutationFn: () => crmApi.recordSource({
      candidateProfileId: Number(candId || candidatesPage?.content[0]?.id),
      sourceType,
      sourceName,
      campaignName,
      conversionStage: stage,
    }),
    onSuccess: () => {
      toast({ title: 'Source attribution saved', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase19-sources'] });
      queryClient.invalidateQueries({ queryKey: ['phase19-source-perf'] });
    },
  });

  const cands = candidatesPage?.content || [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Candidate Sourcing Intelligence</h1>
        <p className="text-sm text-slate-500 mt-1">
          Attribute verified sourcing channels and track real source-to-application, interview, and hire conversions.
        </p>
      </div>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <Compass className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Record Sourcing Attribution</h2>
          </div>
        </CardHeader>
        <CardContent className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
          <select value={candId} onChange={(e) => setCandId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
            {cands.map((c) => <option key={c.id} value={String(c.id)}>{c.fullName}</option>)}
          </select>
          <select value={sourceType} onChange={(e) => setSourceType(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
            <option value="CAREER_WEBSITE">CAREER_WEBSITE</option>
            <option value="EMPLOYEE_REFERRAL">EMPLOYEE_REFERRAL</option>
            <option value="RECRUITMENT_CAMPAIGN">RECRUITMENT_CAMPAIGN</option>
            <option value="RECRUITMENT_AGENCY">RECRUITMENT_AGENCY</option>
            <option value="JOB_BOARD">JOB_BOARD</option>
            <option value="UNIVERSITY_PLACEMENT">UNIVERSITY_PLACEMENT</option>
            <option value="PROFESSIONAL_NETWORKING">PROFESSIONAL_NETWORKING</option>
            <option value="DIRECT_APPLICATION">DIRECT_APPLICATION</option>
            <option value="INTERNAL_TALENT_POOL">INTERNAL_TALENT_POOL</option>
            <option value="OTHER">OTHER</option>
          </select>
          <input value={sourceName} onChange={(e) => setSourceName(e.target.value)} placeholder="Channel / Vendor Name" className="rounded-xl border border-slate-200 px-3 py-2 text-xs" />
          <select value={stage} onChange={(e) => setStage(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
            <option value="SOURCED">SOURCED</option>
            <option value="APPLIED">APPLIED</option>
            <option value="INTERVIEWED">INTERVIEWED</option>
            <option value="HIRED">HIRED</option>
          </select>
          <Button size="sm" disabled={!cands.length || recordMutation.isPending} onClick={() => recordMutation.mutate()}>
            <Plus className="h-3.5 w-3.5" /> Attribute Source
          </Button>
          <input value={campaignName} onChange={(e) => setCampaignName(e.target.value)} placeholder="Campaign attribution (optional)" className="sm:col-span-2 lg:col-span-5 rounded-xl border border-slate-200 px-3 py-2 text-xs" />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <h2 className="text-base font-semibold text-slate-900">Channel Conversion Funnel</h2>
          <Badge variant="outline">{performance.length} active channels</Badge>
        </CardHeader>
        <CardContent className="p-0 overflow-x-auto">
          {performance.length === 0 ? (
            <p className="p-6 text-sm text-slate-500">Attribute candidates to compare channel conversion rates.</p>
          ) : (
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500 uppercase">
                  <th className="py-3 px-4">Source Type</th>
                  <th className="py-3 px-4">Sourced</th>
                  <th className="py-3 px-4">Applied</th>
                  <th className="py-3 px-4">Interviewed</th>
                  <th className="py-3 px-4">Hired</th>
                  <th className="py-3 px-4">Conversion Rates</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {performance.map((row) => (
                  <tr key={row.sourceType}>
                    <td className="py-3 px-4 font-semibold text-slate-900">{row.sourceType}</td>
                    <td className="py-3 px-4">{row.sourcedCount}</td>
                    <td className="py-3 px-4">{row.appliedCount}</td>
                    <td className="py-3 px-4">{row.interviewedCount}</td>
                    <td className="py-3 px-4">{row.hiredCount}</td>
                    <td className="py-3 px-4 text-xs text-slate-600">
                      App {row.applicationConversionPercent}% • Int {row.interviewConversionPercent}% • Hire {row.hireConversionPercent}%
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader><h2 className="text-base font-semibold text-slate-900">Attributed Source Records ({sources.length})</h2></CardHeader>
        <CardContent className="divide-y divide-slate-100 p-0">
          {sources.slice(0, 15).map((s) => (
            <div key={s.id} className="p-3.5 flex items-center justify-between text-xs">
              <div>
                <span className="font-semibold text-slate-900">{s.sourceName}</span> ({s.sourceType})
                {s.campaignName ? ` • Campaign: ${s.campaignName}` : ''}
              </div>
              <Badge variant="primary">{s.conversionStage}</Badge>
            </div>
          ))}
        </CardContent>
      </Card>
    </div>
  );
};
