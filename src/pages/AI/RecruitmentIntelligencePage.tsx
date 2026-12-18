import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Sparkles, Users, Search, TrendingUp, AlertTriangle, CheckCircle2 } from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { useToast } from '@/components/common/Toast';
import { enterpriseApi, phase12AiApi, type JdIntelligenceDto, type CandidateMatchDto } from '@/services/hireflowApi';

type TabKey = 'jd' | 'matching' | 'search' | 'predictive';

export const RecruitmentIntelligencePage: React.FC = () => {
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [tab, setTab] = useState<TabKey>('jd');

  // JD State
  const [jdTitle, setJdTitle] = useState('Senior Backend Engineer');
  const [jdDept, setJdDept] = useState('Platform Engineering');
  const [jdLocation, setJdLocation] = useState('Remote');
  const [jdSkills, setJdSkills] = useState('Java, Spring Boot, PostgreSQL, Docker');
  const [jdDraftInput, setJdDraftInput] = useState('');
  const [jdResult, setJdResult] = useState<JdIntelligenceDto | null>(null);
  const [editableDesc, setEditableDesc] = useState('');

  // Matching State
  const [selectedJobId, setSelectedJobId] = useState<number>(1);
  const [selectedParseJobId, setSelectedParseJobId] = useState<number>(0);

  // Search State
  const [searchQuery, setSearchQuery] = useState('Backend Java Spring Boot microservices');
  const [searchLocation, setSearchLocation] = useState('');
  const [searchMinExp, setSearchMinExp] = useState(0);
  const [searchOutput, setSearchOutput] = useState<{ totalHits: number; results: Array<{ candidateName: string; technicalSkills: string; experienceYears: number; relevanceScore: number; explanation: string }> } | null>(null);

  const { data: jobs = [] } = useQuery({
    queryKey: ['enterprise-jobs-1'],
    queryFn: () => enterpriseApi.listJobs(1),
    retry: false,
  });

  const { data: resumes = [] } = useQuery({
    queryKey: ['phase12-resumes'],
    queryFn: () => phase12AiApi.listResumes(),
    retry: false,
  });

  const { data: matches = [] } = useQuery({
    queryKey: ['phase12-matches'],
    queryFn: () => phase12AiApi.listMatches(),
    retry: false,
  });

  const { data: searchHistory = [] } = useQuery({
    queryKey: ['phase12-search-history'],
    queryFn: () => phase12AiApi.searchHistory(),
    retry: false,
  });

  const { data: predictive } = useQuery({
    queryKey: ['phase12-predictive'],
    queryFn: () => phase12AiApi.getPredictiveOverview(),
    retry: false,
  });

  const analyzeJdMutation = useMutation({
    mutationFn: () => phase12AiApi.analyzeJd({
      title: jdTitle, department: jdDept, location: jdLocation,
      requiredSkills: jdSkills, existingDescription: jdDraftInput,
    }),
    onSuccess: (res) => {
      setJdResult(res);
      setEditableDesc(res.suggestedDescription);
      toast({ title: 'JD intelligence & bias scan completed', type: 'success' });
    },
    onError: () => toast({ title: 'JD analysis failed', type: 'error' }),
  });

  const approveJdMutation = useMutation({
    mutationFn: () => phase12AiApi.approveJd({
      title: jdTitle, department: jdDept, location: jdLocation, description: editableDesc,
    }),
    onSuccess: () => {
      toast({ title: 'Reviewed job description published', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['enterprise-jobs-1'] });
    },
    onError: () => toast({ title: 'Publish failed', type: 'error' }),
  });

  const matchMutation = useMutation({
    mutationFn: () => phase12AiApi.evaluateMatch({ jobId: selectedJobId, parseJobId: selectedParseJobId }),
    onSuccess: () => {
      toast({ title: 'Transparent match computed', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-matches'] });
    },
    onError: () => toast({ title: 'Select both a valid job and parsed resume', type: 'error' }),
  });

  const recalculateMutation = useMutation({
    mutationFn: () => phase12AiApi.recalculateMatches(selectedJobId),
    onSuccess: () => {
      toast({ title: 'Batch match recalculation completed', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-matches'] });
    },
  });

  const reviewMatchMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) =>
      phase12AiApi.reviewMatch(id, { decisionStatus: status, notes: 'Reviewed in UI by human recruiter' }),
    onSuccess: () => {
      toast({ title: 'Human decision recorded', type: 'success' });
      queryClient.invalidateQueries({ queryKey: ['phase12-matches'] });
    },
  });

  const searchMutation = useMutation({
    mutationFn: () => phase12AiApi.semanticSearch({
      query: searchQuery,
      location: searchLocation || undefined,
      minExperienceYears: searchMinExp > 0 ? searchMinExp : undefined,
    }),
    onSuccess: (res) => {
      setSearchOutput(res);
      queryClient.invalidateQueries({ queryKey: ['phase12-search-history'] });
    },
    onError: () => toast({ title: 'Search requires recruiter access', type: 'error' }),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">AI Recruitment Intelligence Hub</h1>
        <p className="text-sm text-slate-500 mt-1">
          Human-in-the-loop JD drafting, explainable candidate matching, tenant-isolated semantic search, and statistical pipeline forecasts.
        </p>
      </div>

      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        {[
          { key: 'jd', label: 'JD Intelligence', icon: Sparkles },
          { key: 'matching', label: 'Candidate Matching', icon: Users },
          { key: 'search', label: 'Semantic Search', icon: Search },
          { key: 'predictive', label: 'Predictive Analytics', icon: TrendingUp },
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

      {tab === 'jd' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <Card>
            <CardHeader>
              <span className="text-sm font-semibold text-slate-900">Job Description &amp; Bias Analyzer</span>
            </CardHeader>
            <CardContent className="space-y-3">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <input value={jdTitle} onChange={(e) => setJdTitle(e.target.value)} placeholder="Job Title" className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
                <input value={jdDept} onChange={(e) => setJdDept(e.target.value)} placeholder="Department" className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
                <input value={jdLocation} onChange={(e) => setJdLocation(e.target.value)} placeholder="Location" className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
                <input value={jdSkills} onChange={(e) => setJdSkills(e.target.value)} placeholder="Required Skills" className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
              </div>
              <textarea
                rows={4}
                value={jdDraftInput}
                onChange={(e) => setJdDraftInput(e.target.value)}
                placeholder="Optional existing draft text to scan for exclusionary or ambiguous phrasing..."
                className="w-full rounded-xl border border-slate-300 bg-white p-3 text-sm text-slate-900"
              />
              <Button onClick={() => analyzeJdMutation.mutate()} disabled={analyzeJdMutation.isPending}>
                {analyzeJdMutation.isPending ? 'Analyzing...' : 'Generate & Scan JD'}
              </Button>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <span className="text-sm font-semibold text-slate-900">Reviewed Draft &amp; Inclusivity Report</span>
            </CardHeader>
            <CardContent className="space-y-3">
              {jdResult ? (
                <>
                  <textarea
                    rows={6}
                    value={editableDesc}
                    onChange={(e) => setEditableDesc(e.target.value)}
                    className="w-full rounded-xl border border-slate-300 bg-white p-3 text-xs text-slate-900"
                  />
                  {jdResult.biasWarnings.length > 0 && (
                    <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 space-y-1">
                      <p className="text-xs font-semibold text-amber-800 flex items-center gap-1">
                        <AlertTriangle className="h-3.5 w-3.5" /> Potentially Exclusionary Phrasing Detected
                      </p>
                      {jdResult.biasWarnings.map((w) => (
                        <p key={w.term} className="text-xs text-amber-700">• <strong>{w.term}</strong>: {w.suggestion}</p>
                      ))}
                    </div>
                  )}
                  <Button variant="primary" onClick={() => approveJdMutation.mutate()} disabled={approveJdMutation.isPending}>
                    Approve &amp; Publish Job
                  </Button>
                </>
              ) : (
                <p className="text-xs text-slate-500">Run JD analysis on the left to review bias checks and edit before publishing.</p>
              )}
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'matching' && (
        <div className="space-y-6">
          <Card>
            <CardHeader>
              <span className="text-sm font-semibold text-slate-900">Evaluate Candidate Against Job</span>
            </CardHeader>
            <CardContent className="flex flex-wrap items-center gap-3">
              <select value={selectedJobId} onChange={(e) => setSelectedJobId(Number(e.target.value))} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900">
                {(Array.isArray(jobs) ? jobs : []).map((j: { id: number; title: string }) => (
                  <option key={j.id} value={j.id}>{j.title} (#{j.id})</option>
                ))}
              </select>
              <select value={selectedParseJobId} onChange={(e) => setSelectedParseJobId(Number(e.target.value))} className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900">
                <option value={0}>Select Parsed Resume...</option>
                {resumes.map((r) => (
                  <option key={r.jobId} value={r.jobId}>{r.fullName || r.fileName} (#{r.jobId})</option>
                ))}
              </select>
              <Button onClick={() => matchMutation.mutate()} disabled={matchMutation.isPending || selectedParseJobId === 0}>
                Evaluate Match
              </Button>
              <Button variant="secondary" onClick={() => recalculateMutation.mutate()} disabled={recalculateMutation.isPending}>
                Recalculate Job Matches
              </Button>
            </CardContent>
          </Card>

          <div className="space-y-3">
            {matches.map((m: CandidateMatchDto) => (
              <Card key={m.id}>
                <CardContent className="p-5 space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <p className="text-sm font-semibold text-slate-900">{m.candidateLabel} → {m.jobTitle}</p>
                      <p className="text-xs text-slate-500">Overlap: {m.skillsOverlap || 'None'} | Gaps: {m.skillsGap || 'None'}</p>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge variant={m.matchScore >= 70 ? 'success' : 'primary'}>{m.matchScore}% Match</Badge>
                      <Badge variant="default">{m.humanReviewStatus}</Badge>
                    </div>
                  </div>
                  <p className="text-xs text-slate-700">{m.explanation}</p>
                  <div className="flex gap-2 pt-1">
                    <Button size="sm" onClick={() => reviewMatchMutation.mutate({ id: m.id, status: 'SHORTLISTED_BY_HUMAN' })}>
                      Shortlist (Human Decision)
                    </Button>
                    <Button size="sm" variant="secondary" onClick={() => reviewMatchMutation.mutate({ id: m.id, status: 'DEFERRED_BY_HUMAN' })}>
                      Defer Review
                    </Button>
                  </div>
                </CardContent>
              </Card>
            ))}
          </div>
        </div>
      )}

      {tab === 'search' && (
        <div className="space-y-6">
          <Card>
            <CardContent className="p-5 flex flex-wrap gap-3">
              <input value={searchQuery} onChange={(e) => setSearchQuery(e.target.value)} placeholder="Natural language search..." className="flex-1 min-w-60 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
              <input value={searchLocation} onChange={(e) => setSearchLocation(e.target.value)} placeholder="Location filter" className="w-40 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
              <input type="number" min={0} value={searchMinExp} onChange={(e) => setSearchMinExp(Number(e.target.value))} placeholder="Min yrs" className="w-28 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900" />
              <Button onClick={() => searchMutation.mutate()} disabled={searchMutation.isPending}>Search Candidates</Button>
            </CardContent>
          </Card>

          {searchOutput && (
            <Card>
              <CardHeader><span className="text-sm font-semibold text-slate-900">Results ({searchOutput.totalHits})</span></CardHeader>
              <CardContent className="space-y-3">
                {searchOutput.results.map((h, i) => (
                  <div key={i} className="rounded-xl border border-slate-200 p-3 bg-white">
                    <div className="flex justify-between">
                      <span className="text-sm font-semibold text-slate-900">{h.candidateName}</span>
                      <Badge variant="primary">{h.relevanceScore}% match</Badge>
                    </div>
                    <p className="text-xs text-slate-500 mt-0.5">{h.technicalSkills} • {h.experienceYears} yrs</p>
                    <p className="text-xs text-slate-700 mt-1">{h.explanation}</p>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}

          {Array.isArray(searchHistory) && searchHistory.length > 0 && (
            <Card>
              <CardHeader><span className="text-sm font-semibold text-slate-900">Recent Search History</span></CardHeader>
              <CardContent className="space-y-2">
                {searchHistory.slice(0, 5).map((h: { id: number; queryText: string; resultCount: number }) => (
                  <div key={h.id} className="text-xs text-slate-600 flex justify-between border-b border-slate-100 pb-1">
                    <span>{h.queryText}</span>
                    <span>{h.resultCount} hits</span>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}
        </div>
      )}

      {tab === 'predictive' && predictive && (
        <div className="space-y-4">
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
            <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Est. Time-to-Hire</p><p className="text-xl font-bold text-slate-900 mt-1">{predictive.estimatedAvgTimeToHireDays} days</p></CardContent></Card>
            <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Offer Conversion</p><p className="text-xl font-bold text-slate-900 mt-1">{predictive.predictedOfferConversionPercent}%</p></CardContent></Card>
            <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Completed AI Runs</p><p className="text-xl font-bold text-slate-900 mt-1">{predictive.completedAiExecutions}</p></CardContent></Card>
            <Card><CardContent className="p-4"><p className="text-xs text-slate-500">Workflows Executed</p><p className="text-xl font-bold text-slate-900 mt-1">{predictive.completedWorkflows}</p></CardContent></Card>
          </div>
          <Card>
            <CardHeader><span className="text-sm font-semibold text-slate-900">Bottleneck &amp; Workload Forecast</span></CardHeader>
            <CardContent className="space-y-2 text-xs text-slate-700">
              <p><strong>Primary Bottleneck:</strong> {predictive.primaryBottleneckStage}</p>
              <p><strong>Interviewer Capacity:</strong> {predictive.interviewerWorkloadForecast}</p>
              <div className="rounded-lg border border-blue-200 bg-blue-50 p-3 text-blue-800 flex items-start gap-2 mt-2">
                <CheckCircle2 className="h-4 w-4 shrink-0 mt-0.5" />
                <span>{predictive.methodologyAndLimitations}</span>
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
};
