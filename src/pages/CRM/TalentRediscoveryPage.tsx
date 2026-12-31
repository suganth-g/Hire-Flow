import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Sparkles, Bookmark, Play, ShieldCheck, CheckCircle2, XCircle, Layers } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { crmApi, enterpriseApi, type RediscoveryMatchDto } from '@/services/hireflowApi';

export const TalentRediscoveryPage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const [jobId, setJobId] = useState('');
  const [poolId, setPoolId] = useState('');
  const [queryText, setQueryText] = useState('backend distributed systems');
  const [requiredSkillsRaw, setRequiredSkillsRaw] = useState('Java, Spring Boot, PostgreSQL');
  const [minExp, setMinExp] = useState(2);
  const [locationFilter, setLocationFilter] = useState('');
  const [saveSearch, setSaveSearch] = useState(true);
  const [searchName, setSearchName] = useState('Senior Backend Talent Search');
  const [compareIds, setCompareIds] = useState<number[]>([]);

  const { data: jobs = [] } = useQuery({
    queryKey: ['phase19-jobs-rediscovery'],
    queryFn: () => enterpriseApi.listJobs(1),
    retry: false,
  });

  const { data: pools = [] } = useQuery({
    queryKey: ['phase19-pools-rediscovery'],
    queryFn: () => crmApi.listPools(),
  });

  const { data: savedSearches = [] } = useQuery({
    queryKey: ['phase19-saved-searches'],
    queryFn: () => crmApi.listSavedSearches(),
  });

  const searchMutation = useMutation({
    mutationFn: () => crmApi.searchRediscovery({
      jobId: jobId ? Number(jobId) : undefined,
      poolId: poolId ? Number(poolId) : undefined,
      query: queryText,
      requiredSkills: requiredSkillsRaw.split(',').map((s) => s.trim()).filter(Boolean),
      minExperienceYears: minExp,
      location: locationFilter || undefined,
      saveSearch,
      searchName,
    }),
    onSuccess: (res) => {
      toast({ title: `Found ${res.matches.length} explainable candidate match(es)`, type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase19-saved-searches'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Rediscovery blocked';
      toast({ title: msg, type: 'error' });
    },
  });

  const rerunMutation = useMutation({
    mutationFn: (id: number) => crmApi.rerunSavedSearch(id),
    onSuccess: (res) => {
      searchMutation.reset();
      toast({ title: `Re-ran saved search: ${res.matches.length} matches`, type: 'success' });
    },
  });

  const overrideMutation = useMutation({
    mutationFn: ({ resultId, status }: { resultId: number; status: string }) =>
      crmApi.overrideRediscovery(resultId, status, `Recruiter marked ${status}`),
    onSuccess: () => {
      toast({ title: 'Human review override saved in AI governance log', type: 'success' });
      searchMutation.mutate();
    },
  });

  const results = rerunMutation.data ?? searchMutation.data;
  const matches: RediscoveryMatchDto[] = results?.matches || [];
  const compared = matches.filter((m) => compareIds.includes(m.candidateProfileId));

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">AI Talent Rediscovery Engine</h1>
        <p className="text-sm text-slate-500 mt-1">
          Rediscover qualified CRM candidates and talent pools using transparent skill/domain matching with full human oversight.
        </p>
      </div>

      <div className="flex items-start gap-3 rounded-2xl border border-blue-200 bg-blue-50/50 p-4 text-xs text-slate-700">
        <ShieldCheck className="h-4 w-4 text-blue-600 shrink-0 mt-0.5" />
        <span>
          <span className="font-semibold text-slate-900">Responsible AI Matching Policy:</span> Matching evaluates only verified skills,
          experience, location, and availability. Protected attributes are blocked automatically, missing information is clearly separated
          from negative evidence, and final selection always requires human review.
        </span>
      </div>

      <Card>
        <CardHeader>
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-blue-600" />
            <h2 className="text-base font-semibold text-slate-900">Rediscovery Search & Saved Filters</h2>
          </div>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            <select value={jobId} onChange={(e) => setJobId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
              <option value="">Any Job / Custom Criteria</option>
              {jobs.map((j: { id: number; title: string }) => <option key={j.id} value={String(j.id)}>Job: {j.title}</option>)}
            </select>
            <select value={poolId} onChange={(e) => setPoolId(e.target.value)} className="rounded-xl border border-slate-200 px-3 py-2 text-xs">
              <option value="">All Organization Candidates</option>
              {pools.map((p) => <option key={p.id} value={String(p.id)}>Pool: {p.name}</option>)}
            </select>
            <input value={locationFilter} onChange={(e) => setLocationFilter(e.target.value)} placeholder="Location preference (optional)" className="rounded-xl border border-slate-200 px-3 py-2 text-xs" />
          </div>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            <input value={queryText} onChange={(e) => setQueryText(e.target.value)} placeholder="Semantic role query" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input value={requiredSkillsRaw} onChange={(e) => setRequiredSkillsRaw(e.target.value)} placeholder="Required skills (comma-separated)" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
            <input type="number" min={0} value={minExp} onChange={(e) => setMinExp(Number(e.target.value) || 0)} placeholder="Min experience years" className="rounded-xl border border-slate-200 px-3 py-2 text-sm" />
          </div>
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-1">
            <div className="flex items-center gap-2">
              <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
                <input type="checkbox" checked={saveSearch} onChange={(e) => setSaveSearch(e.target.checked)} />
                Save search
              </label>
              {saveSearch && (
                <input value={searchName} onChange={(e) => setSearchName(e.target.value)} placeholder="Saved search name" className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs" />
              )}
            </div>
            <Button onClick={() => searchMutation.mutate()} disabled={searchMutation.isPending}>
              <Play className="h-4 w-4" /> Run Explainable Rediscovery
            </Button>
          </div>
        </CardContent>
      </Card>

      {/* Recommended Talent Pools */}
      {results && results.recommendedPools.length > 0 && (
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Layers className="h-4 w-4 text-blue-600" />
              <h2 className="text-sm font-semibold text-slate-900">Recommended Matching Talent Pools</h2>
            </div>
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            {results.recommendedPools.map((p) => (
              <Badge key={p.id} variant="primary">{p.name} ({p.memberCount} members)</Badge>
            ))}
          </CardContent>
        </Card>
      )}

      {/* Side-by-Side Comparison */}
      {compared.length > 0 && (
        <Card className="border-blue-200">
          <CardHeader>
            <h2 className="text-sm font-semibold text-slate-900">Candidate Side-by-Side Comparison ({compared.length})</h2>
            <Button size="sm" variant="ghost" onClick={() => setCompareIds([])}>Clear</Button>
          </CardHeader>
          <CardContent className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {compared.map((c) => (
              <div key={c.candidateProfileId} className="rounded-xl border border-slate-200 p-3 bg-slate-50 text-xs space-y-1.5">
                <p className="font-semibold text-slate-900">{c.candidateName} ({c.relevanceScore}%)</p>
                <p className="text-slate-600">{c.experienceYears}y • {c.availabilityStatus}</p>
                <p className="text-emerald-700">Matched: {c.matchedSkills.join(', ') || '-'}</p>
                <p className="text-amber-700">Gaps / Unlisted: {c.missingSkills.join(', ') || '-'}</p>
              </div>
            ))}
          </CardContent>
        </Card>
      )}

      {/* Results + Saved Searches */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card className="lg:col-span-2">
          <CardHeader>
            <h2 className="text-base font-semibold text-slate-900">Explainable Match Results</h2>
            <Badge variant="outline">{matches.length} candidates</Badge>
          </CardHeader>
          <CardContent className="divide-y divide-slate-100 p-0">
            {matches.length === 0 ? (
              <p className="p-6 text-sm text-slate-500">Run a search above to discover matching CRM profiles.</p>
            ) : (
              matches.map((m) => (
                <div key={m.resultId} className="p-4 space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <span className="text-sm font-semibold text-slate-900">{m.candidateName}</span>
                      <span className="ml-2 text-xs text-slate-500">{m.headline || 'CRM Candidate'} • {m.experienceYears}y</span>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge variant="primary">Score: {m.relevanceScore}%</Badge>
                      <Badge variant={m.overrideStatus === 'SHORTLISTED_BY_HUMAN' ? 'success' : m.overrideStatus === 'DISREGARDED_BY_HUMAN' ? 'default' : 'outline'}>
                        {m.overrideStatus}
                      </Badge>
                    </div>
                  </div>
                  <p className="text-xs text-slate-700">{m.evidenceExplanation}</p>
                  <p className="text-[11px] text-slate-500">
                    Matched: <span className="text-emerald-700 font-medium">{m.matchedSkills.join(', ') || 'None'}</span> • Missing/Unlisted:{' '}
                    <span className="text-amber-700">{m.missingSkills.join(', ') || 'None'}</span>
                  </p>
                  <p className="text-[11px] text-slate-400">{m.missingInfoNote}</p>
                  <div className="flex flex-wrap gap-2 pt-1">
                    <Button size="sm" variant="success" onClick={() => overrideMutation.mutate({ resultId: m.resultId, status: 'SHORTLISTED_BY_HUMAN' })}>
                      <CheckCircle2 className="h-3.5 w-3.5" /> Shortlist
                    </Button>
                    <Button size="sm" variant="outline" onClick={() => overrideMutation.mutate({ resultId: m.resultId, status: 'DISREGARDED_BY_HUMAN' })}>
                      <XCircle className="h-3.5 w-3.5" /> Disregard
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      onClick={() => setCompareIds((prev) => prev.includes(m.candidateProfileId) ? prev.filter((x) => x !== m.candidateProfileId) : [...prev, m.candidateProfileId])}
                    >
                      {compareIds.includes(m.candidateProfileId) ? 'Remove Compare' : 'Compare'}
                    </Button>
                  </div>
                </div>
              ))
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Bookmark className="h-4 w-4 text-blue-600" />
              <h2 className="text-base font-semibold text-slate-900">Saved Searches ({savedSearches.length})</h2>
            </div>
          </CardHeader>
          <CardContent className="divide-y divide-slate-100 p-0">
            {savedSearches.map((s) => (
              <div key={s.id} className="p-3.5 flex items-center justify-between gap-2 text-xs">
                <div>
                  <p className="font-semibold text-slate-900">{s.name}</p>
                  <p className="text-slate-500">{s.skillsCsv || s.queryText} • {s.lastResultCount} hits</p>
                </div>
                <Button size="sm" variant="outline" onClick={() => rerunMutation.mutate(s.id)}>Re-run</Button>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
